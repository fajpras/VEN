<?php

namespace Tests\Feature;

use App\Models\Karya;
use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\URL;
use Tests\TestCase;

/**
 * Regresi: banjir request ke karya/{karya}/berkas dengan signature palsu harus
 * kena 429 (throttle di depan middleware `signed`), bukan selalu 403.
 */
class BerkasKaryaThrottleTest extends TestCase
{
    use DatabaseTransactions;

    public function test_signature_palsu_kena_throttle_bukan_selalu_403(): void
    {
        $pemilik = Pengguna::factory()->create(['status' => 'aktif']);
        $karya = Karya::forceCreate([
            'id_karya' => (string) \Illuminate\Support\Str::uuid(),
            'id_kategori' => \App\Models\Kategori::firstOrCreate(['kategori' => 'Throttle'])->id_kategori,
            'id_pengguna' => $pemilik->id_pengguna,
            'judul' => 'Karya Uji Throttle',
            'jenis' => 'poster',
            'deskripsi' => 'Uji',
            'file' => 'karya/uji.jpg',
        ]);

        $url = URL::to("/api/karya/{$karya->id_karya}/berkas?expires=1&signature=palsu");

        // Batas berkas-karya = 600/menit per IP; 601 request pertama masih 403 (signature palsu),
        // request ke-601 harus 429 karena bucket sudah penuh.
        $kode = [];
        for ($i = 0; $i < 601; $i++) {
            $kode[] = $this->getJson($url)->getStatusCode();
        }

        $this->assertSame(403, $kode[0], 'Request pertama dengan signature palsu harus 403.');
        $this->assertSame(429, end($kode), 'Setelah kuota habis, harus 429 bukan 403.');
        $this->assertContains(429, $kode);
    }
}
