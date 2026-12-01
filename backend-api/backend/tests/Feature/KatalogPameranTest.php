<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Tests\TestCase;

class KatalogPameranTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
    }

    public function test_katalog_karya_per_pameran_dengan_paginasi_dan_filter(): void
    {
        $kreator = Pengguna::factory()->create(['status' => 'aktif']);
        $pengunjung = Pengguna::factory()->create(['status' => 'aktif']);
        $kategori = Kategori::first() ?? Kategori::create(['kategori' => 'Seni 3D']);
        $model = Model3D::first() ?? Model3D::create(['nama' => 'Hall Test', 'jenis' => 'hall', 'file' => 'template01', 'kapasitas' => 10, 'gambar' => 'model/template01.png']);

        $pameranA = Pameran::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_model'    => $model->id_model,
            'judul'       => 'Pameran Katalog A',
            'deskripsi'   => 'Deskripsi pameran A',
            'banner'      => 'banner/katalog-a.png',
            'tipe'        => 'kecil',
            'visibilitas' => 'publik',
        ]);

        $pameranB = Pameran::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_model'    => $model->id_model,
            'judul'       => 'Pameran Katalog B',
            'deskripsi'   => 'Deskripsi pameran B',
            'banner'      => 'banner/katalog-b.png',
            'tipe'        => 'kecil',
            'visibilitas' => 'publik',
        ]);

        Karya::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_pameran'  => $pameranA->id_pameran,
            'id_kategori' => $kategori->id_kategori,
            'judul'       => 'Poster Langit Senja',
            'jenis'       => 'poster',
            'deskripsi'   => 'Karya poster di Pameran A',
            'file'        => 'karya/poster-a.png',
        ]);

        Karya::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_pameran'  => $pameranA->id_pameran,
            'id_kategori' => $kategori->id_kategori,
            'judul'       => 'Video Animasi Galeri',
            'jenis'       => 'video',
            'deskripsi'   => 'Karya video di Pameran A',
            'file'        => 'karya/video-a.mp4',
        ]);

        // Karya di pameran B tidak boleh muncul di katalog pameran A
        Karya::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_pameran'  => $pameranB->id_pameran,
            'id_kategori' => $kategori->id_kategori,
            'judul'       => 'Karya Pameran Lain',
            'jenis'       => 'poster',
            'deskripsi'   => 'Karya di Pameran B',
            'file'        => 'karya/poster-b.png',
        ]);

        $res = $this->actingAs($pengunjung, 'sanctum')
            ->getJson("/api/pameran/{$pameranA->id_pameran}/karya");

        $res->assertOk()
            ->assertJsonPath('data.pameran.id_pameran', (string) $pameranA->id_pameran)
            ->assertJsonPath('data.total', 2);

        $resVideo = $this->actingAs($pengunjung, 'sanctum')
            ->getJson("/api/pameran/{$pameranA->id_pameran}/karya?jenis=video");

        $resVideo->assertOk()
            ->assertJsonPath('data.total', 1)
            ->assertJsonPath('data.data.0.judul', 'Video Animasi Galeri');
    }

    public function test_katalog_karya_bebas_n_plus_one_query(): void
    {
        $kreator = Pengguna::factory()->create(['status' => 'aktif']);
        $pengunjung = Pengguna::factory()->create(['status' => 'aktif']);
        $kategori = Kategori::first() ?? Kategori::create(['kategori' => 'Seni Digital']);
        $model = Model3D::first() ?? Model3D::create(['nama' => 'Hall N1', 'jenis' => 'hall', 'file' => 'template01', 'kapasitas' => 10, 'gambar' => 'model/template01.png']);

        $pameran = Pameran::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_model'    => $model->id_model,
            'judul'       => 'Pameran Anti N+1',
            'deskripsi'   => 'Uji performa query',
            'banner'      => 'banner/n1.png',
            'tipe'        => 'kecil',
            'visibilitas' => 'publik',
        ]);

        for ($i = 1; $i <= 6; $i++) {
            Karya::create([
                'id_pengguna' => $kreator->id_pengguna,
                'id_pameran'  => $pameran->id_pameran,
                'id_kategori' => $kategori->id_kategori,
                'judul'       => "Karya Uji #{$i}",
                'jenis'       => 'poster',
                'deskripsi'   => "Deskripsi #{$i}",
                'file'        => "karya/uji-{$i}.png",
            ]);
        }

        \Illuminate\Support\Facades\DB::flushQueryLog();
        \Illuminate\Support\Facades\DB::enableQueryLog();

        $res = $this->actingAs($pengunjung, 'sanctum')
            ->getJson("/api/pameran/{$pameran->id_pameran}/karya");

        $queries = \Illuminate\Support\Facades\DB::getQueryLog();
        \Illuminate\Support\Facades\DB::disableQueryLog();

        $res->assertOk()->assertJsonPath('data.total', 6);
        $this->assertLessThanOrEqual(6, count($queries), 'Endpoint katalog tidak boleh memiliki N+1 query.');
    }
}
