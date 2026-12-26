<?php

namespace Tests\Feature;

use App\Models\LogAktivitas;
use App\Models\LogKeamanan;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Services\LogSistem;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Tests\TestCase;

class LogSistemTest extends TestCase
{
    use DatabaseTransactions;

    public function test_mencatat_log_aktivitas_secara_lengkap(): void
    {
        $pengguna = Pengguna::factory()->create(['nama' => 'Tester VEN']);

        LogSistem::aktivitas(
            entitas: $pengguna->nama,
            jenis: 'karya',
            pesan: 'Menambah karya "Lukisan Alam"',
            status: 'berhasil',
            idPengguna: $pengguna->id_pengguna,
            aksi: 'tambah',
        );

        $log = LogAktivitas::where('id_pengguna', $pengguna->id_pengguna)->latest('id_log')->first();

        $this->assertNotNull($log);
        $this->assertSame('Tester VEN', $log->entitas);
        $this->assertSame('karya', $log->jenis);
        $this->assertSame('tambah', $log->aksi);
        $this->assertStringContainsString('Menambah karya "Lukisan Alam"', $log->pesan);
        $this->assertSame('berhasil', $log->status);
    }

    public function test_mencatat_log_keamanan_secara_lengkap(): void
    {
        $pengguna = Pengguna::factory()->create();

        LogSistem::keamanan(
            event: 'login_berhasil',
            pesan: 'Pengguna berhasil login',
            statusKode: 200,
            idPengguna: $pengguna->id_pengguna,
        );

        $log = LogKeamanan::where('id_pengguna', $pengguna->id_pengguna)->latest('id_log')->first();

        $this->assertNotNull($log);
        $this->assertSame('login_berhasil', $log->event);
        $this->assertSame(200, $log->status_kode);
        $this->assertSame(200, $log->status);
        $this->assertStringContainsString('Pengguna berhasil login', $log->pesan);
    }

    public function test_observer_mencatat_aktivitas_otomatis(): void
    {
        $pengguna = Pengguna::factory()->create(['nama' => 'User Baru']);

        $log = LogAktivitas::where('id_pengguna', $pengguna->id_pengguna)
            ->where('aksi', 'tambah')
            ->first();

        $this->assertNotNull($log);
        $this->assertSame('User Baru', $log->entitas);
        $this->assertSame('pengguna', $log->jenis);
        $this->assertSame('tambah', $log->aksi);
        $this->assertStringContainsString('Menambah pengguna', $log->pesan);
    }

    public function test_observer_mencatat_aktivitas_registrasi(): void
    {
        // Simulasi request pendaftaran akun
        $this->app->instance('request', \Illuminate\Http\Request::create('/api/auth/register', 'POST'));

        $pengguna = Pengguna::factory()->create(['nama' => 'User Registrasi']);

        $log = LogAktivitas::where('id_pengguna', $pengguna->id_pengguna)
            ->where('aksi', 'registrasi')
            ->first();

        $this->assertNotNull($log);
        $this->assertSame('User Registrasi', $log->entitas);
        $this->assertSame('pengguna', $log->jenis);
        $this->assertSame('registrasi', $log->aksi);
        $this->assertStringContainsString('Registrasi akun pengguna', $log->pesan);
    }

    public function test_observer_mencatat_aktivitas_kategori(): void
    {
        $kategori = \App\Models\Kategori::create(['kategori' => 'Kategori Baru']);

        $logTambah = LogAktivitas::where('jenis', 'kategori')
            ->where('aksi', 'tambah')
            ->latest('id_log')
            ->first();

        $this->assertNotNull($logTambah);
        $this->assertSame('kategori', $logTambah->jenis);
        $this->assertSame('tambah', $logTambah->aksi);
        $this->assertStringContainsString('Menambah kategori', $logTambah->pesan);
        $this->assertStringContainsString('Kategori Baru', $logTambah->pesan);

        $kategori->update(['kategori' => 'Kategori Baru Diubah']);

        $logUbah = LogAktivitas::where('jenis', 'kategori')
            ->where('aksi', 'ubah')
            ->latest('id_log')
            ->first();

        $this->assertNotNull($logUbah);
        $this->assertSame('kategori', $logUbah->jenis);
        $this->assertSame('ubah', $logUbah->aksi);
        $this->assertStringContainsString('Mengubah kategori', $logUbah->pesan);
        $this->assertStringContainsString('kategori', $logUbah->pesan);
    }

    public function test_log_aktivitas_dan_keamanan_mencatat_id_request_dan_endpoint_yang_sama(): void
    {
        $request = \Illuminate\Http\Request::create('/api/karya', 'POST');
        $request->headers->set('X-Request-ID', 'req-audit-correlation-001');
        $this->app->instance('request', $request);

        $pengguna = Pengguna::factory()->create(['nama' => 'Auditor Korelasi']);

        LogSistem::aktivitas(
            entitas: $pengguna->nama,
            jenis: 'karya',
            pesan: 'Mengunggah karya baru',
            status: 'berhasil',
            idPengguna: $pengguna->id_pengguna,
            aksi: 'tambah',
        );

        LogSistem::keamanan(
            event: 'login_berhasil',
            pesan: 'Verifikasi sesi korelasi',
            statusKode: 200,
            idPengguna: $pengguna->id_pengguna,
        );

        $logAktivitas = LogAktivitas::where('id_pengguna', $pengguna->id_pengguna)
            ->where('jenis', 'karya')
            ->latest('id_log')
            ->first();
        $logKeamanan = LogKeamanan::where('id_pengguna', $pengguna->id_pengguna)
            ->latest('id_log')
            ->first();

        $this->assertNotNull($logAktivitas);
        $this->assertNotNull($logKeamanan);
        $this->assertSame('req-audit-correlation-001', $logAktivitas->id_request);
        $this->assertSame('req-audit-correlation-001', $logKeamanan->id_request);
        $this->assertSame('/api/karya', $logAktivitas->endpoint);
        $this->assertSame('/api/karya', $logKeamanan->endpoint);
    }

    public function test_config_app_memiliki_debug_blacklist_untuk_variabel_sensitif(): void
    {
        $blacklist = config('app.debug_blacklist');

        $this->assertIsArray($blacklist);
        $this->assertContains('APP_KEY', $blacklist['_ENV'] ?? []);
        $this->assertContains('DB_PASSWORD', $blacklist['_ENV'] ?? []);
        $this->assertContains('VEN_ENCRYPTION_KEY', $blacklist['_ENV'] ?? []);
        $this->assertContains('HTTP_AUTHORIZATION', $blacklist['_SERVER'] ?? []);
        $this->assertContains('kata_sandi', $blacklist['_POST'] ?? []);
        $this->assertContains('otp', $blacklist['_POST'] ?? []);
    }

    public function test_akses_berhasil_endpoint_profil_tercatat_di_log_aktivitas(): void
    {
        $pengguna = Pengguna::factory()->create(['nama' => 'Tester Profil', 'status' => 'aktif']);
        $token = $pengguna->createToken('test-profil')->plainTextToken;

        $this->withToken($token)
            ->getJson('/api/profil')
            ->assertOk();

        $log = LogAktivitas::where('id_pengguna', $pengguna->id_pengguna)
            ->where('jenis', 'profil')
            ->where('aksi', 'lihat')
            ->where('endpoint', '/api/profil')
            ->latest('id_log')
            ->first();

        $this->assertNotNull($log);
        $this->assertSame('berhasil', $log->status);
        $this->assertSame(200, $log->status_kode);
        $this->assertStringContainsString('READ_AUDIT', (string) $log->pesan);
    }

    public function test_pemisahan_jelas_log_aktivitas_dan_log_keamanan_di_semua_endpoint(): void
    {
        $pengguna = Pengguna::factory()->create(['nama' => 'Tester Audit Pemisahan', 'status' => 'aktif']);
        $token = $pengguna->createToken('test-audit')->plainTextToken;

        // 1. Akses endpoint bisnis yang berhasil (GET /api/pencarian) -> tercatat di log_aktivitas, bukan log_keamanan
        $this->withToken($token)
            ->getJson('/api/pencarian?q=seni')
            ->assertOk();

        $this->assertDatabaseHas('log_aktivitas', [
            'id_pengguna' => $pengguna->id_pengguna,
            'jenis' => 'pencarian',
            'aksi' => 'lihat',
            'endpoint' => '/api/pencarian',
            'status' => 'berhasil',
        ]);
        $this->assertDatabaseMissing('log_keamanan', [
            'id_pengguna' => $pengguna->id_pengguna,
            'endpoint' => '/api/pencarian',
        ]);

        // 2. Akses endpoint tanpa otentikasi (401) -> tercatat di log_keamanan, bukan log_aktivitas
        $this->app['auth']->forgetGuards();
        $this->withoutHeader('Authorization')->getJson('/api/pameran')->assertUnauthorized();

        $this->assertDatabaseHas('log_keamanan', [
            'event' => 'tidak_terautentikasi',
            'endpoint' => '/api/pameran',
            'status_kode' => 401,
        ]);
        $this->assertDatabaseMissing('log_aktivitas', [
            'endpoint' => '/api/pameran',
            'status' => 'gagal',
        ]);
    }
}
