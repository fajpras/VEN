<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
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
}
