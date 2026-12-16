<?php

namespace App\Http\Middleware;

use App\Services\AppVersionConfig;
use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * Menolak request API dari aplikasi mobile yang versinya lebih rendah dari `min_version_code`
 * (atau APK lawas tanpa header versi jika `enforce_legacy_clients` diaktifkan) dengan HTTP 426.
 */
class CekVersiAplikasiApi
{
    public function handle(Request $request, Closure $next): Response
    {
        if ($request->is('api/app-status') || $request->is('api/karya/*/berkas')) {
            return $next($request);
        }

        $clientVersionCode = AppVersionConfig::parseVersionCode($request->header('X-App-Version-Code'));
        $evaluation = AppVersionConfig::evaluate($clientVersionCode);

        if (! $evaluation['force_update']) {
            return $next($request);
        }

        return response()->json([
            'success' => false,
            'update_required' => true,
            'code' => 'UPDATE_REQUIRED',
            'message' => $evaluation['update_message'],
            'latest_version_code' => $evaluation['latest_version_code'],
            'latest_version_name' => $evaluation['latest_version_name'],
            'min_version_code' => $evaluation['min_version_code'],
            'update_url' => $evaluation['update_url'],
        ], 426);
    }
}
