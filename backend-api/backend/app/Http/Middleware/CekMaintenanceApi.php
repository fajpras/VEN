<?php

namespace App\Http\Middleware;

use App\Services\MaintenanceMode;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * Menolak seluruh request API mobile (termasuk login dan registrasi) dengan HTTP 503
 * selama mode maintenance diaktifkan oleh administrator.
 */
class CekMaintenanceApi
{
    public function handle(Request $request, Closure $next): Response
    {
        if ($request->is('api/app-status')) {
            return $next($request);
        }

        $state = MaintenanceMode::get();
        if (! $state['active']) {
            return $next($request);
        }

        return response()->json([
            'success' => false,
            'maintenance' => true,
            'code' => 'MAINTENANCE_MODE',
            'message' => $state['message'],
            'starts_at' => $state['starts_at'],
            'ends_at' => $state['ends_at'],
        ], 503);
    }
}
