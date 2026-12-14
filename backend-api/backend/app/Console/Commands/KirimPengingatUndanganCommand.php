<?php

namespace App\Console\Commands;

use App\Models\Undangan;
use App\Notifications\NotifikasiUndanganPrivat;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

/**
 * Mengirim notifikasi pengingat H-1 untuk seluruh undangan diskusi privat yang disetujui
 * dan dijadwalkan berlangsung besok.
 */
class KirimPengingatUndanganCommand extends Command
{
    protected $signature = 'undangan:kirim-pengingat';
    protected $description = 'Kirim pengingat H-1 melalui notifikasi aplikasi untuk jadwal diskusi privat besok.';

    /**
     * Menjalankan pengiriman pengingat H-1 menggunakan koneksi `mysql_user`
     * dan memulihkan koneksi default setelah selesai.
     */
    public function handle(): int
    {
        // Scheduler berjalan sebagai ven_user (bukan `ven`, yang hanya untuk login + log).
        $koneksiAwal = DB::getDefaultConnection();
        DB::setDefaultConnection(config('database.koneksi_pengguna', 'mysql_user'));

        try {
            $terkirim = $this->kirimSemua();
        } finally {
            DB::setDefaultConnection($koneksiAwal);
        }

        $this->info("Pengingat H-1 dikirim untuk {$terkirim} undangan.");

        return self::SUCCESS;
    }

    /**
     * Mengambil undangan disetujui untuk esok hari yang belum dikirimi pengingat,
     * mengirim notifikasi idempoten ke pengaju dan pemilik pameran, lalu mencatat `pengingat_dikirim_pada`.
     */
    private function kirimSemua(): int
    {
        $awalBesok = now()->addDay()->startOfDay();
        $akhirBesok = now()->addDay()->endOfDay();

        $daftar = Undangan::with(['ruangan.pameran.pengguna', 'pengguna'])
            ->where('status', 'disetujui')
            ->whereNull('pengingat_dikirim_pada')
            ->whereBetween('waktu', [$awalBesok, $akhirBesok])
            ->get();

        $terkirim = 0;

        foreach ($daftar as $undangan) {
            if ($undangan->pengguna) {
                NotifikasiUndanganPrivat::kirimSekali(
                    $undangan->pengguna,
                    NotifikasiUndanganPrivat::EVENT_PENGINGAT_SESI,
                    $undangan,
                );
            }

            $pemilik = $undangan->ruangan?->pameran?->pengguna;
            if ($pemilik) {
                NotifikasiUndanganPrivat::kirimSekali(
                    $pemilik,
                    NotifikasiUndanganPrivat::EVENT_PENGINGAT_SESI,
                    $undangan,
                );
            }

            $undangan->forceFill(['pengingat_dikirim_pada' => now()])->save();
            $terkirim++;
        }

        return $terkirim;
    }
}
