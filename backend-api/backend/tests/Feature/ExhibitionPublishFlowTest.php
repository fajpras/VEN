<?php

namespace Tests\Feature;

use App\Models\LogKeamanan;
use App\Models\Model3D;
use App\Models\Pengguna;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class ExhibitionPublishFlowTest extends TestCase
{
    protected Pengguna $user;

    protected function setUp(): void
    {
        parent::setUp();

        Storage::fake('public');

        \App\Models\Kategori::firstOrCreate(['kategori' => 'General']);

        // Buat atau ambil pengguna aktif untuk pengujian
        $this->user = Pengguna::firstOrCreate(
            ['email' => 'user_test_publish@example.com'],
            [
                'nama' => 'Test User Publish',
                'nama_panggilan' => 'Tester',
                'kata_sandi' => bcrypt('password123'),
                'status_akun' => 'aktif',
            ]
        );

        Sanctum::actingAs($this->user);
    }

    protected function tearDown(): void
    {
        DB::table('karya')->where('id_pengguna', $this->user->id_pengguna)->delete();
        DB::table('ruangan')->whereIn('id_pameran', function ($q) {
            $q->select('id_pameran')->from('pameran')->where('id_pengguna', $this->user->id_pengguna);
        })->delete();
        DB::table('pameran')->where('id_pengguna', $this->user->id_pengguna)->delete();

        parent::tearDown();
    }

    public function test_upload_banner_berhasil_dan_mengembalikan_url(): void
    {
        $file = UploadedFile::fake()->image('banner_pameran.jpg', 800, 600);

        $response = $this->postJson('/api/pameran/banner', [
            'banner' => $file,
        ]);

        $response->assertOk()
            ->assertJsonStructure([
                'message',
                'data' => ['url', 'path'],
            ]);
    }

    public function test_kata_kasar_menghasilkan_422_mengandung_kata_kasar(): void
    {
        $response = $this->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Anjing Liar',
            'description' => 'Deskripsi biasa',
        ]);

        $response->assertStatus(422)
            ->assertJson([
                'message' => 'mengandung kata kasar',
            ]);
    }

    public function test_panel_melebihi_batas_menghasilkan_422(): void
    {
        // Template01 maksimal 9 panel
        $items = [];
        for ($i = 0; $i < 10; $i++) {
            $items[] = [
                'prefabId' => 'Artwork Panel',
                'surface' => 'wall',
                'x' => 1.0,
                'y' => 1.0,
                'z' => 1.0,
            ];
        }

        $response = $this->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Bersih Normal',
            'description' => 'Deskripsi pameran',
            'items' => $items,
        ]);

        $response->assertStatus(422)
            ->assertJson([
                'message' => 'panel melebihi jumlah maksimal',
            ]);
    }

    public function test_objek_melebihi_batas_menghasilkan_422(): void
    {
        // Template01 maksimal 9 objek
        $items = [];
        for ($i = 0; $i < 10; $i++) {
            $items[] = [
                'prefabId' => 'Chair Modern',
                'surface' => 'floor',
                'x' => 1.0,
                'y' => 0.0,
                'z' => 1.0,
            ];
        }

        $response = $this->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Dekorasi Banyak',
            'description' => 'Deskripsi pameran',
            'items' => $items,
        ]);

        $response->assertStatus(422)
            ->assertJson([
                'message' => 'objek melebihi jumlah maksimal',
            ]);
    }

    public function test_publikasi_sukses_menghasilkan_200_dan_mencatat_log_keamanan(): void
    {
        $items = [
            [
                'prefabId' => 'Artwork Panel',
                'surface' => 'wall',
                'x' => 0.0,
                'y' => 1.5,
                'z' => 2.0,
                'rotY' => 0.0,
                'contentUrl' => 'https://example.com/poster.jpg',
            ],
            [
                'prefabId' => 'Modern Lamp',
                'surface' => 'floor',
                'x' => 1.0,
                'y' => 0.0,
                'z' => 1.0,
            ],
        ];

        $response = $this->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Seni Modern',
            'description' => 'Eksibisi seni visual kontemporer',
            'banner' => '/storage/pameran/banner/test.jpg',
            'wallColor' => '#FFFFFF',
            'items' => $items,
        ]);

        $response->assertOk()
            ->assertJson([
                'message' => 'pameran berhasil dipublikasi',
            ]);

        // Pastikan tercatat di log aktivitas
        $this->assertDatabaseHas('log_aktivitas', [
            'jenis' => 'pameran',
            'id_pengguna' => $this->user->id_pengguna,
            'status' => 'berhasil',
        ]);

        $idPameran = $response->json('data.id_pameran');

        // Pastikan tabel objek mencatat id_pameran
        $this->assertDatabaseHas('objek', [
            'id_pameran' => $idPameran,
            'jenis' => 'panel',
        ]);
        $this->assertDatabaseHas('objek', [
            'id_pameran' => $idPameran,
            'jenis' => 'aset',
        ]);

        // Pastikan tabel karya mencatat id_pameran
        $this->assertDatabaseHas('karya', [
            'id_pameran' => $idPameran,
            'id_pengguna' => $this->user->id_pengguna,
            'file' => 'https://example.com/poster.jpg',
        ]);
    }

    public function test_upload_media_karya_berhasil_dan_mengembalikan_url(): void
    {
        $file = UploadedFile::fake()->image('karya_lukisan.png', 1024, 1024);

        $response = $this->postJson('/api/karya/upload-media', [
            'file' => $file,
        ]);

        $response->assertOk()
            ->assertJsonStructure([
                'message',
                'data' => ['url', 'path'],
            ]);
    }

    public function test_publikasi_dan_update_dengan_1_panel_dinding_dan_9_objek_lantai_template01_berhasil(): void
    {
        $items = [
            [
                'prefabId' => 'Artwork Panel',
                'surface' => 'wall',
                'x' => 0.0,
                'y' => 1.5,
                'z' => 2.0,
                'rotY' => 0.0,
                'contentUrl' => 'https://example.com/poster.jpg',
                'artworkTitle' => 'Karya Utama',
            ],
        ];

        for ($i = 0; $i < 9; $i++) {
            $items[] = [
                'prefabId' => 'Chair Modern',
                'surface' => 'floor',
                'x' => (float) $i,
                'y' => 0.0,
                'z' => 1.0,
            ];
        }

        $resCreate = $this->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Penuh Valid',
            'description' => '1 panel dinding dan 9 objek lantai',
            'items' => $items,
        ]);

        $resCreate->assertOk()
            ->assertJson(['message' => 'pameran berhasil dipublikasi']);

        $idPameran = $resCreate->json('data.id_pameran');

        $resUpdate = $this->putJson("/api/exhibitions/{$idPameran}", [
            'templateId' => 'template01',
            'title' => 'Pameran Penuh Valid Diperbarui',
            'description' => 'Tetap 1 panel + 9 objek lantai',
            'items' => $items,
        ]);

        $resUpdate->assertOk()
            ->assertJson(['message' => 'pameran berhasil diperbarui']);

        // Tambah 1 objek lantai lagi (total 10 objek) -> harus ditolak 422 dengan alasan jelas
        $items[] = [
            'prefabId' => 'Table Round',
            'surface' => 'floor',
            'x' => 5.0,
            'y' => 0.0,
            'z' => 2.0,
        ];

        $this->putJson("/api/exhibitions/{$idPameran}", [
            'templateId' => 'template01',
            'title' => 'Pameran Kelebihan Objek',
            'items' => $items,
        ])->assertStatus(422)
            ->assertJson(['message' => 'objek melebihi jumlah maksimal']);
    }

    public function test_menghapus_panel_berisi_karya_saat_update_ikut_menghapus_karya(): void
    {
        $resCreate = $this->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Dua Panel Karya',
            'description' => 'Menguji sinkronisasi hapus panel dan karya',
            'items' => [
                [
                    'prefabId' => 'Artwork Panel',
                    'surface' => 'wall',
                    'x' => 0.0,
                    'y' => 1.5,
                    'z' => 2.0,
                    'rotY' => 0.0,
                    'contentUrl' => 'https://example.com/karya-pertahankan.jpg',
                    'artworkTitle' => 'Karya Dipertahankan',
                    'artworkDescription' => 'Karya ini tetap berada di panel',
                ],
                [
                    'prefabId' => 'Artwork Panel',
                    'surface' => 'wall',
                    'x' => 2.0,
                    'y' => 1.5,
                    'z' => 2.0,
                    'rotY' => 0.0,
                    'contentUrl' => 'https://example.com/karya-dihapus.jpg',
                    'artworkTitle' => 'Karya Akan Dihapus',
                    'artworkDescription' => 'Panel ini akan dihapus dari editor 3D',
                ],
            ],
        ]);

        $resCreate->assertOk();
        $idPameran = $resCreate->json('data.id_pameran');

        $karyaDipertahankan = \App\Models\Karya::where('id_pameran', $idPameran)
            ->where('judul', 'Karya Dipertahankan')
            ->firstOrFail();
        $karyaDihapus = \App\Models\Karya::where('id_pameran', $idPameran)
            ->where('judul', 'Karya Akan Dihapus')
            ->firstOrFail();

        // Update pameran dengan hanya menyisakan panel pertama (panel kedua dihapus di editor 3D)
        $resUpdate = $this->putJson("/api/exhibitions/{$idPameran}", [
            'templateId' => 'template01',
            'title' => 'Pameran Satu Panel Tersisa',
            'description' => 'Panel kedua sudah dihapus',
            'items' => [
                [
                    'prefabId' => 'Artwork Panel',
                    'surface' => 'wall',
                    'x' => 0.0,
                    'y' => 1.5,
                    'z' => 2.0,
                    'rotY' => 0.0,
                    'karyaId' => $karyaDipertahankan->id_karya,
                    'contentUrl' => 'https://example.com/karya-pertahankan.jpg',
                    'artworkTitle' => 'Karya Dipertahankan',
                    'artworkDescription' => 'Karya ini tetap berada di panel',
                ],
            ],
        ]);

        $resUpdate->assertOk()
            ->assertJson(['message' => 'pameran berhasil diperbarui']);

        // Karya pada panel yang dipertahankan tetap aktif & terpasang pada objek baru
        $karyaDipertahankan->refresh();
        $this->assertNull($karyaDipertahankan->deleted_at);
        $this->assertNotNull($karyaDipertahankan->id_objek);

        // Karya pada panel yang dihapus harus ikut di-soft-delete
        $this->assertSoftDeleted('karya', [
            'id_karya' => $karyaDihapus->id_karya,
        ]);
    }
}
