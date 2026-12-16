<?php

namespace Tests\Feature;

use App\Services\AppVersionConfig;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

class AppVersionUpdateTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        Storage::fake('local');
    }

    public function test_app_status_mengembalikan_status_soft_update_untuk_versi_lama(): void
    {
        AppVersionConfig::set(
            latestVersionCode: 2,
            latestVersionName: '1.1',
            minVersionCode: 1,
            enforceLegacyClients: false,
            updateUrl: 'https://play.google.com/store/apps/details?id=com.ven.app',
            updateMessage: 'Update <b>v1.1</b> tersedia <script>alert(1)</script>',
        );

        $response = $this->withHeaders([
            'X-App-Version-Code' => '1',
        ])->getJson('/api/app-status');

        $response->assertOk()
            ->assertJson([
                'maintenance' => false,
                'app_version' => [
                    'latest_version_code' => 2,
                    'latest_version_name' => '1.1',
                    'min_version_code' => 1,
                    'update_available' => true,
                    'force_update' => false,
                    'update_url' => 'https://play.google.com/store/apps/details?id=com.ven.app',
                    'update_message' => 'Update v1.1 tersedia alert(1)',
                ],
            ]);
    }

    public function test_api_ditolak_426_saat_versi_di_bawah_minimum(): void
    {
        AppVersionConfig::set(
            latestVersionCode: 3,
            latestVersionName: '1.2',
            minVersionCode: 2,
            enforceLegacyClients: false,
            updateUrl: 'https://play.google.com/store/apps/details?id=com.ven.app',
            updateMessage: 'Versi lama tidak lagi didukung. Silakan perbarui ke v1.2.',
        );

        $res = $this->withHeaders([
            'X-App-Version-Code' => '1',
        ])->postJson('/api/auth/masuk', [
            'email' => 'user@example.com',
            'kata_sandi' => 'Rahasia123!',
        ]);

        $res->assertStatus(426)
            ->assertJson([
                'success' => false,
                'update_required' => true,
                'code' => 'UPDATE_REQUIRED',
                'latest_version_code' => 3,
                'latest_version_name' => '1.2',
                'min_version_code' => 2,
                'update_url' => 'https://play.google.com/store/apps/details?id=com.ven.app',
                'message' => 'Versi lama tidak lagi didukung. Silakan perbarui ke v1.2.',
            ]);

        // Endpoint /api/app-status tetap boleh diakses untuk membaca URL update.
        $statusRes = $this->withHeaders(['X-App-Version-Code' => '1'])->getJson('/api/app-status');
        $statusRes->assertOk()
            ->assertJsonPath('app_version.force_update', true)
            ->assertJsonPath('app_version.update_available', true);
    }

    public function test_apk_lawas_tanpa_header_versi_hanya_diblokir_jika_enforce_legacy_aktif(): void
    {
        AppVersionConfig::set(
            latestVersionCode: 2,
            latestVersionName: '1.1',
            minVersionCode: 2,
            enforceLegacyClients: false,
            updateUrl: 'https://play.google.com/store/apps/details?id=com.ven.app',
            updateMessage: 'Wajib update ke v1.1.',
        );

        $evalOff = AppVersionConfig::evaluate(null);
        $this->assertFalse($evalOff['force_update']);

        AppVersionConfig::set(
            latestVersionCode: 2,
            latestVersionName: '1.1',
            minVersionCode: 2,
            enforceLegacyClients: true,
            updateUrl: 'https://play.google.com/store/apps/details?id=com.ven.app',
            updateMessage: 'Wajib update ke v1.1.',
        );

        $blockedRes = $this->postJson('/api/auth/masuk', [
            'email' => 'user@example.com',
            'kata_sandi' => 'Rahasia123!',
        ]);

        $blockedRes->assertStatus(426)
            ->assertJson([
                'update_required' => true,
                'code' => 'UPDATE_REQUIRED',
            ]);
    }

    public function test_sanitasi_menolak_skema_url_berbahaya_dan_menjaga_min_tidak_melebihi_latest(): void
    {
        $saved = AppVersionConfig::set(
            latestVersionCode: 2,
            latestVersionName: '1.1 beta!@#',
            minVersionCode: 99,
            enforceLegacyClients: false,
            updateUrl: 'javascript:alert(1)',
            updateMessage: '',
        );

        $this->assertSame(2, $saved['latest_version_code']);
        $this->assertSame(2, $saved['min_version_code']);
        $this->assertSame('1.1beta', $saved['latest_version_name']);
        $this->assertSame('', $saved['update_url']);
        $this->assertNotSame('', $saved['update_message']);
    }
}
