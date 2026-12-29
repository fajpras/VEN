<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class KaryaControllerTest extends TestCase
{
    use DatabaseTransactions;

    private Pengguna $pengguna;

    private Kategori $kategori;

    protected function setUp(): void
    {
        parent::setUp();

        $this->assertSame(
            'ven_testing',
            DB::connection('mysql')->getDatabaseName(),
            'Test harus menggunakan database ven_testing.'
        );

        $this->withoutMiddleware(PilihKoneksi::class);
        Storage::fake('local');

        $this->pengguna = Pengguna::factory()->create(['status' => 'aktif']);
        $this->kategori = Kategori::firstOrCreate(['kategori' => 'Uji Controller '.uniqid()]);
    }

    public function test_200_get_all_dapat_mengambil_daftar_karya(): void
    {
        Sanctum::actingAs($this->pengguna);

        for ($i = 1; $i <= 3; $i++) {
            Karya::create([
                'id_pengguna' => $this->pengguna->id_pengguna,
                'id_kategori' => $this->kategori->id_kategori,
                'judul' => "Karya Uji {$i}",
                'jenis' => 'poster',
                'deskripsi' => "Deskripsi {$i}",
                'file' => "karya/uji_{$i}.png",
            ]);
        }

        $response = $this->getJson('/api/karya?milikku=1');

        $response->assertStatus(200)
            ->assertOk()
            ->assertJsonCount(3, 'data.data')
            ->assertJson([
                'message' => 'OK',
            ]);
    }

    public function test_get_detail_karya_by_id(): void
    {
        Sanctum::actingAs($this->pengguna);

        $karya = Karya::create([
            'id_pengguna' => $this->pengguna->id_pengguna,
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Detail Karya Uji',
            'jenis' => 'poster',
            'deskripsi' => 'Deskripsi detail karya.',
            'file' => 'karya/detail.png',
        ]);

        $response = $this->getJson("/api/karya/{$karya->id_karya}");

        $response->assertOk()
            ->assertJson([
                'data' => [
                    'id_karya' => $karya->id_karya,
                    'judul' => 'Detail Karya Uji',
                ],
            ]);
    }

    public function test_201_post_create_dapat_membuat_karya_baru(): void
    {
        Sanctum::actingAs($this->pengguna);

        $response = $this->post('/api/karya', [
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Poster Baru Controller',
            'jenis' => 'poster',
            'deskripsi' => 'Deskripsi poster baru.',
            'file' => UploadedFile::fake()->image('poster_baru.jpg', 800, 1200),
        ], ['Accept' => 'application/json']);

        $response->assertCreated()
            ->assertJson([
                'data' => [
                    'judul' => 'Poster Baru Controller',
                    'jenis' => 'poster',
                ],
            ]);

        $this->assertDatabaseHas('karya', [
            'id_pengguna' => $this->pengguna->id_pengguna,
            'judul' => 'Poster Baru Controller',
        ]);
    }

    public function test_put_update_dapat_memperbarui_karya(): void
    {
        Sanctum::actingAs($this->pengguna);

        $karya = Karya::create([
            'id_pengguna' => $this->pengguna->id_pengguna,
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Judul Sebelum Update',
            'jenis' => 'poster',
            'deskripsi' => 'Deskripsi lama.',
            'file' => 'karya/sebelum.png',
        ]);

        $response = $this->putJson("/api/karya/{$karya->id_karya}", [
            'judul' => 'Judul Sesudah Update',
            'deskripsi' => 'Deskripsi baru.',
        ]);

        $response->assertOk()
            ->assertJson([
                'data' => [
                    'id_karya' => $karya->id_karya,
                    'judul' => 'Judul Sesudah Update',
                ],
            ]);

        $this->assertDatabaseHas('karya', [
            'id_karya' => $karya->id_karya,
            'judul' => 'Judul Sesudah Update',
        ]);
    }

    public function test_delete_destroy_dapat_menghapus_karya(): void
    {
        Sanctum::actingAs($this->pengguna);

        $karya = Karya::create([
            'id_pengguna' => $this->pengguna->id_pengguna,
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Karya Akan Dihapus API',
            'jenis' => 'poster',
            'deskripsi' => 'Akan dihapus via DELETE.',
            'file' => 'karya/hapus.png',
        ]);

        $response = $this->deleteJson("/api/karya/{$karya->id_karya}");

        $response->assertOk();
        $this->assertSoftDeleted('karya', ['id_karya' => $karya->id_karya]);
    }

    public function test_validation_error_ketika_input_tidak_valid(): void
    {
        Sanctum::actingAs($this->pengguna);

        // Laravel mengembalikan HTTP 422 Unprocessable Content untuk validation error
        $response = $this->postJson('/api/karya', [
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => '',
            'jenis' => 'tidak-valid',
        ]);

        $response->assertStatus(422)
            ->assertJsonValidationErrors(['judul', 'jenis', 'file']);
    }

    public function test_404_not_found_jika_karya_tidak_ditemukan(): void
    {
        Sanctum::actingAs($this->pengguna);

        $response = $this->getJson('/api/karya/00000000-0000-0000-0000-000000000000');

        $response->assertNotFound();
    }

    public function test_401_unauthorized_jika_tanpa_token(): void
    {
        $response = $this->getJson('/api/karya');

        $response->assertUnauthorized();
    }
}
