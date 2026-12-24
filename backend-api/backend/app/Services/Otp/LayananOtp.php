<?php

namespace App\Services\Otp;

use App\Contracts\PembuatKodeOtp;
use App\Enums\HasilVerifikasiOtp;
use App\Enums\TujuanOtp;
use App\Exceptions\KesalahanOtp;
use App\Mail\KodeOtpMail;
use App\Models\ResetKataSandi;
use App\Services\LogSistem;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Mail;
use Throwable;

final class LayananOtp
{
    public function __construct(
        private readonly PembuatKodeOtp $pembuatKode,
        private readonly string $kunciPenyidik,
    ) {
        // Fail-fast: OTP ditandatangani HMAC dengan app.key. Kunci kosong berarti
        // semua hash OTP dapat dipalsukan, jadi jangan diterima diam-diam.
        if (trim($this->kunciPenyidik) === '') {
            throw new \RuntimeException('APP_KEY belum diisi. Layanan OTP tidak dapat dijalankan.');
        }
    }

    /**
     * Menerbitkan kode OTP baru setelah validasi jeda/kuota per jam, menonaktifkan OTP lama
     * yang belum terpakai dalam transaksi DB, mengirim email, dan mencatat log keamanan `otp_terbit`.
     */
    public function terbitkan(TujuanOtp $tujuan, string $email, ?string $idPengguna = null): void
    {
        $this->pastikanBolehMeminta($tujuan, $email);

        $kode = $this->pembuatKode->buat($tujuan->panjangKode());

        $otp = DB::transaction(function () use ($tujuan, $email, $idPengguna, $kode): ResetKataSandi {
            ResetKataSandi::query()->untuk($tujuan, $email)->belumDipakai()->update(['used_at' => now()]);

            return ResetKataSandi::query()->create([
                'tujuan' => $tujuan,
                'email' => $email,
                'id_pengguna' => $tujuan->memerlukanPengguna() ? $idPengguna : null,
                'otp_hash' => $this->buatSidik($tujuan, $email, $kode),
                'expired_at' => now()->addMinutes($tujuan->masaBerlakuMenit()),
            ]);
        });

        $this->kirimEmail($otp, $tujuan, $email, $kode);

        LogSistem::keamanan('otp_terbit', $tujuan->value, 200, $idPengguna);
    }

    /**
     * Memvalidasi kode OTP dan langsung menandainya terpakai secara atomik.
     */
    public function verifikasi(TujuanOtp $tujuan, string $email, string $kode, ?string $idPengguna = null): ResetKataSandi
    {
        return $this->validasiKode($tujuan, $email, $kode, $idPengguna, konsumsi: true);
    }

    /**
     * Memeriksa keabsahan kode OTP tanpa menandainya terpakai agar langkah reset kata sandi
     * berikutnya tetap dapat mengonsumsi OTP secara atomik.
     */
    public function periksaTanpaKonsumsi(TujuanOtp $tujuan, string $email, string $kode, ?string $idPengguna = null): ResetKataSandi
    {
        return $this->validasiKode($tujuan, $email, $kode, $idPengguna, konsumsi: false);
    }

    /**
     * Menjalankan pemeriksaan OTP, mencatat log audit (`otp_terverifikasi`, `otp_terkunci`, atau `otp_gagal`),
     * dan melempar `KesalahanOtp` jika kode tidak valid atau terkunci.
     */
    private function validasiKode(
        TujuanOtp $tujuan,
        string $email,
        string $kode,
        ?string $idPengguna,
        bool $konsumsi,
    ): ResetKataSandi {
        [$hasil, $otp] = $this->periksa($tujuan, $email, $kode, $idPengguna, $konsumsi);

        if ($hasil === HasilVerifikasiOtp::Berhasil) {
            if ($konsumsi) {
                LogSistem::keamanan('otp_terverifikasi', $tujuan->value, 200, $idPengguna);
            }

            return $otp;
        }

        LogSistem::keamanan(
            $hasil === HasilVerifikasiOtp::Terkunci ? 'otp_terkunci' : 'otp_gagal',
            $tujuan->value,
            $hasil === HasilVerifikasiOtp::Terkunci ? 429 : 422,
            $idPengguna,
        );

        throw match ($hasil) {
            HasilVerifikasiOtp::Terkunci => KesalahanOtp::terkunci(),
            default => KesalahanOtp::tidakValid(),
        };
    }

    /**
     * Memeriksa OTP aktif terbaru: menaikkan penghitung percobaan secara atomik sebelum mencapai batas,
     * mencocokkan HMAC hash secara constant-time (`hash_equals`), dan menandai terpakai bila `$konsumsi` true.
     */
    private function periksa(TujuanOtp $tujuan, string $email, string $kode, ?string $idPengguna, bool $konsumsi = true): array
    {
        $otp = ResetKataSandi::query()
            ->untuk($tujuan, $email)
            ->belumDipakai()
            ->belumKedaluwarsa()
            ->when($idPengguna !== null, fn ($query) => $query->where('id_pengguna', $idPengguna))
            ->latest('id_reset')
            ->first();

        if ($otp === null) {
            return [HasilVerifikasiOtp::TidakDitemukan, null];
        }

        $percobaanDicatat = ResetKataSandi::query()
            ->whereKey($otp->getKey())
            ->whereNull('used_at')
            ->where('percobaan', '<', $tujuan->maksimumPercobaan())
            ->increment('percobaan');

        if ($percobaanDicatat === 0) {
            return [HasilVerifikasiOtp::Terkunci, $otp];
        }

        if (! hash_equals($otp->otp_hash, $this->buatSidik($tujuan, $email, $kode))) {
            return [HasilVerifikasiOtp::KodeSalah, $otp];
        }

        if (! $konsumsi) {
            return [HasilVerifikasiOtp::Berhasil, $otp];
        }

        $dikonsumsi = $this->tandaiTerpakai($otp);

        return [$dikonsumsi === 1 ? HasilVerifikasiOtp::Berhasil : HasilVerifikasiOtp::TidakDitemukan, $otp];
    }

    /**
     * Menegakkan batas jeda kirim ulang dan kuota permintaan OTP per jam untuk tujuan dan email terkait.
     */
    private function pastikanBolehMeminta(TujuanOtp $tujuan, string $email): void
    {
        $terakhir = ResetKataSandi::query()->untuk($tujuan, $email)->latest('id_reset')->first();

        if ($terakhir !== null) {
            $bolehLagiPada = $terakhir->created_at->copy()->addSeconds($tujuan->jedaKirimUlangDetik());

            if ($bolehLagiPada->isFuture()) {
                throw KesalahanOtp::terlaluSering(max(1, $bolehLagiPada->getTimestamp() - now()->getTimestamp()));
            }
        }

        $jumlahSejamTerakhir = ResetKataSandi::query()
            ->untuk($tujuan, $email)
            ->where('created_at', '>=', now()->subHour())
            ->count();

        if ($jumlahSejamTerakhir >= $tujuan->maksimumPermintaanPerJam()) {
            throw KesalahanOtp::melampauiBatasPerJam();
        }
    }

    /**
     * Mengirim email kode OTP dan menandai OTP terpakai apabila pengiriman gagal
     * agar kode yang tidak terkirim tidak dapat digunakan.
     */
    private function kirimEmail(ResetKataSandi $otp, TujuanOtp $tujuan, string $email, string $kode): void
    {
        try {
            Mail::to($email)->send(new KodeOtpMail($tujuan, $kode, $tujuan->masaBerlakuMenit()));
        } catch (Throwable $kesalahan) {
            report($kesalahan);
            $this->tandaiTerpakai($otp);

            throw KesalahanOtp::gagalKirim();
        }
    }

    /**
     * Menandai OTP sudah terpakai secara atomik (`whereNull('used_at')`) untuk mencegah race condition.
     */
    private function tandaiTerpakai(ResetKataSandi $otp): int
    {
        return ResetKataSandi::query()
            ->whereKey($otp->getKey())
            ->whereNull('used_at')
            ->update(['used_at' => now()]);
    }

    private function buatSidik(TujuanOtp $tujuan, string $email, string $kode): string
    {
        return hash_hmac('sha256', "{$tujuan->value}|{$email}|{$kode}", $this->kunciPenyidik);
    }
}
