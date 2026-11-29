<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Karya;
use App\Models\Kategori;
use App\Models\LogKeamanan;
use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\Hash;
use Tests\TestCase;

/**
 * Audit keamanan data & kontrol akses API/Web VEN:
 * - Tidak ada kebocoran PII (email, kata_sandi, google_id, nomor_hp, role) pada profil publik.
 * - Akun nonaktif/diblokir tidak dapat diakses via endpoint profil publik.
 * - Endpoint sensitif menolak akses tanpa autentikasi (401).
 * - Seluruh respons menyertakan HTTP security headers (nosniff, DENY, Referrer-Policy).
 */
class AuditKeamananDataTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
    }

    public function test_detail_profil_publik_tidak_membocorkan_data_sensitif(): void
    {
        $pemirsa = Pengguna::factory()->create(['status' => 'aktif']);
        $target = Pengguna::factory()->create([
            'status' => 'aktif',
            'email' => 'rahasia.target@ven.test',
            'nomor_hp' => '081234567890',
        ]);

        $response = $this->actingAs($pemirsa, 'sanctum')
            ->getJson('/api/pengguna/'.$target->id_pengguna);

        $response->assertOk();
        $pengguna = $response->json('data.pengguna');

        $this->assertArrayHasKey('id_pengguna', $pengguna);
        $this->assertArrayHasKey('nama', $pengguna);
        $this->assertArrayHasKey('nama_panggilan', $pengguna);
        $this->assertArrayNotHasKey('email', $pengguna);
        $this->assertArrayNotHasKey('kata_sandi', $pengguna);
        $this->assertArrayNotHasKey('google_id', $pengguna);
        $this->assertArrayNotHasKey('google_id_bidx', $pengguna);
        $this->assertArrayNotHasKey('nomor_hp', $pengguna);
        $this->assertArrayNotHasKey('role', $pengguna);
    }

    public function test_detail_profil_publik_menolak_akun_nonaktif(): void
    {
        $pemirsa = Pengguna::factory()->create(['status' => 'aktif']);
        $nonaktif = Pengguna::factory()->create(['status' => 'nonaktifkan']);

        $this->actingAs($pemirsa, 'sanctum')
            ->getJson('/api/pengguna/'.$nonaktif->id_pengguna)
            ->assertStatus(404);
    }

    public function test_endpoint_terproteksi_menolak_request_tanpa_token(): void
    {
        $target = Pengguna::factory()->create(['status' => 'aktif']);

        foreach ([
            '/api/profil',
            '/api/karya',
            '/api/pameran',
            '/api/undangan',
            '/api/pencarian?q=test&tipe=semua',
            '/api/pengguna/'.$target->id_pengguna,
        ] as $endpoint) {
            $this->getJson($endpoint)->assertStatus(401);
        }
    }

    public function test_respons_api_dan_web_menyertakan_security_headers(): void
    {
        $apiResp = $this->getJson('/api/profil');
        $apiResp->assertHeader('X-Content-Type-Options', 'nosniff');
        $apiResp->assertHeader('X-Frame-Options', 'DENY');
        $apiResp->assertHeader('Referrer-Policy', 'strict-origin-when-cross-origin');

        $webResp = $this->get('/admin/login');
        $webResp->assertHeader('X-Content-Type-Options', 'nosniff');
        $webResp->assertHeader('X-Frame-Options', 'DENY');
        $webResp->assertHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    }

    public function test_admin_tidak_dapat_menangguhkan_sesama_admin_atau_diri_sendiri(): void
    {
        $adminA = Pengguna::factory()->create(['role' => 'admin', 'status' => 'aktif']);
        $adminB = Pengguna::factory()->create(['role' => 'admin', 'status' => 'aktif']);

        $this->actingAs($adminA, 'web')
            ->post(route('admin.accounts.suspend', $adminB->id_pengguna), [
                'jenis_sanksi' => 'ditangguhkan',
                'alasan' => 'Percobaan self/peer admin suspend',
                'duration' => '7d',
            ])
            ->assertRedirect(route('admin.accounts'))
            ->assertSessionHas('error');

        $this->assertSame('aktif', $adminB->fresh()->status);

        $this->actingAs($adminA, 'web')
            ->post(route('admin.accounts.suspend', $adminA->id_pengguna), [
                'jenis_sanksi' => 'diblokir',
                'alasan' => 'Self ban',
                'duration' => 'permanent',
            ])
            ->assertRedirect(route('admin.accounts'))
            ->assertSessionHas('error');

        $this->assertSame('aktif', $adminA->fresh()->status);
    }

    public function test_login_admin_nonaktif_dan_non_admin_ditolak_serta_tercatat(): void
    {
        $nonAdmin = Pengguna::factory()->create([
            'role' => 'pengguna',
            'status' => 'aktif',
            'kata_sandi' => Hash::make('Rahasia#123'),
        ]);

        $this->post('/admin/login', [
            'email' => $nonAdmin->email,
            'password' => 'Rahasia#123',
        ])->assertSessionHasErrors([
            'email' => 'Invalid email or password provided.',
        ]);

        $this->assertDatabaseHas('log_keamanan', [
            'id_pengguna' => $nonAdmin->id_pengguna,
            'event' => 'login_ditolak',
        ]);

        $adminNonaktif = Pengguna::factory()->create([
            'role' => 'admin',
            'status' => 'ditangguhkan',
            'kata_sandi' => Hash::make('Rahasia#123'),
        ]);

        $this->post('/admin/login', [
            'email' => $adminNonaktif->email,
            'password' => 'Rahasia#123',
        ])->assertSessionHasErrors('email');

        $this->assertGuest('web');
        $this->assertTrue(
            LogKeamanan::where('id_pengguna', $adminNonaktif->id_pengguna)
                ->where('event', 'login_ditolak')
                ->exists()
        );
    }

    public function test_hapus_karya_melakukan_soft_delete_bukan_force_delete(): void
    {
        $pemilik = Pengguna::factory()->create(['status' => 'aktif']);
        $kategori = Kategori::first() ?? Kategori::create(['kategori' => 'Lukisan']);

        $karya = Karya::create([
            'id_pengguna' => $pemilik->id_pengguna,
            'id_kategori' => $kategori->id_kategori,
            'judul' => 'Karya Uji Soft Delete',
            'jenis' => 'poster',
            'deskripsi' => 'Uji hapus lunak',
            'file' => 'karya/uji-soft-delete.png',
        ]);

        $this->actingAs($pemilik, 'sanctum')
            ->deleteJson('/api/karya/'.$karya->id_karya)
            ->assertOk();

        $this->assertSoftDeleted('karya', ['id_karya' => $karya->id_karya]);
    }
}
