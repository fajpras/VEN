<?php

namespace App\Http\Middleware;

use App\Services\LogSistem;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * Memastikan seluruh operasi endpoint API & Panel Admin yang bukan merupakan peristiwa keamanan
 * (dan belum dicatat secara spesifik oleh AktivitasObserver / Controller) tercatat di `log_aktivitas`.
 */
class CatatAktivitasEndpoint
{
    public function handle(Request $request, Closure $next): Response
    {
        return $next($request);
    }

    public function terminate(Request $request, Response $response): void
    {
        if (! $request->is('api', 'api/*', 'admin', 'admin/*')) {
            return;
        }

        // Endpoint autentikasi & keamanan murni dicatat di `log_keamanan` (bukan `log_aktivitas`).
        if ($request->is('api/auth/*', 'admin/login', 'admin/logout')) {
            return;
        }

        // Endpoint polling status aplikasi tidak perlu dicatat agar tidak memenuhi log audit.
        if ($request->is('api/app-status')) {
            return;
        }

        $status = $response->getStatusCode();

        // Kode status keamanan (401, 403, 426, 429, 503) dipisahkan khusus ke `log_keamanan`.
        if (in_array($status, [401, 403, 426, 429, 503], true)) {
            return;
        }

        // Jangan duplikasi jika AktivitasObserver atau Controller sudah mencatat aktivitas request ini.
        if ($request->attributes->get('sudah_catat_aktivitas', false)) {
            return;
        }

        $method = strtoupper($request->method());
        $aksi = match ($method) {
            'POST' => 'tambah',
            'PUT', 'PATCH' => 'ubah',
            'DELETE' => 'hapus',
            default => 'lihat',
        };

        $jenis = $this->deteksiJenis($request);
        $path = '/'.ltrim($request->path(), '/');
        $statusLog = $status < 400 ? 'berhasil' : 'gagal';

        $pesan = $status < 400
            ? "Mengakses endpoint {$method} {$path} (HTTP {$status})"
            : "Operasi {$method} {$path} gagal diproses (HTTP {$status})";

        LogSistem::aktivitas(
            entitas: null,
            jenis: $jenis,
            pesan: $pesan,
            status: $statusLog,
            idPengguna: null,
            aksi: $aksi,
            method: $method,
            statusKode: $status,
        );
    }

    private function deteksiJenis(Request $request): string
    {
        $segmen = $request->is('api/*') ? $request->segment(2) : $request->segment(1);
        $segmen = strtolower((string) $segmen);

        return match ($segmen) {
            'profil', 'pengguna' => 'profil',
            'pameran', 'exhibitions' => 'pameran',
            'karya' => 'karya',
            'model-3d', 'exhibition_templates' => 'model',
            'undangan' => 'undangan',
            'ruangan', 'room-server' => 'ruangan',
            'notifikasi', 'fcm-token' => 'notifikasi',
            'ai' => 'ai',
            'pencarian' => 'pencarian',
            'admin' => 'admin',
            default => 'sistem',
        };
    }
}
