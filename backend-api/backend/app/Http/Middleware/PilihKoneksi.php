<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Symfony\Component\HttpFoundation\Response;

class PilihKoneksi
{
    /**
     * Memilih koneksi database berdasarkan peran pengguna (`mysql_admin` untuk admin di segmen `/admin`,
     * selainnya `mysql_user`) dan menyelaraskan koneksi model pengguna aktif.
     */
    public function handle(Request $request, Closure $next): Response
    {
        $user = $request->user();

        if ($user) {
            $koneksi = match (true) {
                $user->isAdmin() && $request->segment(2) === 'admin' => config('database.koneksi_admin', 'mysql_admin'),
                default => config('database.koneksi_pengguna', 'mysql_user'),
            };

            DB::setDefaultConnection($koneksi);
            $user->setConnection($koneksi);
        }

        return $next($request);
    }

    public function terminate(Request $request, Response $response): void
    {
        DB::setDefaultConnection(config('database.default'));
    }
}