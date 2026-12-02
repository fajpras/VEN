<?php

namespace Database\Seeders;

use App\Models\Kategori;
use App\Models\Pengguna;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;

class PenggunaSeeder extends Seeder
{
    public function run(): void
    {
        $original = DB::getDefaultConnection();
        if (config()->has('database.connections.mysql_dba')) {
            DB::setDefaultConnection('mysql_dba');
        }

        try {
            $this->seedPengguna();
        } finally {
            DB::setDefaultConnection($original);
        }
    }

    private function seedPengguna(): void
    {
        // 0. Akun Admin Utama (panel admin)
        Pengguna::withTrashed()->updateOrCreate(
            ['email' => 'admin@ven.test'],
            [
                'nama' => 'Administrator VEN',
                'nama_panggilan' => 'admin_ven',
                'kata_sandi' => Hash::make('password123'),
                'deskripsi' => 'Akun pengelola utama platform Virtual Exhibition (VEN).',
                'role' => 'admin',
                'status' => 'aktif',
                'onboarding_selesai' => true,
                'deleted_at' => null,
            ],
        );

        // 12 Akun Demo Siap Pakai (sesuai demo_plan_ven.md)
        $demoAccounts = [
            [
                'email' => 'fajri@ven.test',
                'nama' => 'Fajri Nur Prasetyo',
                'nama_panggilan' => 'fajri',
                'password' => 'Fajri.123',
                'deskripsi' => 'Host utama VEN, pengembang fullstack, dan arsitek pameran 3D interaktif.',
                'status' => 'aktif',
                'minat' => ['3D' => 0.940, 'Game Dev' => 0.900, 'Software' => 0.840],
            ],
            [
                'email' => 'dinda@ven.test',
                'nama' => 'Dinda Kirana',
                'nama_panggilan' => 'dinda_visual',
                'password' => 'Password123!',
                'deskripsi' => 'Kurator visual, fotografer urban, dan partner eksplorasi galeri 3D VEN.',
                'status' => 'aktif',
                'minat' => ['Photography' => 0.950, '2D' => 0.880, 'Others' => 0.780],
            ],
            [
                'email' => 'rio@ven.test',
                'nama' => 'Rio Wicaksono',
                'nama_panggilan' => 'rio_iot',
                'password' => 'Password123!',
                'deskripsi' => 'Insinyur sistem tertanam, jaringan sensor IoT cerdas, dan otomasi industri.',
                'status' => 'aktif',
                'minat' => ['Internet Of Things' => 0.960, 'Automation System' => 0.930, 'Manufacturing' => 0.800],
            ],
            [
                'email' => 'alex@ven.test',
                'nama' => 'Alex Pratama',
                'nama_panggilan' => 'alex_cyber',
                'password' => 'Password123!',
                'deskripsi' => 'Peneliti keamanan siber, arsitek Zero Trust, dan analis pertahanan jaringan.',
                'status' => 'aktif',
                'minat' => ['Cybersecurity' => 0.970, 'Software' => 0.870, 'Others' => 0.700],
            ],
            [
                'email' => 'sarah@ven.test',
                'nama' => 'Sarah Amanda',
                'nama_panggilan' => 'sarah_uiux',
                'password' => 'Password123!',
                'deskripsi' => 'Lead Product Designer yang berfokus pada sistem desain dan aksesibilitas digital.',
                'status' => 'aktif',
                'minat' => ['UI/UX' => 0.980, '2D' => 0.800, 'Software' => 0.750],
            ],
            [
                'email' => 'nanda@ven.test',
                'nama' => 'Nanda Kusuma',
                'nama_panggilan' => 'nanda_motion',
                'password' => 'Password123!',
                'deskripsi' => 'Sutradara animasi 2D/3D, motion designer, dan seniman visual audio-reaktif.',
                'status' => 'aktif',
                'minat' => ['Animation' => 0.960, 'Videography' => 0.890, '3D' => 0.820],
            ],
            [
                'email' => 'bagas@ven.test',
                'nama' => 'Bagas Wiratama',
                'nama_panggilan' => 'bagas_fab',
                'password' => 'Password123!',
                'deskripsi' => 'Spesialis fabrikasi digital, manufaktur presisi CNC, dan desain produk industri.',
                'status' => 'aktif',
                'minat' => ['Fabrication' => 0.950, 'Manufacturing' => 0.920, '3D' => 0.800],
            ],
            [
                'email' => 'raka@ven.test',
                'nama' => 'Raka Mahendra',
                'nama_panggilan' => 'raka_arch',
                'password' => 'Password123!',
                'deskripsi' => 'Arsitek ruang virtual, desainer interior modern, dan visualisator 3D.',
                'status' => 'aktif',
                'minat' => ['3D' => 0.950, 'Fabrication' => 0.840, 'Photography' => 0.760],
            ],
            [
                'email' => 'citra@ven.test',
                'nama' => 'Citra Lestari',
                'nama_panggilan' => 'citra_lens',
                'password' => 'Password123!',
                'deskripsi' => 'Fotografer arsitektur kota dan sinematografer dokumenter independen.',
                'status' => 'aktif',
                'minat' => ['Photography' => 0.960, 'Videography' => 0.930, 'Animation' => 0.740],
            ],
            [
                'email' => 'dimas@ven.test',
                'nama' => 'Dimas Aditya',
                'nama_panggilan' => 'dimas_ai',
                'password' => 'Password123!',
                'deskripsi' => 'Peneliti kecerdasan buatan terapan, data engineering, dan sistem cerdas.',
                'status' => 'aktif',
                'minat' => ['Software' => 0.950, 'Automation System' => 0.880, 'Others' => 0.820],
            ],
            [
                'email' => 'nadia@ven.test',
                'nama' => 'Nadia Putri',
                'nama_panggilan' => 'nadia_art',
                'password' => 'Password123!',
                'deskripsi' => 'Ilustrator digital 2D, concept artist dunia fantasi, dan desainer karakter.',
                'status' => 'aktif',
                'minat' => ['2D' => 0.970, 'Animation' => 0.840, 'Game Dev' => 0.790],
            ],
            [
                'email' => 'arsip@ven.test',
                'nama' => 'Arsip Demo',
                'nama_panggilan' => 'arsip_demo',
                'password' => 'Password123!',
                'deskripsi' => 'Akun penguji fitur nonaktifkan akun dan reaktivasi otomatis saat login.',
                'status' => 'nonaktifkan',
                'minat' => ['Others' => 0.700],
            ],
        ];

        $kategoriMap = Kategori::query()->pluck('id_kategori', 'kategori');

        foreach ($demoAccounts as $acc) {
            $pengguna = Pengguna::withTrashed()->updateOrCreate(
                ['email' => $acc['email']],
                [
                    'nama' => $acc['nama'],
                    'nama_panggilan' => $acc['nama_panggilan'],
                    'kata_sandi' => Hash::make($acc['password']),
                    'deskripsi' => $acc['deskripsi'],
                    'role' => 'pengguna',
                    'status' => $acc['status'],
                    'onboarding_selesai' => true,
                    'deleted_at' => null,
                ],
            );

            $pivotData = [];
            foreach ($acc['minat'] as $namaKategori => $bobot) {
                if (isset($kategoriMap[$namaKategori])) {
                    $pivotData[$kategoriMap[$namaKategori]] = ['bobot' => $bobot];
                }
            }
            if (! empty($pivotData)) {
                $pengguna->kategori()->syncWithoutDetaching($pivotData);
            }
        }
    }
}
