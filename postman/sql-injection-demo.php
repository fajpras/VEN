<?php

/**
 * Demo pembanding query rentan vs parameterized query (read-only, tidak mengubah data).
 *
 * Jalankan dari root repo VEN:
 *   php postman/sql-injection-demo.php
 *
 * Alur bukti: Vulnerable -> Test -> Parameterized Query -> Same Retest -> Secure.
 * Payload yang sama ("' OR '1'='1' -- ") dikirim ke dua bentuk query pada tabel pameran.
 * Query rentan memakai interpolasi string (payload dieksekusi sebagai SQL), sedangkan
 * query parameterized memakai binding PDO (?) sehingga payload dicari sebagai teks biasa.
 */

require __DIR__.'/../backend-api/backend/vendor/autoload.php';

$app = require __DIR__.'/../backend-api/backend/bootstrap/app.php';
$app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();

/** @var \Illuminate\Database\Connection $db */
$db = Illuminate\Support\Facades\DB::connection('mysql_user');

$payload = "' OR '1'='1' -- ";

echo "=== UJI INJEKSI SQL: VULNERABLE vs PARAMETERIZED ===\n";
echo "Payload uji : {$payload}\n\n";

// 1) VULNERABLE: input pengguna disambung langsung ke string SQL.
$sqlRentan = "SELECT id_pameran, judul FROM pameran WHERE judul LIKE '%{$payload}%' LIMIT 5";
echo "[1. VULNERABLE] SQL:\n   {$sqlRentan}\n";
try {
    $rowsRentan = $db->select($sqlRentan);
    echo '   -> '.count($rowsRentan)." baris dikembalikan (payload menembus filter & LIMIT 5 ikut ter-comment)\n";
    foreach ($rowsRentan as $row) {
        echo "      - {$row->judul}\n";
    }
} catch (Throwable $e) {
    echo '   -> error: '.$e->getMessage()."\n";
}

// 2) PARAMETERIZED: query memakai placeholder (?) + binding nilai.
$sqlAman = 'SELECT id_pameran, judul FROM pameran WHERE judul LIKE ? LIMIT 5';
echo "\n[2. PARAMETERIZED] SQL:\n   {$sqlAman}\n   binding: ['%{$payload}%']\n";
$rowsAman = $db->select($sqlAman, ['%'.$payload.'%']);
echo '   -> '.count($rowsAman)." baris dikembalikan (payload diperlakukan sebagai teks biasa)\n";

// 3) RETEST: endpoint/query yang sama dengan kata kunci normal harus tetap berfungsi.
$rowsNormal = $db->select($sqlAman, ['%Pameran%']);
echo "\n[3. RETEST] keyword normal 'Pameran' -> ".count($rowsNormal)." baris\n";
foreach ($rowsNormal as $row) {
    echo "      - {$row->judul}\n";
}

echo "\nKesimpulan: query rentan membocorkan seluruh baris; versi parameterized mengembalikan 0 baris untuk payload yang sama,\ndan tetap menemukan data saat diberi kata kunci valid (retest).\n";
