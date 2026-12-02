<?php

namespace Database\Seeders;

use App\Models\Model3D;
use Illuminate\Database\Seeder;

class ModelSeeder extends Seeder
{
    /**
     * Seed tabel model dengan template hall 3D (template01-template04 + hall kapasitas)
     * dan prefab objek 3D Unity (panel dinding, panel lantai, serta furnitur/aksen).
     */
    public function run(): void
    {
        $halls = [
            [
                'nama' => 'Small Gallery (Template 01)',
                'kapasitas' => '9',
                'file' => 'models/halls/template01.glb',
                'gambar' => 'models/halls/preview_template01.png',
            ],
            [
                'nama' => 'Medium Gallery (Template 02)',
                'kapasitas' => '14',
                'file' => 'models/halls/template02.glb',
                'gambar' => 'models/halls/preview_template02.png',
            ],
            [
                'nama' => 'Big Gallery (Template 03)',
                'kapasitas' => '21',
                'file' => 'models/halls/template03.glb',
                'gambar' => 'models/halls/preview_template03.png',
            ],
            [
                'nama' => 'Event Hall (Template 04)',
                'kapasitas' => '60',
                'file' => 'models/halls/template04.glb',
                'gambar' => 'models/halls/preview_template04.png',
            ],
            [
                'nama' => 'Hall Gallery Minimalist 6',
                'kapasitas' => '6',
                'file' => 'models/halls/hall_6.glb',
                'gambar' => 'models/halls/preview_hall_6.png',
            ],
            [
                'nama' => 'Hall Studio Modern 12',
                'kapasitas' => '12',
                'file' => 'models/halls/hall_12.glb',
                'gambar' => 'models/halls/preview_hall_12.png',
            ],
            [
                'nama' => 'Hall Contemporary Gallery 18',
                'kapasitas' => '18',
                'file' => 'models/halls/hall_18.glb',
                'gambar' => 'models/halls/preview_hall_18.png',
            ],
            [
                'nama' => 'Hall Pavilion 24',
                'kapasitas' => '24',
                'file' => 'models/halls/hall_24.glb',
                'gambar' => 'models/halls/preview_hall_24.png',
            ],
            [
                'nama' => 'Hall Atrium 30',
                'kapasitas' => '30',
                'file' => 'models/halls/hall_30.glb',
                'gambar' => 'models/halls/preview_hall_30.png',
            ],
            [
                'nama' => 'Grand Exhibition Hall 36',
                'kapasitas' => '36',
                'file' => 'models/halls/hall_36.glb',
                'gambar' => 'models/halls/preview_hall_36.png',
            ],
        ];

        foreach ($halls as $hall) {
            Model3D::updateOrCreate(
                ['nama' => $hall['nama']],
                [
                    'jenis' => 'hall',
                    'file' => $hall['file'],
                    'kapasitas' => $hall['kapasitas'],
                    'gambar' => $hall['gambar'],
                ]
            );
        }

        // Prefab objek 3D resmi sesuai prefabId pada Unity PlayScene / RoomLoader
        $prefabs = [
            'vpanel_02',    // Vertical Wall Panel (poster)
            'hpanel_02',    // Horizontal Wall Panel (video / landscape)
            'vpanel_01',    // Vertical Floor-Standing Panel
            'hpanel_01',    // Horizontal Floor-Standing Panel
            'plant_01',     // Floor Plant 01
            'plant_02',     // Floor Plant 02
            'bench_01',     // Gallery Bench 01
            'bench_02',     // Gallery Bench 02
            'sculpture_01', // Pedestal Sculpture 01
            'sculpture_02', // Pedestal Sculpture 02
            'sculpture_03', // Pedestal Sculpture 03
            'light_01',     // Accent Light 01
        ];

        foreach ($prefabs as $prefabId) {
            Model3D::updateOrCreate(
                ['nama' => $prefabId],
                [
                    'jenis' => 'objek',
                    'file' => "models/{$prefabId}.glb",
                    'kapasitas' => '1',
                    'gambar' => "models/{$prefabId}_preview.png",
                ]
            );
        }
    }
}
