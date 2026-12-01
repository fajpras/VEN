<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

class RiwayatPengajuanPrivatTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
    }

    public function test_riwayat_terpaginasi_filter_status_peran_dan_hak_akses(): void
    {
        $kreator = Pengguna::factory()->create(['status' => 'aktif']);
        $pengunjung = Pengguna::factory()->create(['status' => 'aktif']);
        $orangLain = Pengguna::factory()->create(['status' => 'aktif']);

        $model = Model3D::first() ?? Model3D::create(['nama' => 'Hall Riwayat', 'jenis' => 'hall', 'file' => 'template01', 'kapasitas' => 10, 'gambar' => 'model/template01.png']);
        $pameran = Pameran::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_model'    => $model->id_model,
            'judul'       => 'Pameran Riwayat Privat',
            'deskripsi'   => 'Uji riwayat pengajuan',
            'banner'      => 'banner/riwayat.png',
            'tipe'        => 'kecil',
            'visibilitas' => 'publik',
        ]);

        $ruangan = Ruangan::firstOrCreate([
            'id_pameran' => $pameran->id_pameran,
            'jenis'      => 'privat',
        ]);

        Undangan::forceCreate([
            'id_pengguna'  => $pengunjung->id_pengguna,
            'id_ruangan'   => $ruangan->id_ruangan,
            'waktu'        => now()->subDays(2),
            'durasi_menit' => 30,
            'catatan'      => 'Diskusi disetujui',
            'status'       => 'disetujui',
        ]);

        Undangan::forceCreate([
            'id_pengguna'  => $pengunjung->id_pengguna,
            'id_ruangan'   => $ruangan->id_ruangan,
            'waktu'        => now()->subDay(),
            'durasi_menit' => 45,
            'catatan'      => 'Diskusi ditolak',
            'status'       => 'ditolak',
            'alasan'       => 'Jadwal bentrok',
        ]);

        Undangan::forceCreate([
            'id_pengguna'  => $pengunjung->id_pengguna,
            'id_ruangan'   => $ruangan->id_ruangan,
            'waktu'        => now()->addDay(),
            'durasi_menit' => 30,
            'catatan'      => 'Diskusi dibatalkan',
            'status'       => 'dibatalkan',
        ]);

        // Kreator melihat seluruh riwayat di pamerannya sebagai peran kreator
        $resKreator = $this->actingAs($kreator, 'sanctum')
            ->getJson('/api/undangan/riwayat?peran=kreator');
        $resKreator->assertOk()
            ->assertJsonPath('data.total', 3)
            ->assertJsonPath('data.data.0.peran_saya', 'kreator');

        // Filter status=ditolak
        $resDitolak = $this->actingAs($pengunjung, 'sanctum')
            ->getJson('/api/undangan/riwayat?status=ditolak&peran=pengunjung');
        $resDitolak->assertOk()
            ->assertJsonPath('data.total', 1)
            ->assertJsonPath('data.data.0.status', 'ditolak')
            ->assertJsonPath('data.data.0.peran_saya', 'pengunjung');

        // Orang lain tidak boleh melihat riwayat milik kreator/pengunjung
        $resLain = $this->actingAs($orangLain, 'sanctum')
            ->getJson('/api/undangan/riwayat');
        $resLain->assertOk()
            ->assertJsonPath('data.total', 0);

        // Anti N+1 query check
        DB::flushQueryLog();
        DB::enableQueryLog();
        $this->actingAs($kreator, 'sanctum')->getJson('/api/undangan/riwayat')->assertOk();
        $queries = DB::getQueryLog();
        DB::disableQueryLog();
        $this->assertLessThanOrEqual(8, count($queries), 'Endpoint riwayat tidak boleh memiliki N+1 query.');
    }
}
