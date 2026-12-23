<?php

namespace App\Http\Controllers;

use App\Services\AppVersionConfig;
use App\Services\MaintenanceMode;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/**
 * Status aplikasi untuk client mobile/Unity: mode maintenance aktif, pesan &
 * jadwalnya, serta evaluasi versi aplikasi dari header/query `version_code`.
 *
 * Sebelumnya Closure di routes/api.php; dipindah ke controller invokable agar
 * `php artisan route:cache` dapat menyimpan route tanpa Closure.
 */
class AppStatusController extends Controller
{
    public function __invoke(Request $request): JsonResponse
    {
        $state = MaintenanceMode::get();
        $clientVersionCode = AppVersionConfig::parseVersionCode(
            $request->header('X-App-Version-Code') ?? $request->query('version_code')
        );
        $version = AppVersionConfig::evaluate($clientVersionCode);

        return response()->json([
            'maintenance' => $state['active'],
            'message' => $state['message'],
            'starts_at' => $state['starts_at'],
            'ends_at' => $state['ends_at'],
            'updated_at' => $state['updated_at'],
            'app_version' => $version,
        ]);
    }
}
