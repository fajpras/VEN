<?php

namespace Tests\Feature;

use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\DB;
use Laravel\Sanctum\PersonalAccessToken;
use Tests\TestCase;

/**
 * Bukti lifecycle token Sanctum: valid, invalid, revoked, dan expired.
 * Token VEN berlaku 30 hari, satu sesi aktif per akun (login baru mencabut
 * token lama), refresh memperpanjang expires_at, logout mencabut token.
 */
class TokenLifecycleTest extends TestCase
{
    use DatabaseTransactions;

    private Pengguna $pengguna;

    protected function setUp(): void
    {
        parent::setUp();

        $this->pengguna = Pengguna::create([
            'nama' => 'Pengguna Uji Token',
            'nama_panggilan' => 'uji_token_' . random_int(1000, 9999),
            'email' => 'token_lifecycle_' . random_int(1000, 9999) . '@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);
    }

    protected function tearDown(): void
    {
        DB::setDefaultConnection('mysql');
        parent::tearDown();
    }

    private function masuk(): string
    {
        $token = $this->postJson('/api/auth/masuk', [
            'identitas' => $this->pengguna->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk()->json('data.token');

        $this->assertNotEmpty($token);

        return $token;
    }

    private function aksesProfil(string $token)
    {
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');

        return $this->getJson('/api/profil', ['Authorization' => 'Bearer ' . $token]);
    }

    public function test_token_valid_dapat_mengakses_endpoint_terproteksi(): void
    {
        $token = $this->masuk();

        $this->aksesProfil($token)
            ->assertOk()
            ->assertJsonPath('data.id_pengguna', $this->pengguna->id_pengguna);
    }

    public function test_token_tidak_valid_ditolak_401(): void
    {
        $this->aksesProfil('token-palsu-yang-tidak-ada-di-database')
            ->assertStatus(401);
    }

    public function test_token_dicabut_setelah_login_baru_dan_logout(): void
    {
        $tokenLama = $this->masuk();
        $tokenBaru = $this->masuk();

        // Login baru mencabut token sesi sebelumnya (single session).
        $this->aksesProfil($tokenLama)->assertStatus(401);
        $this->aksesProfil($tokenBaru)->assertOk();

        // Logout mencabut token yang dipakai.
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $this->postJson('/api/auth/keluar', [], ['Authorization' => 'Bearer ' . $tokenBaru])
            ->assertOk();

        $this->aksesProfil($tokenBaru)->assertStatus(401);
    }

    public function test_token_kedaluwarsa_ditolak_401(): void
    {
        $token = $this->masuk();

        // Simulasikan token lewat masa berlaku (default 30 hari).
        $pat = PersonalAccessToken::findToken($token);
        $this->assertNotNull($pat);
        $pat->forceFill(['expires_at' => now()->subMinute()])->save();

        $this->aksesProfil($token)->assertStatus(401);
    }

    public function test_refresh_memperpanjang_expires_at_tanpa_menerbitkan_token_baru(): void
    {
        $token = $this->masuk();

        $pat = PersonalAccessToken::findToken($token);
        $pat->forceFill(['expires_at' => now()->addDay()])->save();

        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $respons = $this->postJson('/api/auth/refresh', [], ['Authorization' => 'Bearer ' . $token]);

        $respons->assertOk()->assertJsonPath('data.token', $token);
        $this->assertTrue(
            $pat->fresh()->expires_at->greaterThan(now()->addDays(29)),
            'expires_at harus diperpanjang kembali ke ~30 hari.'
        );
    }
}
