<?php

namespace App\Services\Livekit;

use App\Exceptions\KesalahanVoice;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;

/**
 * Penyedia sesi voice chat LiveKit untuk ruangan privat.
 *
 * Voice chat hanya tersedia di ruangan privat: peserta wajib memiliki
 * undangan diskusi yang disetujui dan berada di dalam jendela masuk sesi
 * (mulai 15 menit sebelum jadwal hingga jadwal + durasi sesi).
 */
final class LayananTokenVoice
{
    private const MASA_BERLAKU_TOKEN_DETIK = 3600;

    public function __construct(
        private readonly ?string $url,
        private readonly ?string $kunci,
        private readonly ?string $rahasia,
    ) {
        // Kredensial boleh kosong seluruhnya (endpoint voice lalu menjawab 503 lewat
        // terkonfigurasi()), tetapi konfigurasi setengah jadi atau bernilai tak valid
        // harus gagal cepat alih-alih menghasilkan token yang tidak bisa diverifikasi.
        if ($this->terkonfigurasi() && ! self::kredensialValid((string) $this->kunci, (string) $this->rahasia)) {
            throw new \RuntimeException('Konfigurasi LiveKit tidak valid: LIVEKIT_API_KEY dan LIVEKIT_API_SECRET harus berisi token tanpa spasi.');
        }
    }

    /** API key/secret LiveKit wajib terisi dan tanpa spasi/karakter kontrol (nilai kosong diam-diam menghasilkan JWT tak valid). */
    private static function kredensialValid(string $kunci, string $rahasia): bool
    {
        return trim($kunci) === $kunci
            && trim($rahasia) === $rahasia
            && preg_match('/^\S+$/', $kunci) === 1
            && preg_match('/^\S+$/', $rahasia) === 1;
    }

    /** True bila kredensial LiveKit server sudah diisi di konfigurasi. */
    public function terkonfigurasi(): bool
    {
        return filled($this->kunci) && filled($this->rahasia);
    }

    /**
     * Susun sesi diskusi privat (nama room LiveKit + token akses) untuk
     * seorang pengguna pada sebuah ruangan.
     *
     * @return array{url: ?string, room: string, token: string}
     */
    public function sesiDiskusi(Ruangan $ruangan, Pengguna $pengguna, ?int $idUndangan = null): array
    {
        if ($ruangan->jenis !== 'privat') {
            throw KesalahanVoice::hanyaPrivat();
        }

        $undangan = $this->undanganAktif($ruangan, $pengguna, $idUndangan);
        $namaRoom = sprintf('diskusi-%d-%d', $ruangan->id_ruangan, $undangan->id_undangan);

        return [
            'url' => $this->url,
            'room' => $namaRoom,
            'token' => $this->token($namaRoom, $pengguna),
        ];
    }

    /**
     * Mencari undangan diskusi privat yang disetujui dan sedang berada dalam
     * jendela waktu masuk sesi (penyelenggara boleh masuk ke sesi mana pun di
     * ruangannya, sedangkan pengundang hanya pada sesi miliknya sendiri).
     */
    private function undanganAktif(Ruangan $ruangan, Pengguna $pengguna, ?int $idUndangan): Undangan
    {
        $ruangan->loadMissing('pameran.pengguna');

        if (! $ruangan->pameran || $ruangan->pameran->pengguna?->status !== 'aktif') {
            throw KesalahanVoice::tanpaSesiAktif();
        }

        $penyelenggara = hash_equals((string) $ruangan->pameran->id_pengguna, (string) $pengguna->id_pengguna);

        $kueri = Undangan::query()
            ->where('id_ruangan', $ruangan->id_ruangan)
            ->where('status', 'disetujui')
            ->latest('waktu');

        if ($idUndangan !== null) {
            $kueri->where('id_undangan', $idUndangan);
        }

        // Penyelenggara boleh bergabung pada sesi mana pun di ruangannya;
        // pengundang yang sudah disetujui hanya pada sesi terkait.
        if (! $penyelenggara) {
            $kueri->where('id_pengguna', $pengguna->id_pengguna);
        }

        $undangan = $kueri->get()->first(fn (Undangan $u): bool => $u->bisaDimasukiSekarang());

        if (! $undangan) {
            throw KesalahanVoice::tanpaSesiAktif();
        }

        return $undangan;
    }

    /**
     * Menyusun payload JWT akses LiveKit (menggunakan key `video` sesuai kontrak
     * SDK LiveKit meskipun voice chat VEN hanya mengirim audio).
     */
    private function token(string $namaRoom, Pengguna $pengguna): string
    {
        $kini = time();

        return $this->jwt([
            'iss' => $this->kunci,
            'sub' => $pengguna->id_pengguna,
            'name' => $pengguna->nama_panggilan ?: $pengguna->nama,
            'nbf' => $kini,
            'exp' => $kini + self::MASA_BERLAKU_TOKEN_DETIK,
            'video' => [
                'room' => $namaRoom,
                'roomJoin' => true,
                'canPublish' => true,
                'canSubscribe' => true,
                'canPublishData' => false,
            ],
        ], $this->rahasia);
    }

    /** JWT HS256 dengan format klaim akses LiveKit, ditandatangani API secret. */
    private function jwt(array $claims, string $rahasia): string
    {
        $b64 = fn (string $s) => rtrim(strtr(base64_encode($s), '+/', '-_'), '=');
        $head = $b64(json_encode(['alg' => 'HS256', 'typ' => 'JWT']));
        $body = $b64(json_encode($claims));

        return "$head.$body.".$b64(hash_hmac('sha256', "$head.$body", $rahasia, true));
    }
}
