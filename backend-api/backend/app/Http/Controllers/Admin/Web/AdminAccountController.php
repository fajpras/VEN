<?php

namespace App\Http\Controllers\Admin\Web;

use App\Http\Controllers\Controller;
use App\Models\Pengguna;
use App\Models\SanksiAkun;
use App\Support\AdminListOptions;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\View\View;

class AdminAccountController extends Controller
{
    /**
     * Menampilkan daftar akun pengguna pada panel admin web dengan pencarian, filter status/rentang tanggal,
     * penghitungan jumlah karya & pameran, serta opsi pengurutan dan tampilan.
     */
    public function index(Request $request): View
    {
        $cari = $request->query('cari');
        $status = $request->query('status');
        $sort = $request->query('sort', 'newest');
        $from = $request->query('from');
        $to = $request->query('to');
        $perPage = AdminListOptions::perPage($request);
        $viewMode = AdminListOptions::viewMode($request);

        $query = Pengguna::query()
            ->withCount(['karya', 'pameran'])
            ->when($cari, function ($q) use ($cari) {
                $pattern = '%'.addcslashes($cari, '%_').'%';
                $q->where(function ($sub) use ($pattern) {
                    $sub->where('nama', 'like', $pattern)
                        ->orWhere('nama_panggilan', 'like', $pattern)
                        ->orWhere('email', 'like', $pattern);
                });
            })
            ->when(in_array($status, ['aktif', 'ditangguhkan', 'nonaktifkan'], true), function ($q) use ($status) {
                $q->where('status', $status);
            });

        if (is_string($from) && trim($from) !== '') {
            try {
                $query->where('created_at', '>=', Carbon::parse($from));
            } catch (\Throwable) {
            }
        }
        if (is_string($to) && trim($to) !== '') {
            try {
                $query->where('created_at', '<=', Carbon::parse($to));
            } catch (\Throwable) {
            }
        }

        match ($sort) {
            'oldest' => $query->oldest('created_at'),
            'az' => $query->orderBy('nama_panggilan', 'asc')->orderBy('nama', 'asc'),
            'za' => $query->orderBy('nama_panggilan', 'desc')->orderBy('nama', 'desc'),
            'posts' => $query->orderByDesc('karya_count')->latest('created_at'),
            'posts_low' => $query->orderBy('karya_count', 'asc')->latest('created_at'),
            'exhibitions' => $query->orderByDesc('pameran_count')->latest('created_at'),
            'exhibitions_low' => $query->orderBy('pameran_count', 'asc')->latest('created_at'),
            default => $query->latest('created_at'),
        };

        $pengguna = $query->paginate($perPage);
        $perPageOptions = AdminListOptions::PER_PAGE_OPTIONS;

        return view('admin.accounts.index', compact('pengguna', 'viewMode', 'perPage', 'perPageOptions', 'status', 'sort', 'from', 'to'));
    }

    /**
     * Memberikan sanksi (24h, 7d, 30d, atau permanen) kepada pengguna non-admin di dalam transaksi
     * dengan lockForUpdate() untuk mencegah sanksi ganda, lalu menyinkronkan status akun.
     */
    public function suspend(Request $request, string $id): RedirectResponse
    {
        $validated = $request->validate([
            'jenis_sanksi' => ['required', 'in:ditangguhkan,diblokir'],
            'alasan' => ['required', 'string', 'max:255'],
            'duration' => ['required', 'string'],
        ]);

        try {
            $result = DB::transaction(function () use ($id, $request, $validated): array {
                $user = Pengguna::where('id_pengguna', $id)
                    ->lockForUpdate()
                    ->first();

                if (! $user) {
                    return ['error' => __('admin.accounts.not_found')];
                }

                if ($user->isAdmin() || $user->id_pengguna === $request->user('web')?->id_pengguna) {
                    return ['error' => __('admin.accounts.cannot_suspend_admin')];
                }

                if ($user->sanksiAktif() !== null || $user->status === 'ditangguhkan') {
                    return ['error' => __('admin.accounts.already_suspended', ['name' => $user->nama])];
                }

                $days = match ($validated['duration']) {
                    '24h' => 1,
                    '7d' => 7,
                    '30d' => 30,
                    default => null,
                };

                SanksiAkun::create([
                    'id_pengguna' => $user->id_pengguna,
                    'jenis_sanksi' => $validated['jenis_sanksi'],
                    'alasan' => $validated['alasan'],
                    'mulai' => now(),
                    'berakhir' => $days ? now()->addDays($days) : null,
                ]);

                $user->sinkronStatusSanksi();

                return ['success' => __('admin.accounts.suspend_success')];
            });

            if (isset($result['error'])) {
                return redirect()->route('admin.accounts')->with('error', $result['error']);
            }
        } catch (\Throwable $e) {
            report($e);

            return redirect()
                ->route('admin.accounts')
                ->with('error', __('admin.accounts.suspend_failed'));
        }

        return redirect()->route('admin.accounts')->with('success', $result['success']);
    }
}
