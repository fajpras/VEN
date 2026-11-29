<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Symfony\Component\HttpFoundation\Response;

/**
 * Mengarahkan route TANPA sesi Sanctum (signed URL berkas karya & tombol email undangan)
 * ke akun database `ven_user`. Akun `ven` khusus login + pencatatan log saja.
 *
 * Nama koneksi dibaca dari config('database.koneksi_pengguna') agar suite PHPUnit
 * (yang berjalan di dalam satu transaksi) dapat menggantinya ke koneksi default.
 */
class GunakanKoneksiUser
{
    public function handle(Request $request, Closure $next): Response
    {
        DB::setDefaultConnection(config('database.koneksi_pengguna', 'mysql_user'));

        return $next($request);
    }

    public function terminate(Request $request, Response $response): void
    {
        DB::setDefaultConnection(config('database.default'));
    }
}
