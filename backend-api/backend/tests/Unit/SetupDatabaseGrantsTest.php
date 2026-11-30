<?php

namespace Tests\Unit;

use App\Console\Commands\SetupDatabase;
use PHPUnit\Framework\TestCase;

/**
 * Audit matriks hak akses MySQL (least-privilege):
 * - Akun `ven` (APP) HANYA boleh mengakses tabel autentikasi & pencatatan log (append-only).
 * - Akun `ven_user` (USER) menangani seluruh operasi bisnis user tanpa akses tulis log/sanksi atau DELETE permanen karya/pameran.
 * - Akun `ven_admin` (ADMIN) menangani moderasi, sanksi, update akun admin, dan baca log (read-only).
 */
class SetupDatabaseGrantsTest extends TestCase
{
    public function test_akun_ven_hanya_memiliki_akses_login_dan_log(): void
    {
        $grants = SetupDatabase::grantApp();

        $allowedTables = [
            'pengguna',
            'reset_kata_sandi',
            'personal_access_tokens',
            'sanksi_akun',
            'log_aktivitas',
            'log_keamanan',
        ];

        $this->assertEqualsCanonicalizing(
            $allowedTables,
            array_keys($grants),
            'Akun ven tidak boleh memiliki GRANT pada tabel bisnis (karya, pameran, undangan, dll).'
        );

        foreach ([
            'karya',
            'pameran',
            'ruangan',
            'objek',
            'posisi_objek',
            'model',
            'undangan',
            'permintaan_gabung_ruangan',
            'kategori',
            'pengguna_kategori',
        ] as $businessTable) {
            $this->assertArrayNotHasKey($businessTable, $grants);
        }

        $this->assertSame(['INSERT'], $grants['log_aktivitas']);
        $this->assertSame(['INSERT'], $grants['log_keamanan']);
    }

    public function test_akun_ven_user_memiliki_hak_lengkap_fitur_bisnis_dan_terisolasi_dari_log(): void
    {
        $grants = SetupDatabase::grantUser();

        $this->assertArrayNotHasKey('permintaan_gabung_ruangan', $grants);
        $this->assertArrayHasKey('sesi_ruangan_tokens', $grants);
        $this->assertContains('SELECT', $grants['sesi_ruangan_tokens']);
        $this->assertContains('INSERT', $grants['sesi_ruangan_tokens']);

        $undanganUpdate = implode(' ', $grants['undangan']);
        foreach (['status', 'catatan', 'alasan', 'dibatalkan_pada', 'dibatalkan_oleh', 'tautan', 'durasi_menit', 'kadaluarsa_pada', 'pengingat_dikirim_pada'] as $col) {
            $this->assertStringContainsString($col, $undanganUpdate, "Kolom undangan.{$col} wajib ada di GRANT ven_user.");
        }

        $this->assertContains('DELETE', $grants['objek']);
        $this->assertStringContainsString('id_pameran', implode(' ', $grants['objek']));
        $this->assertContains('INSERT', $grants['model']);

        // ven_user tidak boleh menghapus permanen karya/pameran (wajib soft delete)
        $this->assertNotContains('DELETE', $grants['karya']);
        $this->assertNotContains('DELETE', $grants['pameran']);

        // ven_user tidak boleh menyentuh log_aktivitas / log_keamanan
        $this->assertArrayNotHasKey('log_aktivitas', $grants);
        $this->assertArrayNotHasKey('log_keamanan', $grants);
    }

    public function test_akun_ven_admin_dapat_kelola_pengaturan_dan_log_readonly(): void
    {
        $grants = SetupDatabase::grantAdmin();

        $penggunaUpdate = implode(' ', $grants['pengguna']);
        foreach (['status', 'email', 'kata_sandi', 'updated_at', 'deleted_at'] as $col) {
            $this->assertStringContainsString($col, $penggunaUpdate);
        }

        $this->assertSame(['SELECT', 'DELETE'], $grants['personal_access_tokens']);
        $this->assertSame(['SELECT'], $grants['log_aktivitas']);
        $this->assertSame(['SELECT'], $grants['log_keamanan']);
    }
}
