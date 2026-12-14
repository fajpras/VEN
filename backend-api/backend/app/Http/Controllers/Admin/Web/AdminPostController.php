<?php

namespace App\Http\Controllers\Admin\Web;

use App\Http\Controllers\Controller;
use App\Models\Karya;
use App\Models\Kategori;
use App\Support\AdminListOptions;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\View\View;

class AdminPostController extends Controller
{
    /**
     * Menampilkan daftar karya pada panel admin web dengan filter pencarian, kategori, jenis (poster/video),
     * rentang tanggal, serta pengurutan, dengan daftar kategori cadangan jika tabel kategori kosong.
     */
    public function index(Request $request): View
    {
        $cari = $request->query('cari');
        $kategori = $request->query('kategori');
        $jenis = $request->query('jenis');
        $sort = $request->query('sort', 'newest');
        $from = $request->query('from');
        $to = $request->query('to');
        $perPage = AdminListOptions::perPage($request);
        $viewMode = AdminListOptions::viewMode($request);

        $query = Karya::query()
            ->with(['pengguna', 'kategori'])
            ->when($cari, function ($q) use ($cari) {
                $pattern = '%'.addcslashes($cari, '%_').'%';
                $q->where(function ($sub) use ($pattern) {
                    $sub->where('judul', 'like', $pattern)
                        ->orWhere('deskripsi', 'like', $pattern);
                });
            })
            ->when($kategori, function ($q) use ($kategori) {
                $q->whereHas('kategori', function ($sub) use ($kategori) {
                    $sub->where('kategori', $kategori);
                });
            })
            ->when(in_array($jenis, ['poster', 'video'], true), function ($q) use ($jenis) {
                $q->where('jenis', $jenis);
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
            'title', 'az' => $query->orderBy('judul', 'asc'),
            'za' => $query->orderBy('judul', 'desc'),
            default => $query->latest('created_at'),
        };

        $karya = $query->paginate($perPage);

        $kategoriList = Kategori::pluck('kategori')->filter()->values()->toArray();
        if (empty($kategoriList)) {
            $kategoriList = ['Internet of Things', 'Virtual Reality', 'Artificial Intelligence', 'Game Development', 'Graphic Design'];
        }

        $perPageOptions = AdminListOptions::PER_PAGE_OPTIONS;

        return view('admin.posts.index', compact('karya', 'kategoriList', 'viewMode', 'perPage', 'perPageOptions', 'jenis', 'sort', 'from', 'to'));
    }

    /**
     * Menghapus (soft-delete) karya dari panel admin web dan mengalihkan dengan pesan status.
     */
    public function destroy(string $id): RedirectResponse
    {
        try {
            $post = Karya::find($id);

            if (! $post) {
                return redirect()
                    ->route('admin.posts')
                    ->with('error', 'Artwork post could not be found. Nothing was removed.');
            }

            $post->delete();
        } catch (\Throwable $e) {
            report($e);

            return redirect()
                ->route('admin.posts')
                ->with('error', 'Failed to remove the artwork post. Please check the application logs.');
        }

        return redirect()->route('admin.posts')->with('success', 'Artwork post was successfully removed from public feeds.');
    }
}
