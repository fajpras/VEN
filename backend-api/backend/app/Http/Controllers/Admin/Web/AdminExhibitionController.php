<?php

namespace App\Http\Controllers\Admin\Web;

use App\Http\Controllers\Controller;
use App\Models\Pameran;
use App\Support\AdminListOptions;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\View\View;

class AdminExhibitionController extends Controller
{
    /**
     * Menampilkan daftar pameran pada panel admin web dengan filter judul, tipe, rentang tanggal,
     * pengurutan, serta jumlah ruangan dan karya terkait.
     */
    public function index(Request $request): View
    {
        $cari = $request->query('cari');
        $tipe = $request->query('tipe');
        $sort = $request->query('sort', 'newest');
        $from = $request->query('from');
        $to = $request->query('to');
        $perPage = AdminListOptions::perPage($request);
        $viewMode = AdminListOptions::viewMode($request);

        $query = Pameran::query()
            ->with(['pengguna'])
            ->withCount(['ruangan', 'karya'])
            ->when($cari, function ($q) use ($cari) {
                $pattern = '%'.addcslashes($cari, '%_').'%';
                $q->where(function ($sub) use ($pattern) {
                    $sub->where('judul', 'like', $pattern);
                });
            })
            ->when(in_array($tipe, ['kecil', 'sedang', 'besar'], true), function ($q) use ($tipe) {
                $q->where('tipe', $tipe);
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
            'az' => $query->orderBy('judul', 'asc'),
            'za' => $query->orderBy('judul', 'desc'),
            default => $query->latest('created_at'),
        };

        $pameran = $query->paginate($perPage);
        $perPageOptions = AdminListOptions::PER_PAGE_OPTIONS;

        return view('admin.exhibitions.index', compact('pameran', 'viewMode', 'perPage', 'perPageOptions', 'tipe', 'sort', 'from', 'to'));
    }

    /**
     * Menurunkan (soft-delete) pameran dari panel admin web dan mengalihkan dengan pesan status.
     */
    public function destroy(string $id): RedirectResponse
    {
        try {
            $exhibit = Pameran::find($id);

            if (! $exhibit) {
                return redirect()
                    ->route('admin.exhibitions')
                    ->with('error', 'Virtual exhibition could not be found. Nothing was removed.');
            }

            $exhibit->delete();
        } catch (\Throwable $e) {
            report($e);

            return redirect()
                ->route('admin.exhibitions')
                ->with('error', 'Failed to take down the virtual exhibition. Please check the application logs.');
        }

        return redirect()->route('admin.exhibitions')->with('success', 'Virtual exhibition was successfully taken down.');
    }
}
