<?php

namespace App\Http\Controllers\Admin\Web;

use App\Http\Controllers\Controller;
use App\Models\LogAktivitas;
use App\Models\LogKeamanan;
use App\Support\AdminListOptions;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\View\View;

class AdminLogController extends Controller
{
    /**
     * Menampilkan log aktivitas atau log keamanan pada panel admin web berdasarkan tab,
     * disertai pencarian, filter khusus tab (aksi/status atau method/status_group), rentang waktu, dan sorting.
     */
    public function index(Request $request): View
    {
        $tab = $request->query('tab', 'aktivitas');
        if (! in_array($tab, ['aktivitas', 'keamanan'], true)) {
            $tab = 'aktivitas';
        }

        $cari = $request->query('cari');
        $aksi = $request->query('aksi');
        $status = $request->query('status');
        $method = $request->query('method');
        $statusGroup = $request->query('status_group');
        $sort = $request->query('sort', 'newest');
        $from = $request->query('from');
        $to = $request->query('to');
        $hideAppStatus = $request->boolean('hide_app_status');
        $hideActivityLog = $request->boolean('hide_activity_log');
        $perPage = AdminListOptions::perPage($request);
        $viewMode = AdminListOptions::viewMode($request);

        if ($tab === 'keamanan') {
            $query = LogKeamanan::query()
                ->with(['pengguna'])
                ->when($cari, function ($q) use ($cari) {
                    $pattern = '%'.addcslashes($cari, '%_').'%';
                    $q->where(function ($sub) use ($pattern) {
                        $sub->where('id_request', 'like', $pattern)
                            ->orWhere('event', 'like', $pattern)
                            ->orWhere('endpoint', 'like', $pattern)
                            ->orWhere('method', 'like', $pattern)
                            ->orWhere('ip_address', 'like', $pattern)
                            ->orWhere('user_agent', 'like', $pattern)
                            ->orWhere('pesan', 'like', $pattern);
                    });
                })
                ->when(in_array(strtoupper((string) $method), ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'], true), function ($q) use ($method) {
                    $q->where('method', strtoupper((string) $method));
                })
                ->when(in_array($statusGroup, ['2xx', '4xx', '5xx'], true), function ($q) use ($statusGroup) {
                    match ($statusGroup) {
                        '2xx' => $q->whereBetween('status_kode', [200, 299]),
                        '4xx' => $q->whereBetween('status_kode', [400, 499]),
                        '5xx' => $q->where('status_kode', '>=', 500),
                    };
                });

            if (is_string($from) && trim($from) !== '') {
                try {
                    $query->where('waktu', '>=', Carbon::parse($from));
                } catch (\Throwable) {
                }
            }
            if (is_string($to) && trim($to) !== '') {
                try {
                    $query->where('waktu', '<=', Carbon::parse($to));
                } catch (\Throwable) {
                }
            }

            match ($sort) {
                'oldest' => $query->oldest('waktu')->oldest('id_log'),
                'az' => $query->orderBy('event', 'asc')->latest('id_log'),
                'za' => $query->orderBy('event', 'desc')->latest('id_log'),
                default => $query->latest('waktu')->latest('id_log'),
            };

            $logs = $query->paginate($perPage);
        } else {
            $query = LogAktivitas::query()
                ->with(['pengguna'])
                ->when($cari, function ($q) use ($cari) {
                    $pattern = '%'.addcslashes($cari, '%_').'%';
                    $q->where(function ($sub) use ($pattern) {
                        $sub->where('id_request', 'like', $pattern)
                            ->orWhere('pesan', 'like', $pattern)
                            ->orWhere('entitas', 'like', $pattern)
                            ->orWhere('endpoint', 'like', $pattern)
                            ->orWhere('method', 'like', $pattern)
                            ->orWhere('ip_address', 'like', $pattern)
                            ->orWhere('user_agent', 'like', $pattern)
                            ->orWhere('aksi', 'like', $pattern);
                    });
                })
                ->when(in_array($aksi, LogAktivitas::AKSI, true), function ($q) use ($aksi) {
                    $q->where('aksi', $aksi);
                })
                ->when(in_array($status, ['berhasil', 'gagal'], true), function ($q) use ($status) {
                    $q->where('status', $status);
                })
                ->when(in_array(strtoupper((string) $method), ['GET', 'POST', 'PUT', 'PATCH', 'DELETE'], true), function ($q) use ($method) {
                    $q->where('method', strtoupper((string) $method));
                })
                ->when($hideAppStatus, function ($q) {
                    $q->where(function ($sub) {
                        $sub->whereNull('endpoint')
                            ->orWhere('endpoint', '!=', '/api/app-status');
                    });
                })
                ->when($hideActivityLog, function ($q) {
                    $q->where(function ($sub) {
                        $sub->whereNull('endpoint')
                            ->orWhere('endpoint', '!=', '/admin/activity-log');
                    });
                });

            if (is_string($from) && trim($from) !== '') {
                try {
                    $query->where('waktu', '>=', Carbon::parse($from));
                } catch (\Throwable) {
                }
            }
            if (is_string($to) && trim($to) !== '') {
                try {
                    $query->where('waktu', '<=', Carbon::parse($to));
                } catch (\Throwable) {
                }
            }

            match ($sort) {
                'oldest' => $query->oldest('waktu')->oldest('id_log'),
                'az' => $query->orderBy('entitas', 'asc')->latest('id_log'),
                'za' => $query->orderBy('entitas', 'desc')->latest('id_log'),
                default => $query->latest('waktu')->latest('id_log'),
            };

            $logs = $query->paginate($perPage);
        }

        $perPageOptions = AdminListOptions::PER_PAGE_OPTIONS;

        return view('admin.logs.index', compact(
            'logs', 'tab', 'viewMode', 'perPage', 'perPageOptions',
            'aksi', 'status', 'method', 'statusGroup', 'sort', 'from', 'to',
            'hideAppStatus', 'hideActivityLog'
        ));
    }
}
