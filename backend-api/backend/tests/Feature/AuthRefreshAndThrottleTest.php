<?php

namespace Tests\Feature;

use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Laravel\Sanctum\PersonalAccessToken;
use Tests\TestCase;

class AuthRefreshAndThrottleTest extends TestCase
{
    use DatabaseTransactions;

    public function test_refresh_memperpanjang_expires_at_token_aktif_tanpa_mencabut_akun_lain(): void
    {
        $akunA = Pengguna::create([
            'nama' => 'Akun A',
            'nama_panggilan' => 'akun_a_'.random_int(1000, 9999),
            'email' => 'akun_a_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);

        $akunB = Pengguna::create([
            'nama' => 'Akun B',
            'nama_panggilan' => 'akun_b_'.random_int(1000, 9999),
            'email' => 'akun_b_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);

        $tokenA = $this->postJson('/api/auth/masuk', [
            'identitas' => $akunA->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk()->json('data.token');

        DB::setDefaultConnection('mysql');

        $tokenB = $this->postJson('/api/auth/masuk', [
            'identitas' => $akunB->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk()->json('data.token');

        DB::setDefaultConnection('mysql');

        // Simulasikan token A tinggal 1 hari sebelum kedaluwarsa
        $patA = PersonalAccessToken::findToken($tokenA);
        $this->assertNotNull($patA);
        $patA->forceFill(['expires_at' => now()->addDay()])->save();
        $oldExpiry = $patA->fresh()->expires_at;

        // Refresh token A
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $refreshRes = $this->postJson('/api/auth/refresh', [], [
            'Authorization' => 'Bearer '.$tokenA,
        ]);

        $refreshRes->assertOk()
            ->assertJsonPath('data.token', $tokenA)
            ->assertJsonPath('data.pengguna.id_pengguna', $akunA->id_pengguna);

        $newExpiryIso = $refreshRes->json('data.expires_at');
        $this->assertNotEmpty($newExpiryIso);
        $this->assertTrue(Carbon::parse($newExpiryIso)->greaterThan($oldExpiry));

        // Token B milik akun berbeda tetap valid dan tidak ikut dicabut
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $this->getJson('/api/profil', ['Authorization' => 'Bearer '.$tokenB])
            ->assertOk()
            ->assertJsonPath('data.id_pengguna', $akunB->id_pengguna);
    }

    public function test_logout_dan_login_ulang_berkali_kali_tidak_terkena_throttle_ketat(): void
    {
        $pengguna = Pengguna::create([
            'nama' => 'Uji Throttle',
            'nama_panggilan' => 'throttle_'.random_int(1000, 9999),
            'email' => 'throttle_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);

        // Sebelumnya batas login hanya 5/menit; sekarang 8 siklus logout+login berturut-turut harus sukses
        for ($i = 0; $i < 8; $i++) {
            app('auth')->forgetGuards();
            DB::setDefaultConnection('mysql');

            $login = $this->postJson('/api/auth/masuk', [
                'identitas' => $pengguna->email,
                'kata_sandi' => 'Rahasia123!',
            ]);
            $login->assertOk();
            $token = $login->json('data.token');

            app('auth')->forgetGuards();
            DB::setDefaultConnection('mysql');
            $this->postJson('/api/auth/keluar', [], [
                'Authorization' => 'Bearer '.$token,
            ])->assertOk();
        }
    }
}
