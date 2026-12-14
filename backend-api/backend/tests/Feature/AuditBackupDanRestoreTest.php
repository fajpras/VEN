<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Artisan;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

/**
 * Audit & Test Kepatuhan:
 * 1. Backup Database (Manual & Otomatis)
 * 2. Restore Database Verification
 *
 * Catatan isolasi: restore diverifikasi ke database sandbox
 * (`ven_testing_restore_sandbox`) yang dibuat ulang dengan `--fresh`, bukan
 * ke `ven_testing`. Memulihkan ke database yang sama saat suite berjalan akan
 * menimpa skema di tengah transaksi test lain dan memicu metadata lock
 * (`DROP TABLE` menunggu transaksi aktif) sehingga suite menggantung.
 */
class AuditBackupDanRestoreTest extends TestCase
{
    private const DIREKTORI_BACKUP = 'framework/testing/audit_backups';

    private const DATABASE_SANDBOX = 'ven_testing_restore_sandbox';

    /**
     * Test alur backup database menggunakan Artisan command ven:backup-db.
     */
    public function test_artisan_backup_database_berhasil(): void
    {
        $direktori = storage_path(self::DIREKTORI_BACKUP);
        if (! is_dir($direktori)) {
            mkdir($direktori, 0755, true);
        }

        $exitCode = Artisan::call('ven:backup-db', [
            '--path' => $direktori,
        ]);

        $this->assertSame(0, $exitCode, 'Command ven:backup-db harus mengembalikan exit code 0.');

        $files = glob($direktori.'/*/backup_*.sql');
        $this->assertNotEmpty($files, 'File backup SQL harus terbentuk di subfolder target.');

        $latestBackup = end($files);
        $content = (string) file_get_contents($latestBackup);
        $this->assertStringContainsString('MySQL dump', $content, 'File harus berisi header MySQL dump yang valid.');
        $this->assertStringContainsString('CREATE TABLE', $content, 'File dump harus memuat struktur tabel.');

        $checksumFile = $latestBackup.'.sha256';
        $this->assertFileExists($checksumFile, 'Setiap file backup wajib memiliki sidecar checksum .sha256.');
        $expectedHash = hash_file('sha256', $latestBackup);
        $this->assertStringStartsWith($expectedHash, trim((string) file_get_contents($checksumFile)));

        @unlink($checksumFile);
        @unlink($latestBackup);
    }

    /**
     * Test backup terpadu DB + media publik/privat dengan checksum SHA-256 untuk masing-masing berkas.
     */
    public function test_artisan_backup_dengan_media_menghasilkan_zip_dan_checksum(): void
    {
        if (! class_exists(\ZipArchive::class)) {
            $this->markTestSkipped('Ekstensi zip tidak aktif di environment PHP ini.');
        }

        $direktori = storage_path(self::DIREKTORI_BACKUP);
        if (! is_dir($direktori)) {
            mkdir($direktori, 0755, true);
        }

        $exitCode = Artisan::call('ven:backup-db', [
            '--path' => $direktori,
            '--with-media' => true,
        ]);

        $this->assertSame(0, $exitCode);

        $sqlFiles = glob($direktori.'/*/backup_*.sql');
        $zipFiles = glob($direktori.'/*/media_*.zip');
        $this->assertNotEmpty($sqlFiles);
        $this->assertNotEmpty($zipFiles);

        $latestSql = end($sqlFiles);
        $latestZip = end($zipFiles);
        $this->assertFileExists($latestSql.'.sha256');
        $this->assertFileExists($latestZip.'.sha256');
        $this->assertStringStartsWith(hash_file('sha256', $latestZip), trim((string) file_get_contents($latestZip.'.sha256')));
    }

    /**
     * Test restore menolak file backup yang checksum SHA-256-nya tidak cocok (rusak/dimodifikasi).
     */
    public function test_artisan_restore_menolak_checksum_tidak_cocok(): void
    {
        $direktori = storage_path(self::DIREKTORI_BACKUP);
        if (! is_dir($direktori)) {
            mkdir($direktori, 0755, true);
        }

        Artisan::call('ven:backup-db', ['--path' => $direktori]);
        $files = glob($direktori.'/*/backup_*.sql');
        $this->assertNotEmpty($files);
        $backupFile = end($files);

        file_put_contents($backupFile, "\n-- tampered\n", FILE_APPEND);

        $exitCode = Artisan::call('ven:restore-db', [
            '--path' => $backupFile,
            '--db' => self::DATABASE_SANDBOX,
            '--fresh' => true,
        ]);

        $this->assertSame(1, $exitCode, 'Restore harus gagal bila checksum SHA-256 tidak cocok.');
    }

    /**
     * Test alur verifikasi restore database ke sandbox terisolasi.
     */
    public function test_artisan_restore_database_berhasil(): void
    {
        $direktori = storage_path(self::DIREKTORI_BACKUP);
        if (! is_dir($direktori)) {
            mkdir($direktori, 0755, true);
        }

        Artisan::call('ven:backup-db', ['--path' => $direktori]);
        $files = glob($direktori.'/*/backup_*.sql');
        $this->assertNotEmpty($files);
        $backupFile = end($files);

        $exitCode = Artisan::call('ven:restore-db', [
            '--path' => $backupFile,
            '--db' => self::DATABASE_SANDBOX,
            '--fresh' => true,
        ]);

        $this->assertSame(0, $exitCode, 'Command ven:restore-db harus selesai dengan sukses (exit code 0).');

        @unlink($backupFile);
    }

    protected function tearDown(): void
    {
        $direktori = storage_path(self::DIREKTORI_BACKUP);
        if (is_dir($direktori)) {
            foreach (glob($direktori.'/*', GLOB_ONLYDIR) ?: [] as $subDir) {
                foreach (glob($subDir.'/*') ?: [] as $file) {
                    @unlink($file);
                }
                @rmdir($subDir);
            }
            foreach (['/backup_*.sql', '/media_*.zip', '/*.sha256'] as $pattern) {
                foreach (glob($direktori.$pattern) ?: [] as $file) {
                    @unlink($file);
                }
            }
        }

        $this->hapusDatabaseSandbox();

        parent::tearDown();
    }

    private function hapusDatabaseSandbox(): void
    {
        try {
            $pdo = new \PDO(
                'mysql:host='.env('DB_HOST', '127.0.0.1').';port='.env('DB_PORT', '3306').';charset=utf8mb4',
                (string) env('DB_DBA_USERNAME', 'root'),
                (string) env('DB_DBA_PASSWORD', ''),
                [\PDO::ATTR_ERRMODE => \PDO::ERRMODE_EXCEPTION],
            );
            $pdo->exec('DROP DATABASE IF EXISTS `'.self::DATABASE_SANDBOX.'`');
        } catch (\Throwable) {
            // Sandbox opsional; kegagalan membersihkan tidak boleh menggagalkan test.
        }
    }
}
