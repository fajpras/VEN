<?php

namespace App\Http\Controllers\Pengguna;

use App\Http\Controllers\Controller;
use App\Http\Resources\KaryaKatalogResource;
use App\Models\Kategori;
use App\Models\Karya;
use App\Models\Model3D;
use App\Models\Objek;
use App\Models\Pameran;
use App\Models\PosisiObjek;
use App\Services\LogSistem;
use App\Services\Pameran\PenyusunRoomDto;
use App\Services\ProfanityFilter;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Illuminate\Validation\Rule;

class PameranController extends Controller
{
    private const PENGGUNA_PUBLIK = 'pengguna:id_pengguna,nama,nama_panggilan,foto_profil';

    public function __construct(private readonly PenyusunRoomDto $penyusunRoomDto) {}

    /**
     * Menampilkan daftar pameran milik pengguna aktif (aktifPemilik), dengan filter judul,
     * tipe ruangan, pemilik tertentu, atau pameran milik pengguna saat ini.
     */
    public function index(Request $request)
    {
        $request->validate([
            'judul' => ['nullable', 'string', 'max:100'],
            'tipe' => ['nullable', Rule::in(['kecil', 'sedang', 'besar', 'acara'])],
        ]);

        $pameran = Pameran::with(['model3d', self::PENGGUNA_PUBLIK])
            ->aktifPemilik()
            ->when($request->filled('judul'), fn ($q) => $q->where('judul', 'like', '%'.$this->escapeLike($request->query('judul')).'%'))
            ->when($request->filled('tipe'), fn ($q) => $q->where('tipe', $request->query('tipe')))
            ->when($request->filled('pengguna'), fn ($q) => $q->where('id_pengguna', $request->query('pengguna')))
            ->when($request->boolean('milikku'), fn ($q) => $q->where('id_pengguna', $request->user()->id_pengguna))
            ->latest('pameran.created_at')
            ->orderByDesc('pameran.id_pameran')
            ->paginate(24);

        return $this->ok($pameran);
    }

    /**
     * Menyajikan rekomendasi pameran terpaginasi berdasarkan jumlah bobot minat kategori pengguna
     * terhadap karya di dalam pameran (kecuali jika memilih "Others"), serta mendeprioritaskan
     * pameran milik sendiri yang lebih lama dari 24 jam.
     */
    public function rekomendasi(Request $request)
    {
        $user = $request->user();
        $perPage = min($request->integer('per_page', 8), 16);

        $userCategories = $user ? $user->kategori()->get() : collect();
        $hasOthers = $userCategories->contains(fn ($k) => strcasecmp($k->kategori, 'others') === 0);

        $query = Pameran::query()
            ->aktifPemilik()
            ->with(['model3d', self::PENGGUNA_PUBLIK, 'karya.kategori']);

        if ($user && $user->kategori()->exists() && ! $hasOthers) {
            $subqueryBobot = DB::table('karya')
                ->join('pengguna_kategori', function ($join) use ($user) {
                    $join->on('karya.id_kategori', '=', 'pengguna_kategori.id_kategori')
                        ->where('pengguna_kategori.id_pengguna', '=', $user->id_pengguna);
                })
                ->whereColumn('karya.id_pameran', 'pameran.id_pameran')
                ->whereNull('karya.deleted_at')
                ->selectRaw('COALESCE(SUM(pengguna_kategori.bobot), 0)');

            $query->orderByDesc($subqueryBobot);
        }

        if ($user) {
            $query->orderByRaw(
                'CASE WHEN pameran.id_pengguna = ? AND pameran.created_at < ? THEN 1 ELSE 0 END ASC',
                [$user->id_pengguna, now()->subHours(24)]
            );
        }

        $pameran = $query
            ->latest('pameran.created_at')
            ->orderByDesc('pameran.id_pameran')
            ->paginate($perPage);

        return $this->ok($pameran);
    }

    /**
     * Menampilkan detail pameran beserta model3d, ruangan, objek 3D, dan karya terkait
     * jika pemilik berstatus aktif (404 jika tidak).
     */
    public function show(Pameran $pameran)
    {
        $pameran->loadMissing('pengguna');
        if ($pameran->pengguna?->status !== 'aktif') {
            return $this->notFound('Pameran tidak ditemukan.');
        }

        return $this->ok($pameran->load([
            'model3d', self::PENGGUNA_PUBLIK, 'ruangan',
            'objek.posisi', 'objek.model3d', 'objek.karya.kategori',
            'karya.kategori', 'karya.objek.posisi', 'karya.objek.model3d',
        ]));
    }

    /**
     * Membuat pameran baru dalam transaksi dan mengunggah banner ke disk public;
     * menghapus berkas banner bila proses simpan database gagal.
     */
    public function store(Request $request)
    {
        $validated = $request->validate($this->rules(true));
        ProfanityFilter::ensureClean([
            'judul' => $validated['judul'] ?? null,
        ]);

        return DB::transaction(function () use ($request, $validated) {
            $path = null;

            if ($request->hasFile('banner')) {
                $path = $request->file('banner')->store('pameran/banner', 'public');
                $validated['banner'] = Storage::url($path);
            }

            try {
                $pameran = $request->user()->pameran()->create($validated);
                return $this->created($pameran->load('model3d'), 'Pameran dibuat.');
            } catch (\Throwable $e) {
                if ($path) {
                    Storage::disk('public')->delete($path);
                }
                throw $e;
            }
        });
    }

    /**
     * Memperbarui pameran milik pengguna dalam transaksi, mengganti banner pada disk public bila ada,
     * dan menghapus banner lama setelah simpan berhasil (atau banner baru jika gagal).
     */
    public function update(Request $request, Pameran $pameran)
    {
        $this->pastikanPemilik($request, $pameran->id_pengguna);

        $validated = $request->validate($this->rules(false));
        ProfanityFilter::ensureClean([
            'judul' => $validated['judul'] ?? null,
        ]);

        return DB::transaction(function () use ($request, $pameran, $validated) {
            $newPath = null;

            if ($request->hasFile('banner')) {
                $newPath = $request->file('banner')->store('pameran/banner', 'public');
                $validated['banner'] = Storage::url($newPath);
            }

            try {
                $oldBanner = $pameran->banner;
                $pameran->fill($validated)->save();

                if ($newPath && $oldBanner) {
                    $oldPath = str_replace('/storage/', '', parse_url($oldBanner, PHP_URL_PATH));
                    Storage::disk('public')->delete($oldPath);
                }

                return $this->ok($pameran->load('model3d'), 'Pameran diperbarui.');
            } catch (\Throwable $e) {
                if ($newPath) {
                    Storage::disk('public')->delete($newPath);
                }
                throw $e;
            }
        });
    }

    /**
     * Melakukan soft-delete pameran milik pengguna dalam transaksi sambil melepas tautan
     * id_pameran/id_objek pada karya terkait; objek, ruangan, dan banner tetap disimpan untuk arsip.
     */
    public function destroy(Request $request, Pameran $pameran)
    {
        $this->pastikanPemilik($request, $pameran->id_pengguna);

        return DB::transaction(function () use ($pameran) {
            // Soft delete: ven_user hanya berhak UPDATE (deleted_at), bukan DELETE. Objek 3D, ruangan,
            // undangan, dan banner dipertahankan agar admin dapat memulihkan pameran dari arsip.
            Karya::withTrashed()
                ->where('id_pameran', $pameran->id_pameran)
                ->update(['id_pameran' => null, 'id_objek' => null]);

            $pameran->delete();

            return $this->ok(null, 'Pameran dihapus.');
        });
    }

    /**
     * Menampilkan katalog karya terpaginasi dalam satu pameran (KaryaKatalogResource)
     * dengan filter jenis, kategori, dan kata kunci q, serta validasi status aktif pameran dan pemiliknya.
     */
    public function katalogKarya(Request $request, Pameran $pameran)
    {
        $request->validate([
            'jenis'       => ['nullable', Rule::in(['poster', 'video'])],
            'id_kategori' => ['nullable', 'integer', 'exists:kategori,id_kategori'],
            'q'           => ['nullable', 'string', 'max:100'],
            'per_page'    => ['nullable', 'integer', 'min:1', 'max:50'],
        ]);

        $perPage = (int) $request->input('per_page', 24);
        $q = trim((string) $request->query('q', ''));

        $paginator = Karya::query()
            ->aktifPemilik()
            ->whereHas('pameran', fn ($p) => $p->aktifPemilik())
            ->with(['kategori', self::PENGGUNA_PUBLIK, 'objek.posisi'])
            ->where('id_pameran', $pameran->id_pameran)
            ->when($request->filled('jenis'), fn ($query) => $query->where('jenis', $request->query('jenis')))
            ->when($request->filled('id_kategori'), fn ($query) => $query->where('id_kategori', $request->integer('id_kategori')))
            ->when($q !== '', function ($query) use ($q) {
                $pattern = '%'.addcslashes($q, '%_').'%';
                $query->where(function ($sub) use ($pattern) {
                    $sub->where('judul', 'like', $pattern)
                        ->orWhere('deskripsi', 'like', $pattern);
                });
            })
            ->latest('created_at')
            ->paginate($perPage);

        if ($paginator->isEmpty() && ! Pameran::query()->aktifPemilik()->whereKey($pameran->id_pameran)->exists()) {
            return $this->notFound('Pameran tidak ditemukan.');
        }

        return $this->ok([
            'pameran'      => [
                'id_pameran' => (string) $pameran->id_pameran,
                'judul'      => (string) $pameran->judul,
            ],
            'data'         => KaryaKatalogResource::collection($paginator->getCollection())->resolve($request),
            'current_page' => $paginator->currentPage(),
            'last_page'    => $paginator->lastPage(),
            'per_page'     => $paginator->perPage(),
            'total'        => $paginator->total(),
        ]);
    }

    /**
     * Membuat atau mengambil ruangan (privat atau umum) pada pameran milik pengguna aktif.
     */
    public function storeRuangan(Request $request, Pameran $pameran)
    {
        $pameran->loadMissing('pengguna');
        if ($pameran->pengguna?->status !== 'aktif') {
            return $this->notFound('Pameran tidak ditemukan.');
        }

        $this->pastikanPemilik($request, $pameran->id_pengguna);

        $validated = $request->validate(['jenis' => ['required', Rule::in(['privat', 'umum'])]]);

        $ruangan = $pameran->ruangan()->firstOrCreate($validated);

        return $ruangan->wasRecentlyCreated
            ? $this->created($ruangan, 'Ruangan dibuat.')
            : $this->ok($ruangan, 'Ruangan sudah ada.');
    }

    /**
     * Menampilkan daftar template Model3D terpaginasi dengan filter opsional jenis (hall/objek).
     */
    public function templates(Request $request)
    {
        $model = Model3D::query()
            ->when($request->enum('jenis', ['hall', 'objek']), fn ($q, $v) => $q->where('jenis', $v))
            ->orderBy('jenis')
            ->orderBy('id_model')
            ->paginate(24);

        return $this->ok($model);
    }

    public function templateShow(Model3D $model3d)
    {
        return $this->ok($model3d->load('objek'));
    }

    /**
     * Mengunggah gambar banner pameran (maks 2 MB) ke disk public dan mengembalikan URL serta path-nya.
     */
    public function uploadBanner(Request $request)
    {
        $request->validate([
            'banner' => ['required', 'file', 'image', 'mimes:jpeg,jpg,png,webp', 'max:2048'],
        ]);

        $path = $request->file('banner')->store('pameran/banner', 'public');

        return $this->ok([
            'url' => Storage::url($path),
            'path' => $path,
        ], 'Banner berhasil diunggah.');
    }

    /**
     * Mempublikasikan pameran 3D baru dari editor Unity: memfilter kata kasar, memvalidasi batas
     * minimal 1 panel serta kapasitas maksimal panel/objek template, membuat pameran, ruangan umum/privat,
     * objek 3D, posisi, dan karya dalam transaksi, lalu mencatat log aktivitas.
     */
    public function storeFromUnity(Request $request)
    {
        $validated = $request->validate([
            'templateId' => ['nullable', 'string'],
            'title' => ['required', 'string', 'max:100'],
            'description' => ['nullable', 'string'],
            'banner' => ['nullable', 'string'],
            'wallColor' => ['nullable', 'string', 'max:10'],
            'items' => ['nullable', 'array'],
        ]);

        // 1. Validasi kata kasar (profanity check)
        if (ProfanityFilter::containsProfanity($validated['title'], $validated['description'] ?? '')) {
            return response()->json([
                'message' => 'mengandung kata kasar',
            ], 422);
        }

        // 2. Normalisasi & validasi batas kapasitas template
        [$tipe, $canonicalKey, $maxPanels, $maxObjects] = $this->resolusiKonfigurasiTemplate(
            ! empty($validated['templateId']) ? $validated['templateId'] : 'template01'
        );

        $items = $validated['items'] ?? [];
        $panelCount = 0;
        $objectCount = 0;

        foreach ($items as $item) {
            $surface = strtolower($item['surface'] ?? '');
            $prefabId = strtolower($item['prefabId'] ?? '');
            $isPanel = ($surface === 'wall') || str_contains($prefabId, 'panel') || str_contains($prefabId, 'poster') || str_contains($prefabId, 'frame');

            if ($isPanel) {
                $panelCount++;
            } else {
                $objectCount++;
            }
        }

        if ($panelCount > $maxPanels) {
            return response()->json([
                'message' => 'panel melebihi jumlah maksimal',
            ], 422);
        }

        if ($objectCount > $maxObjects) {
            return response()->json([
                'message' => 'objek melebihi jumlah maksimal',
            ], 422);
        }

        if ($panelCount < 1) {
            return response()->json([
                'message' => 'minimal 1 panel diperlukan',
            ], 422);
        }

        $pameran = DB::transaction(function () use ($request, $validated, $tipe, $canonicalKey, $items) {
            $user = $request->user();

            $hallModel = Model3D::firstOrCreate(
                ['nama' => 'Hall Template ' . ucfirst($tipe)],
                [
                    'jenis' => 'hall',
                    'file' => 'models/' . $canonicalKey . '.glb',
                    'kapasitas' => (string) match ($tipe) {
                        'sedang' => '14',
                        'besar' => '21',
                        'acara' => '60',
                        default => '9',
                    },
                    'gambar' => 'models/preview.png',
                ]
            );

            $banner = !empty($validated['banner']) ? $validated['banner'] : 'pameran/banner/virtual_art_banner.jpg';

            $pameran = $user->pameran()->create([
                'id_model' => $hallModel->id_model,
                'judul' => $validated['title'],
                'banner' => $banner,
                'warna' => substr($validated['wallColor'] ?? '#1565C0', 0, 7),
                'tipe' => $tipe,
            ]);

            $ruangan = $pameran->ruangan()->create([
                'jenis' => 'umum',
            ]);

            $pameran->ruangan()->create([
                'jenis' => 'privat',
            ]);

            $defaultCategory = Kategori::first();

            if (!empty($items)) {
                foreach ($items as $item) {
                    $posisi = PosisiObjek::create([
                        'posisi_x' => (float) ($item['x'] ?? 0.0),
                        'posisi_y' => (float) ($item['y'] ?? 0.0),
                        'posisi_z' => (float) ($item['z'] ?? 0.0),
                        'rotasi_z' => (float) ($item['rotY'] ?? 0.0),
                    ]);

                    $objekModel = Model3D::firstOrCreate(
                        ['nama' => $item['prefabId'] ?? 'Artwork Panel'],
                        [
                            'jenis' => 'objek',
                            'file' => 'models/' . ($item['prefabId'] ?? 'panel') . '.glb',
                            'kapasitas' => '1',
                            'gambar' => 'models/panel_preview.png',
                        ]
                    );

                    $itemSurface = strtolower($item['surface'] ?? '');
                    $itemPrefab = strtolower($item['prefabId'] ?? '');
                    $isItemPanel = ($itemSurface === 'wall') || str_contains($itemPrefab, 'panel') || str_contains($itemPrefab, 'poster') || str_contains($itemPrefab, 'frame');

                    $objek = Objek::create([
                        'id_pameran' => $pameran->id_pameran,
                        'id_posisi' => $posisi->id_posisi,
                        'id_model' => $objekModel->id_model,
                        'jenis' => $isItemPanel ? 'panel' : 'aset',
                    ]);

                    if (!empty($item['contentUrl']) || !empty($item['artworkTitle'])) {
                        $artworkTitle = !empty($item['artworkTitle']) ? trim($item['artworkTitle']) : ($validated['title'] . ' - Karya');
                        $artworkDesc = !empty($item['artworkDescription']) ? trim($item['artworkDescription']) : ($validated['description'] ?? 'Karya dalam pameran virtual');
                        $categoryId = !empty($item['categoryId']) ? (int) $item['categoryId'] : ($defaultCategory?->id_kategori ?? 1);
                        $fileUrl = $this->normalisasiPathKarya($item['contentUrl'] ?? null);

                        Karya::create([
                            'id_kategori' => $categoryId,
                            'id_pengguna' => $user->id_pengguna,
                            'id_pameran' => $pameran->id_pameran,
                            'id_objek' => $objek->id_objek,
                            'judul' => $artworkTitle,
                            'jenis' => !empty($item['isVideo']) ? 'video' : 'poster',
                            'deskripsi' => $artworkDesc,
                            'file' => $fileUrl,
                        ]);
                    }
                }
            }

            return $pameran;
        });

        // 3. Catat aktivitas SETELAH commit selesai
        LogSistem::aktivitas(
            entitas: $pameran->judul,
            jenis: 'pameran',
            pesan: 'Pameran berhasil dipublikasi',
            status: 'berhasil',
            idPengguna: $request->user()->id_pengguna,
            aksi: 'publikasi'
        );

        return $this->ok([
            'id_pameran' => $pameran->id_pameran,
            'pameran' => $pameran->load(['ruangan', 'model3d']),
        ], 'pameran berhasil dipublikasi');
    }

    /**
     * Memperbarui tata letak pameran 3D dari editor Unity: memvalidasi kepemilikan, profanity filter,
     * dan kapasitas template; mengganti objek/posisi lama dalam transaksi sambil mempertahankan UUID karya
     * yang masih terpasang dan men-soft-delete karya dari panel yang dihapus.
     */
    public function updateFromUnity(Request $request, Pameran $pameran)
    {
        $this->pastikanPemilik($request, $pameran->id_pengguna);

        $validated = $request->validate([
            'templateId' => ['nullable', 'string'],
            'title' => ['required', 'string', 'max:100'],
            'description' => ['nullable', 'string'],
            'banner' => ['nullable', 'string'],
            'wallColor' => ['nullable', 'string', 'max:10'],
            'items' => ['nullable', 'array'],
        ]);

        if (ProfanityFilter::containsProfanity($validated['title'], $validated['description'] ?? '')) {
            return response()->json(['message' => 'mengandung kata kasar'], 422);
        }

        [$tipe, $canonicalKey, $maxPanels, $maxObjects] = $this->resolusiKonfigurasiTemplate(
            ! empty($validated['templateId']) ? $validated['templateId'] : ($pameran->tipe ?: 'template01')
        );

        $items = $validated['items'] ?? [];
        $panelCount = 0;
        $objectCount = 0;

        foreach ($items as $item) {
            $surface = strtolower($item['surface'] ?? '');
            $prefabId = strtolower($item['prefabId'] ?? '');
            $isPanel = ($surface === 'wall') || str_contains($prefabId, 'panel') || str_contains($prefabId, 'poster') || str_contains($prefabId, 'frame');
            if ($isPanel) {
                $panelCount++;
            } else {
                $objectCount++;
            }
        }

        if ($panelCount > $maxPanels) {
            return response()->json(['message' => 'panel melebihi jumlah maksimal'], 422);
        }

        if ($objectCount > $maxObjects) {
            return response()->json(['message' => 'objek melebihi jumlah maksimal'], 422);
        }

        if ($panelCount < 1) {
            return response()->json(['message' => 'minimal 1 panel diperlukan'], 422);
        }

        $pameran = DB::transaction(function () use ($request, $pameran, $validated, $tipe, $items) {
            $user = $request->user();

            $updateData = [
                'judul' => $validated['title'],
                'warna' => substr($validated['wallColor'] ?? ($pameran->warna ?? '#1565C0'), 0, 7),
                'tipe' => $tipe,
            ];
            if (! empty($validated['banner'])) {
                $updateData['banner'] = $validated['banner'];
            }
            $pameran->fill($updateData)->save();

            // Catat karya yang sebelumnya terpasang pada panel pameran ini agar karya dari panel yang dihapus ikut terhapus
            $oldObjekIds = Objek::where('id_pameran', $pameran->id_pameran)->pluck('id_objek');
            $oldPosisiIds = Objek::where('id_pameran', $pameran->id_pameran)->pluck('id_posisi')->filter();
            $previousAttachedKaryaIds = $oldObjekIds->isNotEmpty()
                ? Karya::whereIn('id_objek', $oldObjekIds)
                    ->where('id_pengguna', $user->id_pengguna)
                    ->where('id_pameran', $pameran->id_pameran)
                    ->pluck('id_karya')
                : collect();

            // Lepas referensi objek lama pada karya agar UUID karya tetap aman sebelum objek lama diganti
            if ($oldObjekIds->isNotEmpty()) {
                Karya::whereIn('id_objek', $oldObjekIds)->update(['id_objek' => null]);
                Objek::whereIn('id_objek', $oldObjekIds)->delete();
            }
            if ($oldPosisiIds->isNotEmpty()) {
                PosisiObjek::whereIn('id_posisi', $oldPosisiIds)->delete();
            }

            $defaultCategory = Kategori::first();
            $retainedKaryaIds = [];

            foreach ($items as $item) {
                $posisi = PosisiObjek::create([
                    'posisi_x' => (float) ($item['x'] ?? 0.0),
                    'posisi_y' => (float) ($item['y'] ?? 0.0),
                    'posisi_z' => (float) ($item['z'] ?? 0.0),
                    'rotasi_z' => (float) ($item['rotY'] ?? 0.0),
                ]);

                $objekModel = Model3D::firstOrCreate(
                    ['nama' => $item['prefabId'] ?? 'Artwork Panel'],
                    [
                        'jenis' => 'objek',
                        'file' => 'models/' . ($item['prefabId'] ?? 'panel') . '.glb',
                        'kapasitas' => '1',
                        'gambar' => 'models/panel_preview.png',
                    ]
                );

                $itemSurface = strtolower($item['surface'] ?? '');
                $itemPrefab = strtolower($item['prefabId'] ?? '');
                $isItemPanel = ($itemSurface === 'wall') || str_contains($itemPrefab, 'panel') || str_contains($itemPrefab, 'poster') || str_contains($itemPrefab, 'frame');

                $objek = Objek::create([
                    'id_pameran' => $pameran->id_pameran,
                    'id_posisi' => $posisi->id_posisi,
                    'id_model' => $objekModel->id_model,
                    'jenis' => $isItemPanel ? 'panel' : 'aset',
                ]);

                if (! empty($item['contentUrl']) || ! empty($item['artworkTitle']) || ! empty($item['karyaId'])) {
                    $artworkTitle = ! empty($item['artworkTitle']) ? trim($item['artworkTitle']) : ($validated['title'] . ' - Karya');
                    $artworkDesc = ! empty($item['artworkDescription']) ? trim($item['artworkDescription']) : ($validated['description'] ?? 'Karya dalam pameran virtual');
                    $categoryId = ! empty($item['categoryId']) ? (int) $item['categoryId'] : ($defaultCategory?->id_kategori ?? 1);
                    $existingKarya = ! empty($item['karyaId'])
                        ? Karya::where('id_karya', $item['karyaId'])
                            ->where('id_pengguna', $user->id_pengguna)
                            ->first()
                        : null;

                    $fileUrl = $this->normalisasiPathKarya($item['contentUrl'] ?? null, $existingKarya?->file);
                    $jenisKarya = ! empty($item['isVideo']) ? 'video' : 'poster';

                    if ($existingKarya) {
                        $existingKarya->fill([
                            'id_kategori' => $categoryId,
                            'id_pameran' => $pameran->id_pameran,
                            'id_objek' => $objek->id_objek,
                            'judul' => $artworkTitle,
                            'jenis' => $jenisKarya,
                            'deskripsi' => $artworkDesc,
                            'file' => $fileUrl ?: $existingKarya->file,
                        ])->save();
                        $retainedKaryaIds[] = $existingKarya->id_karya;
                    } else {
                        $createdKarya = Karya::create([
                            'id_kategori' => $categoryId,
                            'id_pengguna' => $user->id_pengguna,
                            'id_pameran' => $pameran->id_pameran,
                            'id_objek' => $objek->id_objek,
                            'judul' => $artworkTitle,
                            'jenis' => $jenisKarya,
                            'deskripsi' => $artworkDesc,
                            'file' => $fileUrl,
                        ]);
                        $retainedKaryaIds[] = $createdKarya->id_karya;
                    }
                }
            }

            // Soft-delete karya yang sebelumnya terpasang pada panel pameran ini tetapi panelnya telah dihapus di editor 3D
            $removedKaryaIds = $previousAttachedKaryaIds->diff($retainedKaryaIds)->values();
            if ($removedKaryaIds->isNotEmpty()) {
                Karya::whereIn('id_karya', $removedKaryaIds)
                    ->where('id_pengguna', $user->id_pengguna)
                    ->where('id_pameran', $pameran->id_pameran)
                    ->delete();
            }

            return $pameran->fresh(['ruangan', 'model3d']);
        });

        LogSistem::aktivitas(
            entitas: $pameran->judul,
            jenis: 'pameran',
            pesan: "Memperbarui tata letak 3D pameran #{$pameran->id_pameran} \"{$pameran->judul}\"",
            status: 'berhasil',
            idPengguna: $request->user()->id_pengguna,
            aksi: 'ubah',
        );

        return $this->ok([
            'id_pameran' => $pameran->id_pameran,
            'pameran' => $pameran,
        ], 'pameran berhasil diperbarui');
    }

    /**
     * Mengembalikan Unity RoomDto publik secara langsung untuk pameran yang pemiliknya berstatus aktif.
     */
    public function roomDto(Pameran $pameran, Request $request)
    {
        $pameran->loadMissing('pengguna');
        if ($pameran->pengguna?->status !== 'aktif') {
            return $this->notFound('Pameran tidak ditemukan.');
        }

        $dto = $this->penyusunRoomDto->susun($pameran, $request->user());

        return response()->json($dto);
    }

    /**
     * Menyelesaikan templateId/alias/tipe mentah dari Unity menjadi tipe pameran, kunci kanonis,
     * serta batas maksimal panel dan objek dari konfigurasi exhibition_templates (fallback template01).
     *
     * @return array{0: string, 1: string, 2: int, 3: int}
     */
    private function resolusiKonfigurasiTemplate(string $rawTemplateId): array
    {
        $normalized = strtolower(trim($rawTemplateId));
        $templatesConfig = config('exhibition_templates.templates', []);
        $matchedConfig = null;
        $canonicalKey = 'template01';

        foreach ($templatesConfig as $key => $cfg) {
            $aliases = array_map('strtolower', $cfg['aliases'] ?? []);
            $cfgTipe = strtolower((string) ($cfg['tipe'] ?? ''));
            if ($normalized === strtolower($key)
                || ($cfgTipe !== '' && $normalized === $cfgTipe)
                || in_array($normalized, $aliases, true)) {
                $matchedConfig = $cfg;
                $canonicalKey = $key;
                break;
            }
        }

        if (! $matchedConfig) {
            $matchedConfig = $templatesConfig['template01'] ?? [
                'name' => 'Small',
                'max_panels' => 9,
                'max_objects' => 9,
                'tipe' => 'kecil',
            ];
        }

        return [
            $matchedConfig['tipe'] ?? 'kecil',
            $canonicalKey,
            (int) ($matchedConfig['max_panels'] ?? 9),
            (int) ($matchedConfig['max_objects'] ?? 9),
        ];
    }

    /**
     * Menormalkan contentUrl karya menjadi path relatif storage sambil mencegah
     * signed URL `/api/karya/{id}/berkas` menimpa nilai kolom file yang sudah tersimpan.
     */
    private function normalisasiPathKarya(?string $contentUrl, ?string $existingFile = null): string
    {
        $raw = trim((string) $contentUrl);
        if ($raw === '') {
            return $existingFile ?: 'karya/default_artwork.jpg';
        }

        // Jangan pernah menimpa kolom `file` dengan signed URL `/api/karya/{id}/berkas?...`
        if (str_contains($raw, '/api/karya/') && str_contains($raw, '/berkas')) {
            return $existingFile ?: 'karya/default_artwork.jpg';
        }

        if (str_contains($raw, '/storage/')) {
            return ltrim(substr($raw, strpos($raw, '/storage/') + strlen('/storage/')), '/');
        }

        return $raw;
    }

    /**
     * Menyusun aturan validasi untuk pembuatan dan pembaruan metadata pameran standar.
     */
    private function rules(bool $wajib): array
    {
        $r = $wajib ? 'required' : 'sometimes';

        return [
            'judul' => [$r, 'string', 'max:255'],
            'banner' => [$r, 'file', 'image', 'mimes:jpeg,jpg,png,webp', 'max:2048'],
            'warna' => ['sometimes', 'nullable', 'string', 'max:7'],
            'tipe' => [$r, Rule::in(['kecil', 'sedang', 'besar', 'acara'])],
            'id_model' => [$r, 'integer', Rule::exists('model', 'id_model')->where('jenis', 'hall')],
        ];
    }
}