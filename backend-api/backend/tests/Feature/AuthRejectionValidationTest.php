<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Pengguna;
use App\Models\SanksiAkun;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\RateLimiter;
use Tests\TestCase;

class AuthRejectionValidationTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        Mail::fake();
        RateLimiter::clear('auth-register|127.0.0.1');
        RateLimiter::clear('auth-login|127.0.0.1');
        RateLimiter::clear('auth-forgot|127.0.0.1');
    }

    public function test_registrasi_manual_kirim_otp_menolak_email_sudah_terdaftar(): void
    {
        $pengguna = Pengguna::factory()->create([
            'email' => 'terdaftar-manual-'.uniqid().'@ven.test',
            'status' => 'aktif',
        ]);

        $res = $this->postJson('/api/auth/daftar/kirim-otp', [
            'email' => $pengguna->email,
        ]);

        $res->assertStatus(422)
            ->assertJsonValidationErrors(['email']);

        Mail::assertNothingSent();
    }

    public function test_registrasi_google_menolak_email_atau_akun_sudah_terdaftar(): void
    {
        $email = 'terdaftar-google-'.uniqid().'@ven.test';
        Pengguna::factory()->create([
            'email' => $email,
            'status' => 'aktif',
        ]);

        Http::fake([
            'oauth2.googleapis.com/tokeninfo*' => Http::response([
                'iss' => 'https://accounts.google.com',
                'sub' => 'google-sub-dup-123',
                'email' => $email,
                'email_verified' => 'true',
                'name' => 'Google User',
                'picture' => 'https://example.com/p.png',
            ], 200),
        ]);

        $res = $this->postJson('/api/auth/google/daftar', [
            'id_token' => 'fake-google-id-token',
        ]);

        $res->assertStatus(409);
    }

    public function test_login_google_menolak_akun_belum_terdaftar(): void
    {
        Http::fake([
            'oauth2.googleapis.com/tokeninfo*' => Http::response([
                'iss' => 'https://accounts.google.com',
                'sub' => 'google-sub-unregistered-999',
                'email' => 'belum-terdaftar-'.uniqid().'@ven.test',
                'email_verified' => 'true',
                'name' => 'New Google User',
            ], 200),
        ]);

        $res = $this->postJson('/api/auth/google/masuk', [
            'id_token' => 'fake-google-id-token',
        ]);

        $res->assertStatus(404);
    }

    public function test_lupa_kata_sandi_menolak_email_tidak_terdaftar(): void
    {
        $res = $this->postJson('/api/auth/lupa-kata-sandi', [
            'email' => 'tidak-ada-'.uniqid().'@ven.test',
        ]);

        $res->assertStatus(422)
            ->assertJsonValidationErrors(['email']);

        Mail::assertNothingSent();
    }

    public function test_admin_dashboard_dan_api_menolak_suspen_ulang_pada_akun_sudah_disuspen(): void
    {
        $admin = Pengguna::factory()->create(['role' => 'admin', 'status' => 'aktif']);
        $target = Pengguna::factory()->create(['role' => 'pengguna', 'status' => 'aktif']);

        // Suspen pertama via Web Admin berhasil
        $this->actingAs($admin, 'web')
            ->post(route('admin.accounts.suspend', $target->id_pengguna), [
                'jenis_sanksi' => 'ditangguhkan',
                'alasan' => 'Pelanggaran pertama',
                'duration' => '7d',
            ])
            ->assertRedirect(route('admin.accounts'))
            ->assertSessionHas('success');

        $this->assertSame('ditangguhkan', $target->fresh()->status);
        $this->assertSame(1, SanksiAkun::where('id_pengguna', $target->id_pengguna)->count());

        // Suspen kedua via Web Admin ditolak dengan session('error')
        $this->actingAs($admin, 'web')
            ->post(route('admin.accounts.suspend', $target->id_pengguna), [
                'jenis_sanksi' => 'diblokir',
                'alasan' => 'Percobaan suspen ganda',
                'duration' => 'permanent',
            ])
            ->assertRedirect(route('admin.accounts'))
            ->assertSessionHas('error');

        $this->assertSame(1, SanksiAkun::where('id_pengguna', $target->id_pengguna)->count());

        // Suspen ulang via API Admin juga ditolak 409
        $this->withoutMiddleware(PilihKoneksi::class)
            ->actingAs($admin)
            ->postJson("/api/admin/pengguna/{$target->id_pengguna}/sanksi", [
                'jenis_sanksi' => 'ditangguhkan',
                'alasan' => 'Percobaan suspen ganda API',
                'permanen' => false,
                'berakhir' => now()->addDays(5)->toDateTimeString(),
            ])
            ->assertStatus(409);

        $this->assertSame(1, SanksiAkun::where('id_pengguna', $target->id_pengguna)->count());
    }
}
