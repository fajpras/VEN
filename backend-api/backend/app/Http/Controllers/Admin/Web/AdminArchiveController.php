<?php

namespace App\Http\Controllers\Admin\Web;

use App\Http\Controllers\Controller;
use App\Models\Karya;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Services\LogSistem;
use App\Support\AdminListOptions;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\View\View;

class AdminArchiveController extends Controller
{
    /**
     * Menampilkan halaman arsip web untuk tab pameran/karya terhapus lunak dan akun tersanksi,
     * lengkap dengan ringkasan jumlah per tab, pencarian, filter tanggal, dan pengurutan.
     */
    public function index(Request $request): View
    {
        $tab = (string) $request->query('tab', 'exhibitions');
        if (! in_array($tab, ['exhibitions', 'posts', 'accounts'], true)) {
            $tab = 'exhibitions';
        }

        $cari = $request->query('cari');
        $sort = $request->query('sort', 'newest');
        $from = $request->query('from');
        $to = $request->query('to');
        $perPage = AdminListOptions::perPage($request);
        $perPageOptions = AdminListOptions::PER_PAGE_OPTIONS;

        $suspendedAccountsBase = fn () => Pengguna::query()
            ->where('role', '!=', 'admin')
            ->whereIn('status', ['ditangguhkan', 'nonaktifkan']);

        $counts = [
            'exhibitions' => Pameran::onlyTrashed()->count(),
            'posts' => Karya::onlyTrashed()->count(),
            'accounts' => $suspendedAccountsBase()->count(),
        ];

        $dateCol = $tab === 'accounts' ? 'updated_at' : 'deleted_at';
        $alphaCol = $tab === 'accounts' ? 'nama_panggilan' : 'judul';

        $query = match ($tab) {
            'posts' => Karya::onlyTrashed()
                ->with(['pengguna', 'kategori'])
                ->when($cari, function ($q) use ($cari) {
                    $pattern = '%'.addcslashes($cari, '%_').'%';
                    $q->where('judul', 'like', $pattern);
                }),
            'accounts' => $suspendedAccountsBase()
                ->with(['sanksi' => fn ($q) => $q->latest('id_sanksi')])
                ->when($cari, function ($q) use ($cari) {
                    $pattern = '%'.addcslashes($cari, '%_').'%';
                    $q->where(function ($sub) use ($pattern) {
                        $sub->where('nama', 'like', $pattern)
                            ->orWhere('nama_panggilan', 'like', $pattern)
                            ->orWhere('email', 'like', $pattern);
                    });
                }),
            default => Pameran::onlyTrashed()
                ->with(['pengguna'])
                ->when($cari, function ($q) use ($cari) {
                    $pattern = '%'.addcslashes($cari, '%_').'%';
                    $q->where('judul', 'like', $pattern);
                }),
        };

        if (is_string($from) && trim($from) !== '') {
            try {
                $query->where($dateCol, '>=', Carbon::parse($from));
            } catch (\Throwable) {
            }
        }
        if (is_string($to) && trim($to) !== '') {
            try {
                $query->where($dateCol, '<=', Carbon::parse($to));
            } catch (\Throwable) {
            }
        }

        match ($sort) {
            'oldest' => $query->oldest($dateCol),
            'az' => $query->orderBy($alphaCol, 'asc'),
            'za' => $query->orderBy($alphaCol, 'desc'),
            default => $query->latest($dateCol),
        };

        $items = $query->paginate($perPage);

        return view('admin.archive.index', compact('items', 'tab', 'counts', 'perPage', 'perPageOptions', 'sort', 'from', 'to'));
    }

    /**
     * Memulihkan pameran, karya, atau akun tersanksi dari arsip (untuk akun: mengakhiri sanksi aktif
     * dan mengubah status ke aktif), lalu mencatat tindakan ke log aktivitas.
     */
    public function restore(Request $request, string $type, string $id): RedirectResponse
    {
        if (! in_array($type, ['exhibitions', 'posts', 'accounts'], true)) {
            return redirect()->route('admin.archive')->with('error', __('admin.archive.not_found'));
        }

        $model = match ($type) {
            'exhibitions' => Pameran::onlyTrashed()->find($id),
            'posts' => Karya::onlyTrashed()->find($id),
            'accounts' => Pengguna::query()
                ->where('role', '!=', 'admin')
                ->whereIn('status', ['ditangguhkan', 'nonaktifkan'])
                ->find($id),
        };

        if (! $model) {
            return redirect()
                ->route('admin.archive', ['tab' => $type])
                ->with('error', __('admin.archive.not_found'));
        }

        if ($type === 'accounts') {
            $model->sanksi()
                ->where(fn ($q) => $q->whereNull('berakhir')->orWhere('berakhir', '>', now()))
                ->update(['berakhir' => now()]);
            $model->forceFill(['status' => 'aktif'])->save();
        } else {
            $model->restore();
        }

        [$jenis, $label, $successKey] = match ($type) {
            'exhibitions' => ['pameran', "pameran #{$model->id_pameran} \"{$model->judul}\"", 'admin.archive.restored_exhibition'],
            'posts' => ['karya', "karya #{$model->id_karya} \"{$model->judul}\"", 'admin.archive.restored_post'],
            'accounts' => ['pengguna', "akun tersanksi \"{$model->nama_panggilan}\"", 'admin.archive.restored_account'],
        };

        LogSistem::aktivitas(
            entitas: $request->user('web')?->nama,
            jenis: $jenis,
            pesan: "Memulihkan {$label} dari arsip",
            status: 'berhasil',
            idPengguna: $request->user('web')?->id_pengguna,
            aksi: 'pulih',
        );

        return redirect()
            ->route('admin.archive', ['tab' => $type])
            ->with('success', __($successKey));
    }
}
