<?php

namespace App\Console\Commands;

use App\Enums\StatusUndangan;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;
use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Seeder/command praktis untuk membuat 2 sesi Ruang Privat yang LANGSUNG AKTIF SEKARANG
 * (dalam jendela masuk H-15m .. +60m) agar bisa langsung diuji di emulator tanpa menunggu 1 hari.
 */
class SeedSesiPrivatAktif extends Command
{
    protected $signature = 'ven:seed-privat-aktif {--email=fajri@ven.test : Email pengguna uji utama}';
    protected $description = 'Buat 2 sesi Ruang Privat aktif sekarang (sebagai kreator & pengunjung) untuk pengujian langsung.';

    /**
     * Beralih sementara ke koneksi `mysql_user` dan membuat dua undangan sesi privat disetujui
     * (sebagai kreator dan sebagai pengunjung) yang langsung aktif 2 menit dari sekarang selama 60 menit.
     */
    public function handle(): int
    {
        $koneksiSebelumnya = DB::getDefaultConnection();
        DB::setDefaultConnection(config('database.koneksi_pengguna', 'mysql_user'));

        try {
            $email = (string) $this->option('email');
            $userUtama = Pengguna::where('email', $email)->first();
            if (! $userUtama) {
                $this->error("Pengguna {$email} tidak ditemukan.");

                return self::FAILURE;
            }

            $partner = Pengguna::where('email', 'alex.cyber@ven.test')->first()
                ?? Pengguna::where('id_pengguna', '!=', $userUtama->id_pengguna)->where('role', 'pengguna')->first();

            $kreatorLain = Pengguna::where('email', 'kreator@ven.test')->first()
                ?? $partner;

            if (! $partner || ! $kreatorLain) {
                $this->error('Dibutuhkan minimal 2 pengguna di database.');

                return self::FAILURE;
            }

            $waktuAktif = now()->addMinutes(2);
            $kadaluarsa = now()->endOfDay();

            // 1. Sesi sebagai KREATOR (pameran milik userUtama, diundang oleh partner)
            $pameranMilikUser = Pameran::where('id_pengguna', $userUtama->id_pengguna)->latest('created_at')->first();
            if ($pameranMilikUser) {
                $ruanganCreator = Ruangan::firstOrCreate([
                    'id_pameran' => $pameranMilikUser->id_pameran,
                    'jenis'      => 'privat',
                ]);

                $uCreator = Undangan::forceCreate([
                    'id_pengguna'     => $partner->id_pengguna,
                    'id_ruangan'      => $ruanganCreator->id_ruangan,
                    'status'          => StatusUndangan::Disetujui->value,
                    'waktu'           => $waktuAktif,
                    'durasi_menit'    => 60,
                    'catatan'         => '[UJI LANGSUNG] Sesi Privat sebagai Kreator (aktif sekarang)',
                    'tautan'          => Str::random(32),
                    'kadaluarsa_pada' => $kadaluarsa,
                ]);

                $this->info("OK [KREATOR] id_undangan={$uCreator->id_undangan} | pameran=\"{$pameranMilikUser->judul}\" | ruangan={$ruanganCreator->id_ruangan} | AKTIF SEKARANG (60 mnt)");
            } else {
                $this->warn("User {$email} belum punya pameran sendiri; sesi sebagai kreator dilewati.");
            }

            // 2. Sesi sebagai PENGUNJUNG (pameran milik kreatorLain, userUtama sebagai tamu disetujui)
            $pameranOrangLain = Pameran::where('id_pengguna', $kreatorLain->id_pengguna)->latest('created_at')->first()
                ?? Pameran::where('id_pengguna', '!=', $userUtama->id_pengguna)->latest('created_at')->first();

            if ($pameranOrangLain) {
                $ruanganVisitor = Ruangan::firstOrCreate([
                    'id_pameran' => $pameranOrangLain->id_pameran,
                    'jenis'      => 'privat',
                ]);

                $uVisitor = Undangan::forceCreate([
                    'id_pengguna'     => $userUtama->id_pengguna,
                    'id_ruangan'      => $ruanganVisitor->id_ruangan,
                    'status'          => StatusUndangan::Disetujui->value,
                    'waktu'           => $waktuAktif,
                    'durasi_menit'    => 60,
                    'catatan'         => '[UJI LANGSUNG] Sesi Privat sebagai Pengunjung (aktif sekarang)',
                    'tautan'          => Str::random(32),
                    'kadaluarsa_pada' => $kadaluarsa,
                ]);

                $this->info("OK [PENGUNJUNG] id_undangan={$uVisitor->id_undangan} | pameran=\"{$pameranOrangLain->judul}\" | ruangan={$ruanganVisitor->id_ruangan} | AKTIF SEKARANG (60 mnt)");
            }

            return self::SUCCESS;
        } finally {
            DB::setDefaultConnection($koneksiSebelumnya);
        }
    }
}
