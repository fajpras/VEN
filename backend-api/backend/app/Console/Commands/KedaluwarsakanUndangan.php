<?php

namespace App\Console\Commands;

use App\Models\Undangan;
use App\Services\Diskusi\JendelaSesi;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

class KedaluwarsakanUndangan extends Command
{
    protected $signature = 'ven:kedaluwarsakan-undangan';

    protected $description = 'Tandai undangan diproses yang jadwalnya sudah lewat sebagai ditolak.';

    /**
     * Beralih sementara ke koneksi `mysql_user`, lalu menandai seluruh undangan berstatus `diproses`
     * yang melewati batas waktu (`now - JendelaSesi::MENIT_SESUDAH`) sebagai `ditolak` per 100 baris.
     */
    public function handle(): int
    {
        // Scheduler berjalan sebagai ven_user (bukan `ven`, yang hanya untuk login + log).
        $koneksiAwal = DB::getDefaultConnection();
        DB::setDefaultConnection(config('database.koneksi_pengguna', 'mysql_user'));

        try {
            $batas = now()->subMinutes(JendelaSesi::MENIT_SESUDAH);
            $jumlah = 0;

            Undangan::query()
                ->where('status', 'diproses')
                ->where('waktu', '<', $batas)
                ->chunkById(100, function ($undangan) use (&$jumlah) {
                    foreach ($undangan as $item) {
                        $item->forceFill([
                            'status' => 'ditolak',
                            'alasan' => 'Jadwal terlewat tanpa tanggapan.',
                        ])->save();
                        $jumlah++;
                    }
                }, 'id_undangan');
        } finally {
            DB::setDefaultConnection($koneksiAwal);
        }

        $this->info("{$jumlah} undangan kedaluwarsa ditandai.");

        return self::SUCCESS;
    }
}
