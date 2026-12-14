<?php

namespace App\Http\Middleware;

use App\Services\LogSistem;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class CatatKeamanan
{
    public function handle(Request $request, Closure $next): Response
    {
        return $next($request);
    }

    /**
     * Mencatat log audit keamanan setelah respons dikirim untuk status HTTP 401, 403, dan 429
     * pada endpoint non-`/auth`.
     */
    public function terminate(Request $request, Response $response): void
    {
        $status = $response->getStatusCode();

        if ($request->segment(2) === 'auth' || ! in_array($status, [401, 403, 429], true)) {
            return;
        }

        $event = match ($status) {
            401 => 'tidak_terautentikasi',
            403 => 'akses_ditolak',
            default => 'terlalu_banyak_permintaan',
        };

        $pesan = match ($status) {
            401 => 'Akses ke sumber daya terproteksi ditolak: token otentikasi tidak valid, hilang, atau kedaluwarsa.',
            403 => 'Pelanggaran otorisasi (RBAC / Least Privilege): aktor tidak memiliki izin ke endpoint ini.',
            default => 'Pembatasan laju (rate limit) diaktifkan untuk melindungi ketersediaan layanan dan basis data.',
        };

        LogSistem::keamanan($event, $pesan, $status);
    }
}
