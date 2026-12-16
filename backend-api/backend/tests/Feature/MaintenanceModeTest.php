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
}
