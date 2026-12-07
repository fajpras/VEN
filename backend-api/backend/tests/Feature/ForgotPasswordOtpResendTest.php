<?php

namespace Tests\Feature;

use App\Contracts\PembuatKodeOtp;
use App\Enums\TujuanOtp;
use App\Mail\KodeOtpMail;
use App\Models\Pengguna;
use App\Models\ResetKataSandi;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\RateLimiter;
use Tests\TestCase;

class ForgotPasswordOtpResendTest extends TestCase
{
    private Pengguna $pengguna;

    private string $kodeBerikutnya = '111111';

    protected function setUp(): void
    {
        parent::setUp();

        $this->assertSame(
            'ven_testing',
            DB::connection('mysql')->getDatabaseName(),
            'Test harus memakai database ven_testing.'
        );

        Mail::fake();
        RateLimiter::clear('auth-forgot|127.0.0.1');

        $this->pengguna = Pengguna::factory()->create([
            'email' => 'uji-otp-'.uniqid().'@ven.test',
            'nama_panggilan' => 'uji_otp_'.uniqid(),
            'kata_sandi' => 'RahasiaLama1!',
            'status' => 'aktif',
        ]);

        $self = $this;
        $this->app->bind(PembuatKodeOtp::class, fn () => new class($self) implements PembuatKodeOtp
        {
            public function __construct(private readonly ForgotPasswordOtpResendTest $test) {}

            public function buat(int $panjang): string
            {
                return substr($this->test->getKodeBerikutnya(), 0, $panjang);
            }
        });
    }

    protected function tearDown(): void
    {
        $this->pengguna->tokens()->delete();
        DB::connection('mysql')->table('reset_kata_sandi')->where('email', $this->pengguna->email)->delete();
        DB::connection('mysql')->table('log_keamanan')->where('id_pengguna', $this->pengguna->id_pengguna)->delete();
        DB::connection('mysql')->table('log_aktivitas')->where('id_pengguna', $this->pengguna->id_pengguna)->delete();
        $this->pengguna->forceDelete();

        parent::tearDown();
    }

    public function getKodeBerikutnya(): string
    {
        return $this->kodeBerikutnya;
    }

    public function test_kirim_dan_kirim_ulang_otp_menghormati_jeda_cooldown(): void
    {
        $this->kodeBerikutnya = '123456';

        $kirim = $this->postJson('/api/auth/lupa-kata-sandi', [
            'email' => $this->pengguna->email,
        ]);

        $kirim->assertOk()
            ->assertJsonPath('data.cooldown_detik', 60)
            ->assertJsonPath('data.berlaku_menit', 10);

        Mail::assertSent(KodeOtpMail::class, 1);

        // Kirim ulang sebelum 60 detik harus ditolak 429 beserta sisa_detik
        $terlaluCepat = $this->postJson('/api/auth/lupa-kata-sandi/kirim-ulang', [
            'email' => $this->pengguna->email,
        ]);

        $terlaluCepat->assertStatus(429)
            ->assertJsonStructure(['data' => ['sisa_detik'], 'message']);
    }

    public function test_kirim_ulang_otp_ketika_otp_lama_kedaluwarsa_memperbarui_sesi_dan_berhasil_reset(): void
    {
        $this->kodeBerikutnya = '111111';

        $this->postJson('/api/auth/lupa-kata-sandi', [
            'email' => $this->pengguna->email,
        ])->assertOk();

        $otpLama = ResetKataSandi::query()
            ->untuk(TujuanOtp::ResetKataSandi, $this->pengguna->email)
            ->latest('id_reset')
            ->firstOrFail();

        // Simulasikan sesi OTP habis (> 10 menit berlalu & jeda kirim ulang 60 detik sudah lewat)
        $otpLama->forceFill([
            'created_at' => now()->subMinutes(12),
            'expired_at' => now()->subMinutes(2),
        ])->save();

        // Verifikasi dengan OTP kedaluwarsa harus ditolak 422
        $this->postJson('/api/auth/lupa-kata-sandi/verifikasi-otp', [
            'email' => $this->pengguna->email,
            'otp' => '111111',
        ])->assertStatus(422);

        // Kirim ulang OTP baru
        $this->kodeBerikutnya = '654321';
        $kirimUlang = $this->postJson('/api/auth/lupa-kata-sandi/kirim-ulang', [
            'email' => $this->pengguna->email,
        ]);

        $kirimUlang->assertOk()
            ->assertJsonPath('data.cooldown_detik', 60)
            ->assertJsonPath('data.berlaku_menit', 10);

        // OTP lama harus tetap tidak aktif dan OTP baru valid diverifikasi tanpa terpakai sebelum reset
        $this->assertNotNull($otpLama->fresh()->used_at);

        $this->postJson('/api/auth/lupa-kata-sandi/verifikasi-otp', [
            'email' => $this->pengguna->email,
            'otp' => '654321',
        ])->assertOk()
            ->assertJsonStructure(['data' => ['sisa_berlaku_detik'], 'message']);

        // OTP lama ditolak saat reset
        $this->postJson('/api/auth/reset-kata-sandi', [
            'email' => $this->pengguna->email,
            'otp' => '111111',
            'kata_sandi' => 'RahasiaBaru1!',
        ])->assertStatus(422);

        // OTP baru berhasil dipakai reset kata sandi
        $this->postJson('/api/auth/reset-kata-sandi', [
            'email' => $this->pengguna->email,
            'otp' => '654321',
            'kata_sandi' => 'RahasiaBaru1!',
        ])->assertOk();

        $this->assertTrue(Hash::check('RahasiaBaru1!', $this->pengguna->fresh()->kata_sandi));
    }

    public function test_kirim_ulang_otp_untuk_email_tidak_terdaftar_tetap_respons_generik(): void
    {
        $response = $this->postJson('/api/auth/lupa-kata-sandi/kirim-ulang', [
            'email' => 'tidak-terdaftar-'.uniqid().'@ven.test',
        ]);

        $response->assertOk()
            ->assertJsonPath('data.cooldown_detik', 60)
            ->assertJsonPath('data.berlaku_menit', 10);

        Mail::assertNothingSent();
    }
}
