<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\FcmToken;
use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Services\Ai\LayananAsistenVen;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\URL;
use Tests\TestCase;

class DeactivatedAccountHidingTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
    }

    public function test_nonaktifkan_akun_menghapus_fcm_dan_menyembunyikan_semua_karya_pameran_hingga_login_ulang(): void
    {
        $pemilik = Pengguna::factory()->create([
            'nama' => 'Kreator Nonaktif',
            'nama_panggilan' => 'kreator_nonaktif_'.random_int(1000, 9999),
            'email' => 'nonaktif_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);
        $pemirsa = Pengguna::factory()->create(['status' => 'aktif']);

        $kategori = Kategori::firstOrCreate(['kategori' => '3D']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Template Test Deactivated'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );

        $pameran = Pameran::create([
            'id_pengguna' => $pemilik->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Rahasia Nonaktif '.uniqid(),
            'banner' => 'pameran/banner/test.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);

        $karya = Karya::create([
            'id_pengguna' => $pemilik->id_pengguna,
            'id_pameran' => $pameran->id_pameran,
            'id_kategori' => $kategori->id_kategori,
            'judul' => 'Karya Rahasia Nonaktif '.uniqid(),
            'jenis' => 'poster',
            'deskripsi' => 'Deskripsi karya nonaktif',
            'file' => 'karya/test.jpg',
        ]);

        FcmToken::create([
            'id_pengguna' => $pemilik->id_pengguna,
            'token' => 'fcm_token_nonaktif_1234567890',
            'platform' => 'android',
        ]);

        $tokenPemilik = $pemilik->createToken('mobile')->plainTextToken;

        // Pemilik menonaktifkan akunnya sendiri
        $this->withHeader('Authorization', 'Bearer '.$tokenPemilik)
            ->putJson('/api/profil/status', [
                'status' => 'nonaktifkan',
                'kata_sandi' => 'Rahasia123!',
            ])
            ->assertOk();

        // Token & FCM token pemilik harus terhapus
        $this->assertSame(0, $pemilik->tokens()->count());
        $this->assertSame(0, FcmToken::where('id_pengguna', $pemilik->id_pengguna)->count());

        // Karya, pameran, detail, katalog, room-dto, pencarian, undangan, dan AI context tidak boleh menampilkan data akun nonaktif
        $this->actingAs($pemirsa, 'sanctum')->getJson('/api/karya/'.$karya->id_karya)->assertNotFound();
        $this->actingAs($pemirsa, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran)->assertNotFound();
        $this->actingAs($pemirsa, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran.'/karya')->assertNotFound();
        $this->actingAs($pemirsa, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran.'/room-dto')->assertNotFound();
        $this->actingAs($pemirsa, 'sanctum')->getJson('/api/pengguna/'.$pemilik->id_pengguna)->assertNotFound();

        $signedBerkas = URL::temporarySignedRoute('karya.berkas', now()->addMinutes(10), ['karya' => $karya->id_karya]);
        $this->get($signedBerkas)->assertNotFound();

        $searchRes = $this->actingAs($pemirsa, 'sanctum')
            ->getJson('/api/pencarian?q='.urlencode($karya->judul))
            ->assertOk();
        $this->assertEmpty($searchRes->json('data.karya'));

        $searchPameran = $this->actingAs($pemirsa, 'sanctum')
            ->getJson('/api/pencarian?tipe=pameran&q='.urlencode($pameran->judul))
            ->assertOk();
        $this->assertEmpty($searchPameran->json('data.data'));

        $karyaIndexIds = array_column(
            $this->actingAs($pemirsa, 'sanctum')->getJson('/api/karya?judul='.urlencode($karya->judul))->assertOk()->json('data.data'),
            'id_karya'
        );
        $this->assertNotContains($karya->id_karya, $karyaIndexIds);

        $pameranIndexIds = array_column(
            $this->actingAs($pemirsa, 'sanctum')->getJson('/api/pameran?judul='.urlencode($pameran->judul))->assertOk()->json('data.data'),
            'id_pameran'
        );
        $this->assertNotContains($pameran->id_pameran, $pameranIndexIds);

        // Mengundang pemilik pameran yang nonaktif ditolak 404
        $this->actingAs($pemirsa, 'sanctum')->postJson('/api/undangan', [
            'id_pameran' => $pameran->id_pameran,
            'waktu' => now()->addDay()->toIso8601String(),
            'durasi_menit' => 30,
            'catatan' => 'Permintaan diskusi',
        ])->assertNotFound();

        // LayananAsistenVen tidak menyertakan karya/pameran pemilik nonaktif dalam konteks AI
        $aiContext = app(LayananAsistenVen::class)->bangunKonteks($karya->judul.' '.$pameran->judul);
        $this->assertStringNotContainsString($karya->judul, $aiContext);
        $this->assertStringNotContainsString($pameran->judul, $aiContext);

        // Login ulang mengaktifkan kembali akun & memulihkan visibilitas karya/pameran
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $this->postJson('/api/auth/masuk', [
            'identitas' => $pemilik->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk();

        $this->actingAs($pemirsa, 'sanctum')->getJson('/api/karya/'.$karya->id_karya)->assertOk();
        $this->actingAs($pemirsa, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran)->assertOk();
    }
}
