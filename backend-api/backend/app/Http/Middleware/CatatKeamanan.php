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
     * Mencatat log audit keamanan setelah respons dikirim untuk status HTTP keamanan
     * (401, 403, 426, 429, 503) apabila belum dicatat oleh event/controller auth.
     */
    public function terminate(Request $request, Response $response): void
    {
        if (! $request->is('api', 'api/*', 'admin', 'admin/*')) {
            return;
        }

        if ($request->attributes->get('sudah_catat_keamanan', false)) {
            return;
        }

        $status = $response->getStatusCode();
        if (! in_array($status, [401, 403, 426, 429, 503], true)) {
            return;
        }

        // Endpoint autentikasi sudah mencatat detailnya masing-masing untuk 401/403 (login_gagal/login_ditolak).
        if (($request->is('api/auth/*') || $request->is('admin/login')) && in_array($status, [401, 403], true)) {
            return;
        }

        $event = match ($status) {
            401 => 'tidak_terautentikasi',
            403 => 'akses_ditolak',
            426 => 'versi_usang_diblokir',
            429 => 'terlalu_banyak_permintaan',
            default => 'maintenance_aktif',
        };

        $pesan = match ($status) {
            401 => 'Akses ke sumber daya terproteksi ditolak: token otentikasi tidak valid, hilang, atau kedaluwarsa.',
            403 => 'Pelanggaran otorisasi (RBAC / Least Privilege): aktor tidak memiliki izin ke endpoint ini.',
            426 => 'Versi aplikasi klien ditolak oleh kontrol versi minimum (HTTP 426).',
            429 => 'Pembatasan laju (rate limit) diaktifkan untuk melindungi ketersediaan layanan dan basis data.',
            default => 'Permintaan diblokir sementara karena Mode Maintenance sedang aktif (HTTP 503).',
        };

        LogSistem::keamanan($event, $pesan, $status);
    }
}
