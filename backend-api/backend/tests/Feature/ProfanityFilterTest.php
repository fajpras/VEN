<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Kategori;
use App\Models\Model3D;
use App\Models\Pengguna;
use App\Services\ProfanityFilter;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

class ProfanityFilterTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
    }

    public function test_profanity_filter_mendeteksi_kata_kasar_dan_leetspeak_tanpa_false_positive(): void
    {
        $this->assertTrue(ProfanityFilter::containsProfanity('Pameran anjing banget'));
        $this->assertTrue(ProfanityFilter::containsProfanity('Judul anj1ng dan g0blok'));
        $this->assertTrue(ProfanityFilter::containsProfanity('Konten b0kep dan mesum'));

        // Kata normal yang mengandung substring kata terlarang tidak boleh ditolak
        $this->assertFalse(ProfanityFilter::containsProfanity('Detail analisis desain klasik yang berhasil'));
    }

    public function test_pameran_menolak_judul_berisi_kata_kasar(): void
    {
        Storage::fake('public');
        $user = Pengguna::factory()->create(['status' => 'aktif']);
        $model = Model3D::first() ?? Model3D::create([
            'nama' => 'Hall Test',
            'jenis' => 'hall',
            'file' => 'models/halls/template01.glb',
            'kapasitas' => '9',
            'gambar' => 'models/halls/preview_template01.png',
        ]);

        $response = $this->actingAs($user, 'sanctum')->post('/api/pameran', [
            'id_model' => $model->id_model,
            'judul' => 'Pameran Bangsat 2026',
            'tipe' => 'kecil',
            'warna' => '#FFFFFF',
            'banner' => UploadedFile::fake()->image('banner.jpg'),
        ], ['Accept' => 'application/json']);

        $response->assertStatus(422)
            ->assertJsonValidationErrors(['judul']);
    }

    public function test_karya_menolak_judul_dan_deskripsi_berisi_kata_kasar(): void
    {
        Storage::fake('local');
        $user = Pengguna::factory()->create(['status' => 'aktif']);
        $kategori = Kategori::first() ?? Kategori::create(['kategori' => '3D']);

        $response = $this->actingAs($user, 'sanctum')->post('/api/karya', [
            'id_kategori' => $kategori->id_kategori,
            'judul' => 'Karya g0blok',
            'jenis' => 'poster',
            'deskripsi' => 'Ini deskripsi kontol',
            'file' => UploadedFile::fake()->image('karya.jpg'),
        ], ['Accept' => 'application/json']);

        $response->assertStatus(422)
            ->assertJsonValidationErrors(['judul', 'deskripsi']);
    }

    public function test_profil_dan_diskusi_menolak_kata_kasar(): void
    {
        $user = Pengguna::factory()->create(['status' => 'aktif']);
        $creator = Pengguna::factory()->create(['status' => 'aktif']);
        $model = Model3D::first() ?? Model3D::create([
            'nama' => 'Hall Diskusi',
            'jenis' => 'hall',
            'file' => 'models/halls/template01.glb',
            'kapasitas' => '9',
            'gambar' => 'models/halls/preview_template01.png',
        ]);
        $pameran = $creator->pameran()->create([
            'id_model' => $model->id_model,
            'judul' => 'Pameran Bersih',
            'banner' => 'pameran/banner/test.jpg',
            'tipe' => 'kecil',
            'warna' => '#FFFFFF',
        ]);

        $this->actingAs($user, 'sanctum')->putJson('/api/profil', [
            'nama' => 'User Sopan',
            'deskripsi' => 'Bio ini tolol sekali',
        ])->assertStatus(422)->assertJsonValidationErrors(['deskripsi']);

        $this->actingAs($user, 'sanctum')->postJson('/api/undangan', [
            'id_pameran' => $pameran->id_pameran,
            'waktu' => now()->addDay()->toIso8601String(),
            'catatan' => 'Diskusi tentang hal mesum',
        ])->assertStatus(422)->assertJsonValidationErrors(['catatan']);
    }
}
