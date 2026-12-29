<?php

namespace Tests\Unit;

use App\Services\AppVersionConfig;
use Illuminate\Support\Facades\Storage;
use Tests\TestCase;

class AppVersionConfigUnitTest extends TestCase
{
    public function test_parse_version_code_valid_dan_tidak_valid(): void
    {
        $this->assertEquals(12, AppVersionConfig::parseVersionCode('12'));
        $this->assertEquals(0, AppVersionConfig::parseVersionCode(0));
        $this->assertNull(AppVersionConfig::parseVersionCode('abc'));
        $this->assertNull(AppVersionConfig::parseVersionCode('-5'));
        $this->assertNull(AppVersionConfig::parseVersionCode(null));
    }

    public function test_sanitize_url_dan_version_name(): void
    {
        $this->assertEquals('2.1.0-beta', AppVersionConfig::sanitizeVersionName('  2.1.0-beta!@#  '));
        $this->assertEquals('1.0', AppVersionConfig::sanitizeVersionName('   '));
        $this->assertEquals('https://ven.test/app.apk', AppVersionConfig::sanitizeUrl('https://ven.test/app.apk'));
        $this->assertEquals('', AppVersionConfig::sanitizeUrl('javascript:alert(1)'));
    }

    public function test_evaluate_soft_update_dan_force_update(): void
    {
        Storage::fake('local');

        $saved = AppVersionConfig::set(
            latestVersionCode: 10,
            latestVersionName: '2.0.0',
            minVersionCode: 5,
            enforceLegacyClients: true,
            updateUrl: 'https://ven.test/download',
            updateMessage: 'Silakan perbarui aplikasi.',
        );

        $this->assertNotNull($saved['updated_at']);

        // Versi di bawah minimum -> wajib force update
        $belowMin = AppVersionConfig::evaluate(3);
        $this->assertTrue($belowMin['force_update']);
        $this->assertTrue($belowMin['update_available']);

        // Versi di antara min dan latest -> soft update saja
        $between = AppVersionConfig::evaluate(7);
        $this->assertFalse($between['force_update']);
        $this->assertTrue($between['update_available']);

        // Versi terbaru -> tidak perlu update
        $upToDate = AppVersionConfig::evaluate(10);
        $this->assertFalse($upToDate['force_update']);
        $this->assertFalse($upToDate['update_available']);
    }
}
