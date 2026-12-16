<?php

namespace Tests\Feature;

use App\Services\MaintenanceMode;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

class MaintenanceModeTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        Storage::fake('local');
    }

    public function test_endpoint_app_status_tetap_bisa_diakses_saat_maintenance_aktif(): void
    {
        MaintenanceMode::set(true, 'Sedang update sistem <b>v2</b> <script>alert(1)</script>');

        $response = $this->getJson('/api/app-status');

        $response->assertOk()
            ->assertJson([
                'maintenance' => true,
                'message' => 'Sedang update sistem v2 alert(1)',
            ]);
    }

    public function test_login_dan_api_lain_ditolak_503_saat_maintenance_aktif(): void
    {
        MaintenanceMode::set(true, 'Maintenance berlangsung sampai pukul 15.00 WIB.');

        $loginRes = $this->postJson('/api/auth/masuk', [
            'email' => 'user@example.com',
            'kata_sandi' => 'Rahasia123!',
        ]);

        $loginRes->assertStatus(503)
            ->assertJson([
                'success' => false,
                'maintenance' => true,
                'code' => 'MAINTENANCE_MODE',
                'message' => 'Maintenance berlangsung sampai pukul 15.00 WIB.',
            ]);
    }

    public function test_saat_maintenance_nonaktif_api_tidak_diblokir_503(): void
    {
        MaintenanceMode::set(false, 'Maintenance selesai.');

        $statusRes = $this->getJson('/api/app-status');
        $statusRes->assertOk()->assertJson(['maintenance' => false]);

        $this->assertFalse(MaintenanceMode::isActive());
    }

    public function test_jadwal_mulai_dan_estimasi_selesai_maintenance_dikembalikan_di_status_dan_503(): void
    {
        MaintenanceMode::set(
            active: true,
            message: 'Upgrade database server.',
            startsAt: '2026-12-16T20:00',
            endsAt: '2026-12-16T22:00',
        );

        $statusRes = $this->getJson('/api/app-status');
        $statusRes->assertOk()
            ->assertJson([
                'maintenance' => true,
                'starts_at' => '2026-12-16T13:00:00+00:00',
                'ends_at' => '2026-12-16T15:00:00+00:00',
            ]);

        $loginRes = $this->postJson('/api/auth/masuk', [
            'email' => 'user@example.com',
            'kata_sandi' => 'Rahasia123!',
        ]);
        $loginRes->assertStatus(503)
            ->assertJson([
                'maintenance' => true,
                'starts_at' => '2026-12-16T13:00:00+00:00',
                'ends_at' => '2026-12-16T15:00:00+00:00',
            ]);
    }
}
