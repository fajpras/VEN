<?php

namespace App\Console\Commands;

use Illuminate\Console\Command;
use RecursiveDirectoryIterator;
use RecursiveIteratorIterator;
use ZipArchive;

class BackupDatabase extends Command
{
    protected $signature = 'ven:backup-db
        {--path= : Directory to store the backup file}
        {--with-media : Also archive storage/app/public and storage/app/private alongside the SQL dump}';

    protected $description = 'Backup MySQL database using mysqldump with SHA-256 checksums (and optional media archive).';

    /**
     * Menjalankan `mysqldump` dengan berkas kredensial sementara dan `--single-transaction`,
     * menulis checksum SHA-256, serta mengarsipkan media publik/privat bila `--with-media` aktif.
     */
    public function handle(): int
    {
        $host = env('DB_HOST', '127.0.0.1');
        $port = env('DB_PORT', '3306');
        $db = env('DB_DATABASE');
        $user = env('DB_DBA_USERNAME', 'dba');

        if (! $db) {
            $this->error('Variabel DB_DATABASE tidak di-set di .env');
            return self::FAILURE;
        }

        $dir = $this->option('path') ?: config('backup.path') ?: storage_path('app/backups');
        $dir = rtrim((string) $dir, '/\\');

        if ($dir === '') {
            $this->error('Path backup tidak valid. Periksa BACKUP_PATH di .env.');
            return self::FAILURE;
        }

        if (! is_dir($dir) && ! mkdir($dir, 0755, true) && ! is_dir($dir)) {
            $this->error("Tidak dapat membuat direktori backup: {$dir}");
            return self::FAILURE;
        }

        $timestamp = now()->format('Ymd_His');
        $runDir = rtrim($dir, DIRECTORY_SEPARATOR).DIRECTORY_SEPARATOR.$db.'_'.$timestamp;

        if (! is_dir($runDir) && ! mkdir($runDir, 0755, true) && ! is_dir($runDir)) {
            $this->error("Tidak dapat membuat subfolder backup: {$runDir}");
            return self::FAILURE;
        }

        $file = $runDir.DIRECTORY_SEPARATOR.'backup_'.$db.'_'.$timestamp.'.sql';

        $binary = env('MYSQL_DUMP_PATH') ?: $this->cariBinerMysql('mysqldump');
        $kredensial = $this->berkasKredensial($user, (string) env('DB_DBA_PASSWORD', ''));

        // --single-transaction + --skip-lock-tables: dump konsisten tanpa
        // LOCK TABLES, sehingga backup tidak saling memblokir dengan transaksi
        // lain (termasuk transaksi PHPUnit saat seluruh suite berjalan).
        $command = escapeshellarg($binary)
            .' --defaults-extra-file='.escapeshellarg($kredensial)
            .' --single-transaction --skip-lock-tables --no-tablespaces'
            .' -h '.escapeshellarg((string) $host)
            .' -P '.escapeshellarg((string) $port)
            .' '.escapeshellarg((string) $db)
            .' > '.escapeshellarg($file);

        $this->info('Menjalankan backup...');
        exec($command, $output, $returnVar);
        @unlink($kredensial);

        if ($returnVar !== 0) {
            @unlink($file);
            $this->error('Backup gagal. Periksa apakah mysqldump terinstal dan kredensial benar.');
            return self::FAILURE;
        }

        $sqlHash = $this->tulisChecksum($file);
        if ($sqlHash === null) {
            $this->error('Gagal membuat checksum SHA-256 untuk file backup database.');
            return self::FAILURE;
        }

        $this->info("Backup berhasil: {$file} (SHA-256: {$sqlHash})");

        if ($this->option('with-media')) {
            $mediaZip = $runDir.DIRECTORY_SEPARATOR.'media_'.$db.'_'.$timestamp.'.zip';
            if (! $this->arsipkanMedia($mediaZip)) {
                return self::FAILURE;
            }
            $mediaHash = $this->tulisChecksum($mediaZip);
            if ($mediaHash === null) {
                $this->error('Gagal membuat checksum SHA-256 untuk arsip media.');
                return self::FAILURE;
            }
            $this->info("Backup media berhasil: {$mediaZip} (SHA-256: {$mediaHash})");
        }

        return self::SUCCESS;
    }

    /**
     * Menghitung SHA-256 dan menulis berkas sidecar `.sha256` dalam format standar `sha256sum`.
     */
    private function tulisChecksum(string $filePath): ?string
    {
        $hash = @hash_file('sha256', $filePath);
        if (! is_string($hash) || $hash === '') {
            return null;
        }

        $checksumPath = $filePath.'.sha256';
        $written = @file_put_contents($checksumPath, $hash.'  '.basename($filePath).PHP_EOL);

        return $written !== false ? $hash : null;
    }

    /**
     * Mengarsipkan folder media publik & privat ke `.zip` dengan stempel waktu yang sama.
     */
    private function arsipkanMedia(string $zipPath): bool
    {
        if (! class_exists(ZipArchive::class)) {
            $this->error('Ekstensi PHP zip tidak tersedia untuk membuat arsip media.');
            return false;
        }

        $zip = new ZipArchive;
        if ($zip->open($zipPath, ZipArchive::CREATE | ZipArchive::OVERWRITE) !== true) {
            $this->error("Tidak dapat membuat arsip media: {$zipPath}");
            return false;
        }

        $targets = [
            'public' => storage_path('app/public'),
            'private' => storage_path('app/private'),
        ];

        $fileCount = 0;
        foreach ($targets as $prefix => $folder) {
            if (! is_dir($folder)) {
                continue;
            }
            $iterator = new RecursiveIteratorIterator(
                new RecursiveDirectoryIterator($folder, RecursiveDirectoryIterator::SKIP_DOTS),
                RecursiveIteratorIterator::LEAVES_ONLY
            );
            $baseLen = strlen(rtrim($folder, '/\\')) + 1;
            foreach ($iterator as $item) {
                if (! $item->isFile()) {
                    continue;
                }
                $relPath = str_replace('\\', '/', substr($item->getPathname(), $baseLen));
                $zip->addFile($item->getPathname(), $prefix.'/'.$relPath);
                $fileCount++;
            }
        }

        if ($fileCount === 0) {
            $zip->addFromString('.ven-empty-media', '');
        }

        $zip->close();
        return file_exists($zipPath);
    }

    /**
     * Mencari biner MySQL bawaan Laragon, lalu fallback ke nama biner di PATH.
     */
    private function cariBinerMysql(string $nama): string
    {
        $kandidat = glob('C:/laragon/bin/mysql/*/bin/'.$nama.'.exe');

        return ! empty($kandidat) ? (string) end($kandidat) : $nama;
    }

    /**
     * Berkas opsi sementara agar kata sandi tidak muncul pada argumen proses
     * (argumen `-pSANDI` terlihat oleh pengguna lain lewat daftar proses).
     */
    private function berkasKredensial(string $user, string $password): string
    {
        $path = tempnam(sys_get_temp_dir(), 'ven-dump-');

        if ($path === false) {
            throw new \RuntimeException('Tidak dapat membuat berkas kredensial untuk mysqldump.');
        }

        $isi = "[client]\nuser={$user}\n";
        if ($password !== '') {
            $isi .= 'password="'.str_replace('"', '\\"', $password)."\"\n";
        }
        // MariaDB client 11+ (Alpine) mewajibkan verifikasi CA TLS secara default,
        // sedangkan MySQL 8.0 Docker memakai sertifikat self-signed di jaringan internal.
        // Grup [client-mariadb] hanya dibaca klien MariaDB dan diabaikan oleh klien Oracle MySQL.
        $isi .= "\n[client-mariadb]\nssl-verify-server-cert=0\n";

        file_put_contents($path, $isi);
        @chmod($path, 0600);

        return $path;
    }
}
