<?php

namespace Database\Seeders;

use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Model3D;
use App\Models\Objek;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\PosisiObjek;
use App\Models\Ruangan;
use Carbon\Carbon;
use Database\Seeders\Concerns\GeneratesSeedAssets;
use Illuminate\Database\Seeder;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use RuntimeException;

class DummyKaryaPameranSeeder extends Seeder
{
    use GeneratesSeedAssets;

    public function run(): void
    {
        $original = DB::getDefaultConnection();
        if (config()->has('database.connections.mysql_dba')) {
            DB::setDefaultConnection('mysql_dba');
        }

        try {
            $this->seedAll();
        } finally {
            DB::setDefaultConnection($original);
        }
    }

    private function seedAll(): void
    {
        $this->resetAssetCounters();

        // 1. Pastikan kategori resmi (14 kategori) & model hall/objek 3D tersedia
        $this->call([
            KategoriSeeder::class,
            ModelSeeder::class,
        ]);

        $dataset = require database_path('seeders/data/dummy-karya-pameran.php');

        /** @var Collection<string, int> $kategoriMap */
        $kategoriMap = Kategori::query()->pluck('id_kategori', 'kategori');

        /** @var Collection<string, Model3D> $hallMap */
        $hallMap = Model3D::query()->where('jenis', 'hall')->get()->keyBy('nama');
        $fallbackHall = $hallMap->get('Small Gallery (Template 01)')
            ?? $hallMap->first()
            ?? Model3D::firstOrCreate(
                ['nama' => 'Small Gallery (Template 01)'],
                [
                    'jenis' => 'hall',
                    'file' => 'models/halls/template01.glb',
                    'kapasitas' => '9',
                    'gambar' => 'models/halls/preview_template01.png',
                ]
            );

        /** @var Collection<string, Model3D> $objekModelMap */
        $objekModelMap = Model3D::query()->where('jenis', 'objek')->get()->keyBy('nama');

        // 2. Seed 12 akun demo + bobot minat kategori
        $kreatorMap = $this->seedKreator($dataset['kreator'], $kategoriMap);

        // 3. Seed 12 pameran tematik aktif + banner PNG + Ruangan umum
        $pameranMap = $this->seedPameran($dataset['pameran'], $kreatorMap, $hallMap, $fallbackHall);

        // 4. Seed 100 karya lintas 14 kategori (poster PNG + video MP4 bersih di storage/app/public/karya/)
        $stats = $this->seedKarya($dataset['karya'], $kategoriMap, $kreatorMap, $pameranMap);

        // 5. Seed tata letak 3D presisi (Objek + PosisiObjek) & tautkan setiap Karya ke panel dindingnya
        $layoutStats = $this->seedExhibition3DLayouts($pameranMap, $objekModelMap);

        $assetCounters = $this->getAssetCounters();
        $pameranAktif = collect($pameranMap)->filter(fn (Pameran $p) => $p->deleted_at === null)->count();

        $this->command?->info(sprintf(
            'DummyKaryaPameranSeeder selesai: %d akun demo, %d pameran aktif, %d karya (%d poster, %d video), tata letak 3D (%d panel terhubung karya, %d furnitur), aset (%d dibuat, %d dipakai ulang).',
            count($kreatorMap),
            $pameranAktif,
            $stats['total'],
            $stats['poster'],
            $stats['video'],
            $layoutStats['panels'],
            $layoutStats['furniture'],
            $assetCounters['generated'],
            $assetCounters['reused'],
        ));
    }

    /**
     * @param  list<array<string, mixed>>  $kreatorList
     * @param  Collection<string, int>  $kategoriMap
     * @return array<string, Pengguna>
     */
    private function seedKreator(array $kreatorList, Collection $kategoriMap): array
    {
        $result = [];

        foreach ($kreatorList as $item) {
            $password = (string) ($item['password'] ?? 'Password123!');
            $status = (string) ($item['status'] ?? 'aktif');

            $pengguna = Pengguna::withTrashed()->firstWhere('email', $item['email']);

            if ($pengguna) {
                $pengguna->fill([
                    'nama' => $item['nama'],
                    'nama_panggilan' => $item['nama_panggilan'],
                    'kata_sandi' => Hash::make($password),
                    'deskripsi' => $item['deskripsi'],
                    'role' => 'pengguna',
                    'status' => $status,
                    'onboarding_selesai' => true,
                ]);
                if ($pengguna->trashed()) {
                    $pengguna->deleted_at = null;
                }
                $pengguna->save();
            } else {
                $pengguna = Pengguna::create([
                    'email' => $item['email'],
                    'nama' => $item['nama'],
                    'nama_panggilan' => $item['nama_panggilan'],
                    'kata_sandi' => Hash::make($password),
                    'deskripsi' => $item['deskripsi'],
                    'role' => 'pengguna',
                    'status' => $status,
                    'onboarding_selesai' => true,
                ]);
            }

            $pivotData = [];
            foreach ($item['minat'] ?? [] as $namaKategori => $bobot) {
                if (isset($kategoriMap[$namaKategori])) {
                    $pivotData[$kategoriMap[$namaKategori]] = ['bobot' => $bobot];
                }
            }
            if (! empty($pivotData)) {
                $pengguna->kategori()->syncWithoutDetaching($pivotData);
            }

            $result[$item['email']] = $pengguna;
        }

        return $result;
    }

    /**
     * @param  list<array<string, mixed>>  $pameranList
     * @param  array<string, Pengguna>  $kreatorMap
     * @param  Collection<string, Model3D>  $hallMap
     * @return array<string, Pameran>
     */
    private function seedPameran(
        array $pameranList,
        array $kreatorMap,
        Collection $hallMap,
        Model3D $fallbackHall,
    ): array {
        $result = [];

        foreach ($pameranList as $item) {
            $kreator = $kreatorMap[$item['kreator']]
                ?? throw new RuntimeException("Kreator pameran tidak ditemukan: {$item['kreator']}");

            $hall = $hallMap->get($item['hall'] ?? '') ?? $fallbackHall;
            $bannerPath = $this->ensureBannerPng($item['judul'], $item['warna'], $item['tipe']);

            $createdAt = Carbon::now()->subDays((int) ($item['days_ago'] ?? 1));
            $deletedAt = isset($item['deleted_days_ago'])
                ? Carbon::now()->subDays((int) $item['deleted_days_ago'])
                : null;

            $pameran = Pameran::withTrashed()->firstWhere('judul', $item['judul']) ?? new Pameran();
            $pameran->forceFill([
                'judul' => $item['judul'],
                'id_pengguna' => $kreator->id_pengguna,
                'id_model' => $hall->id_model,
                'warna' => $item['warna'],
                'banner' => $bannerPath,
                'tipe' => $item['tipe'],
                'created_at' => $createdAt,
                'updated_at' => $createdAt,
                'deleted_at' => $deletedAt,
            ])->save();

            Ruangan::firstOrCreate([
                'id_pameran' => $pameran->id_pameran,
                'jenis' => 'umum',
            ]);

            $result[$item['judul']] = $pameran;
        }

        return $result;
    }

    /**
     * @param  list<array<string, mixed>>  $karyaList
     * @param  Collection<string, int>  $kategoriMap
     * @param  array<string, Pengguna>  $kreatorMap
     * @param  array<string, Pameran>  $pameranMap
     * @return array{total: int, poster: int, video: int, arsip: int}
     */
    private function seedKarya(
        array $karyaList,
        Collection $kategoriMap,
        array $kreatorMap,
        array $pameranMap,
    ): array {
        $stats = ['total' => 0, 'poster' => 0, 'video' => 0, 'arsip' => 0];
        $videoIndex = 0;

        foreach ($karyaList as $item) {
            $kategoriId = $kategoriMap[$item['kategori']]
                ?? throw new RuntimeException("Kategori tidak ditemukan: {$item['kategori']}");
            $kreator = $kreatorMap[$item['kreator']]
                ?? throw new RuntimeException("Kreator karya tidak ditemukan: {$item['kreator']}");

            $pameranJudul = $item['pameran'] ?? null;
            $pameranId = $pameranJudul !== null && isset($pameranMap[$pameranJudul])
                ? $pameranMap[$pameranJudul]->id_pameran
                : null;

            $jenis = $item['jenis'];
            if ($jenis === 'video') {
                $filePath = $this->ensureVideoMp4($item['judul'], $videoIndex, $item['kategori']);
                $videoIndex++;
                $stats['video']++;
            } else {
                $filePath = $this->ensurePosterPng(
                    judul: $item['judul'],
                    kategori: $item['kategori'],
                    subtitle: $item['subtitle'] ?? '',
                    creatorName: $kreator->nama,
                );
                $stats['poster']++;
            }

            $deskripsi = trim($item['subtitle'])."\n\n".trim($item['narasi']);
            $createdAt = Carbon::now()->subDays((int) ($item['days_ago'] ?? 0));
            $deletedAt = isset($item['deleted_days_ago'])
                ? Carbon::now()->subDays((int) $item['deleted_days_ago'])
                : null;

            if ($deletedAt !== null) {
                $stats['arsip']++;
            }

            $karya = Karya::withTrashed()->firstWhere('judul', $item['judul']) ?? new Karya();
            $karya->forceFill([
                'judul' => $item['judul'],
                'id_kategori' => $kategoriId,
                'id_pengguna' => $kreator->id_pengguna,
                'id_pameran' => $pameranId,
                'jenis' => $jenis,
                'deskripsi' => $deskripsi,
                'file' => $filePath,
                'created_at' => $createdAt,
                'updated_at' => $createdAt,
                'deleted_at' => $deletedAt,
            ])->save();

            $stats['total']++;
        }

        return $stats;
    }

    /**
     * Pasang seluruh karya pada panel dinding 3D presisi (Objek + PosisiObjek)
     * sesuai dimensi template (Small template01, Medium template02, Big template03)
     * dan tambahkan furnitur lantai di sudut ruangan dalam batas kapasitas.
     *
     * @param  array<string, Pameran>  $pameranMap
     * @param  Collection<string, Model3D>  $objekModelMap
     * @return array{panels: int, furniture: int}
     */
    private function seedExhibition3DLayouts(array $pameranMap, Collection $objekModelMap): array
    {
        $totalPanels = 0;
        $totalFurniture = 0;

        foreach ($pameranMap as $pameran) {
            if ($pameran->deleted_at !== null) {
                continue;
            }

            // Idempoten: bersihkan objek & posisi lama milik pameran ini sebelum menyusun ulang
            $oldObjekIds = Objek::where('id_pameran', $pameran->id_pameran)->pluck('id_objek');
            $oldPosisiIds = Objek::where('id_pameran', $pameran->id_pameran)->pluck('id_posisi')->filter();

            if ($oldObjekIds->isNotEmpty()) {
                Karya::withTrashed()->whereIn('id_objek', $oldObjekIds)->update(['id_objek' => null]);
                Objek::whereIn('id_objek', $oldObjekIds)->delete();
            }
            if ($oldPosisiIds->isNotEmpty()) {
                PosisiObjek::whereIn('id_posisi', $oldPosisiIds)->delete();
            }

            $blueprint = $this->layoutBlueprintForTipe($pameran->tipe);
            $wallSlots = $blueprint['panels'];
            $furnitureSlots = $blueprint['furniture'];

            $artworks = Karya::where('id_pameran', $pameran->id_pameran)
                ->orderBy('created_at', 'desc')
                ->get();

            foreach ($artworks as $idx => $karya) {
                if (! isset($wallSlots[$idx])) {
                    break;
                }
                $slot = $wallSlots[$idx];

                // Gunakan hpanel_02 untuk video (horizontal) & vpanel_02 untuk poster (vertikal)
                $prefabId = $karya->jenis === 'video' ? 'hpanel_02' : 'vpanel_02';
                $model = $this->resolveObjekModel($objekModelMap, $prefabId);

                $posisi = PosisiObjek::create([
                    'posisi_x' => (float) $slot['x'],
                    'posisi_y' => (float) $slot['y'],
                    'posisi_z' => (float) $slot['z'],
                    'rotasi_z' => (float) $slot['rotY'],
                ]);

                $objek = Objek::create([
                    'id_pameran' => $pameran->id_pameran,
                    'id_model' => $model->id_model,
                    'jenis' => 'panel',
                    'id_posisi' => $posisi->id_posisi,
                ]);

                $karya->id_objek = $objek->id_objek;
                $karya->save();
                $totalPanels++;
            }

            foreach ($furnitureSlots as $furn) {
                $model = $this->resolveObjekModel($objekModelMap, $furn['prefabId']);

                $posisi = PosisiObjek::create([
                    'posisi_x' => (float) $furn['x'],
                    'posisi_y' => (float) $furn['y'],
                    'posisi_z' => (float) $furn['z'],
                    'rotasi_z' => (float) $furn['rotY'],
                ]);

                Objek::create([
                    'id_pameran' => $pameran->id_pameran,
                    'id_model' => $model->id_model,
                    'jenis' => 'aset',
                    'id_posisi' => $posisi->id_posisi,
                ]);
                $totalFurniture++;
            }
        }

        return ['panels' => $totalPanels, 'furniture' => $totalFurniture];
    }

    /**
     * Rumus koordinat panel dinding 3D presisi (eye-level y=1.75m, menempel rata di dinding,
     * rotY menghadap ke dalam 0/90/180/270, jarak 2.2-2.5m, area spawn tengah bebas hambatan).
     *
     * @return array{
     *     panels: list<array{x: float, y: float, z: float, rotY: float}>,
     *     furniture: list<array{prefabId: string, x: float, y: float, z: float, rotY: float}>
     * }
     */
    private function layoutBlueprintForTipe(string $tipe): array
    {
        return match (strtolower($tipe)) {
            // Template Medium (template02, maks 14 panel, maks 14 objek) — dinding ±6.45m, jarak 2.4m
            'sedang' => [
                'panels' => [
                    // Dinding Utara (z = 6.45, rotY = 180)
                    ['x' => -3.6, 'y' => 1.75, 'z' => 6.45, 'rotY' => 180.0],
                    ['x' => -1.2, 'y' => 1.75, 'z' => 6.45, 'rotY' => 180.0],
                    ['x' => 1.2,  'y' => 1.75, 'z' => 6.45, 'rotY' => 180.0],
                    ['x' => 3.6,  'y' => 1.75, 'z' => 6.45, 'rotY' => 180.0],
                    // Dinding Timur (x = 6.45, rotY = 270)
                    ['x' => 6.45, 'y' => 1.75, 'z' => 2.4,  'rotY' => 270.0],
                    ['x' => 6.45, 'y' => 1.75, 'z' => -0.2, 'rotY' => 270.0],
                    // Dinding Barat (x = -6.45, rotY = 90)
                    ['x' => -6.45, 'y' => 1.75, 'z' => 2.4,  'rotY' => 90.0],
                    ['x' => -6.45, 'y' => 1.75, 'z' => -0.2, 'rotY' => 90.0],
                    // Cadangan hingga 14 panel
                    ['x' => 6.45,  'y' => 1.75, 'z' => -2.8, 'rotY' => 270.0],
                    ['x' => -6.45, 'y' => 1.75, 'z' => -2.8, 'rotY' => 90.0],
                    ['x' => -2.4,  'y' => 1.75, 'z' => -6.45, 'rotY' => 0.0],
                    ['x' => 2.4,   'y' => 1.75, 'z' => -6.45, 'rotY' => 0.0],
                ],
                'furniture' => [
                    ['prefabId' => 'plant_01',     'x' => -5.2, 'y' => 0.0, 'z' => 5.2,  'rotY' => 0.0],
                    ['prefabId' => 'plant_02',     'x' => 5.2,  'y' => 0.0, 'z' => 5.2,  'rotY' => 180.0],
                    ['prefabId' => 'plant_02',     'x' => -5.2, 'y' => 0.0, 'z' => -5.2, 'rotY' => 90.0],
                    ['prefabId' => 'plant_01',     'x' => 5.2,  'y' => 0.0, 'z' => -5.2, 'rotY' => 270.0],
                    ['prefabId' => 'bench_01',     'x' => -3.0, 'y' => 0.0, 'z' => 0.8,  'rotY' => 90.0],
                    ['prefabId' => 'sculpture_01', 'x' => 3.0,  'y' => 0.0, 'z' => 0.8,  'rotY' => 270.0],
                ],
            ],

            // Template Big (template03, maks 21 panel, maks 21 objek) — dinding ±7.95m, jarak 2.4m
            'besar' => [
                'panels' => [
                    // Dinding Utara (z = 7.95, rotY = 180)
                    ['x' => -4.8, 'y' => 1.75, 'z' => 7.95, 'rotY' => 180.0],
                    ['x' => -2.4, 'y' => 1.75, 'z' => 7.95, 'rotY' => 180.0],
                    ['x' => 0.0,  'y' => 1.75, 'z' => 7.95, 'rotY' => 180.0],
                    ['x' => 2.4,  'y' => 1.75, 'z' => 7.95, 'rotY' => 180.0],
                    ['x' => 4.8,  'y' => 1.75, 'z' => 7.95, 'rotY' => 180.0],
                    // Dinding Timur (x = 7.95, rotY = 270)
                    ['x' => 7.95, 'y' => 1.75, 'z' => 3.6,  'rotY' => 270.0],
                    ['x' => 7.95, 'y' => 1.75, 'z' => 1.2,  'rotY' => 270.0],
                    ['x' => 7.95, 'y' => 1.75, 'z' => -1.2, 'rotY' => 270.0],
                    // Dinding Barat (x = -7.95, rotY = 90)
                    ['x' => -7.95, 'y' => 1.75, 'z' => 3.6,  'rotY' => 90.0],
                    ['x' => -7.95, 'y' => 1.75, 'z' => 1.2,  'rotY' => 90.0],
                    ['x' => -7.95, 'y' => 1.75, 'z' => -1.2, 'rotY' => 90.0],
                    // Cadangan hingga 21 panel
                    ['x' => 7.95,  'y' => 1.75, 'z' => -3.6,  'rotY' => 270.0],
                    ['x' => -7.95, 'y' => 1.75, 'z' => -3.6,  'rotY' => 90.0],
                    ['x' => -4.8,  'y' => 1.75, 'z' => -7.95, 'rotY' => 0.0],
                    ['x' => -2.4,  'y' => 1.75, 'z' => -7.95, 'rotY' => 0.0],
                    ['x' => 2.4,   'y' => 1.75, 'z' => -7.95, 'rotY' => 0.0],
                    ['x' => 4.8,   'y' => 1.75, 'z' => -7.95, 'rotY' => 0.0],
                ],
                'furniture' => [
                    ['prefabId' => 'plant_01',     'x' => -6.6, 'y' => 0.0, 'z' => 6.6,  'rotY' => 0.0],
                    ['prefabId' => 'plant_02',     'x' => 6.6,  'y' => 0.0, 'z' => 6.6,  'rotY' => 180.0],
                    ['prefabId' => 'plant_02',     'x' => -6.6, 'y' => 0.0, 'z' => -6.6, 'rotY' => 90.0],
                    ['prefabId' => 'plant_01',     'x' => 6.6,  'y' => 0.0, 'z' => -6.6, 'rotY' => 270.0],
                    ['prefabId' => 'bench_01',     'x' => -3.6, 'y' => 0.0, 'z' => -1.5, 'rotY' => 90.0],
                    ['prefabId' => 'bench_02',     'x' => 3.6,  'y' => 0.0, 'z' => -1.5, 'rotY' => 270.0],
                    ['prefabId' => 'sculpture_01', 'x' => -3.6, 'y' => 0.0, 'z' => 3.8,  'rotY' => 180.0],
                    ['prefabId' => 'sculpture_03', 'x' => 3.6,  'y' => 0.0, 'z' => 3.8,  'rotY' => 180.0],
                ],
            ],

            // Template Small (template01, maks 9 panel, maks 9 objek) — dinding ±4.95m (sesuai demo_plan_ven.md)
            default => [
                'panels' => [
                    // Dinding Utara (z = 4.95, rotY = 180): 3 panel
                    ['x' => -2.5, 'y' => 1.75, 'z' => 4.95, 'rotY' => 180.0],
                    ['x' => 0.0,  'y' => 1.75, 'z' => 4.95, 'rotY' => 180.0],
                    ['x' => 2.5,  'y' => 1.75, 'z' => 4.95, 'rotY' => 180.0],
                    // Dinding Timur (x = 4.95, rotY = 270): 2 panel
                    ['x' => 4.95, 'y' => 1.75, 'z' => 1.0,  'rotY' => 270.0],
                    ['x' => 4.95, 'y' => 1.75, 'z' => -2.0, 'rotY' => 270.0],
                    // Dinding Barat (x = -4.95, rotY = 90): 2 panel
                    ['x' => -4.95, 'y' => 1.75, 'z' => 1.0,  'rotY' => 90.0],
                    ['x' => -4.95, 'y' => 1.75, 'z' => -2.0, 'rotY' => 90.0],
                    // Cadangan dinding Selatan (z = -4.95, rotY = 0)
                    ['x' => -2.5, 'y' => 1.75, 'z' => -4.95, 'rotY' => 0.0],
                    ['x' => 2.5,  'y' => 1.75, 'z' => -4.95, 'rotY' => 0.0],
                ],
                'furniture' => [
                    ['prefabId' => 'plant_01',     'x' => -3.8, 'y' => 0.0, 'z' => 3.8,  'rotY' => 0.0],
                    ['prefabId' => 'plant_02',     'x' => 3.8,  'y' => 0.0, 'z' => 3.8,  'rotY' => 180.0],
                    ['prefabId' => 'bench_01',     'x' => -3.8, 'y' => 0.0, 'z' => -3.8, 'rotY' => 90.0],
                    ['prefabId' => 'sculpture_01', 'x' => 3.8,  'y' => 0.0, 'z' => -3.8, 'rotY' => 270.0],
                ],
            ],
        };
    }

    /**
     * @param  Collection<string, Model3D>  $objekModelMap
     */
    private function resolveObjekModel(Collection &$objekModelMap, string $prefabId): Model3D
    {
        if ($objekModelMap->has($prefabId)) {
            return $objekModelMap->get($prefabId);
        }

        $model = Model3D::firstOrCreate(
            ['nama' => $prefabId],
            [
                'jenis' => 'objek',
                'file' => "models/{$prefabId}.glb",
                'kapasitas' => '1',
                'gambar' => "models/{$prefabId}_preview.png",
            ]
        );
        $objekModelMap->put($prefabId, $model);

        return $model;
    }
}
