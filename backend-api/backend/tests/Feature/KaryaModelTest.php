<?php

namespace Tests\Feature;

use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

class KaryaModelTest extends TestCase
{
    use DatabaseTransactions;

    private Pengguna $pengguna;

    private Kategori $kategori;

    protected function setUp(): void
    {
        parent::setUp();

        $this->assertSame(
            'ven_testing',
            DB::connection('mysql')->getDatabaseName(),
            'Test harus menggunakan database ven_testing.'
        );

        $this->pengguna = Pengguna::factory()->create(['status' => 'aktif']);
        $this->kategori = Kategori::firstOrCreate(['kategori' => 'Uji Model '.uniqid()]);
    }

    public function test_dapat_membuat_karya_baru(): void
    {
        $jumlahAwal = Karya::withTrashed()->count();

        $karya = Karya::create([
            'id_pengguna' => $this->pengguna->id_pengguna,
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Poster Karya Digital',
            'jenis' => 'poster',
            'deskripsi' => 'Deskripsi karya uji model.',
            'file' => 'karya/poster_uji.png',
        ]);

        $this->assertDatabaseHas('karya', [
            'id_karya' => $karya->id_karya,
            'judul' => 'Poster Karya Digital',
            'jenis' => 'poster',
        ]);
        $this->assertDatabaseCount('karya', $jumlahAwal + 1);
        $this->assertNotNull($karya->id_karya);
    }

    public function test_dapat_mengambil_karya_berdasarkan_id(): void
    {
        $karya = Karya::create([
            'id_pengguna' => $this->pengguna->id_pengguna,
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Karya 3D Arsitektur',
            'jenis' => 'poster',
            'deskripsi' => 'Detail karya uji find.',
            'file' => 'karya/find_uji.png',
        ]);

        $ditemukan = Karya::find($karya->id_karya);

        $this->assertNotNull($ditemukan);
        $this->assertEquals('Karya 3D Arsitektur', $ditemukan->judul);
        $this->assertEquals($karya->id_karya, $ditemukan->id_karya);
    }

    public function test_dapat_update_karya(): void
    {
        $karya = Karya::create([
            'id_pengguna' => $this->pengguna->id_pengguna,
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Judul Awal',
            'jenis' => 'poster',
            'deskripsi' => 'Deskripsi awal.',
            'file' => 'karya/update_uji.png',
        ]);

        $karya->update([
            'judul' => 'Judul Diperbarui',
            'deskripsi' => 'Deskripsi diperbarui.',
        ]);

        $this->assertDatabaseHas('karya', [
            'id_karya' => $karya->id_karya,
            'judul' => 'Judul Diperbarui',
            'deskripsi' => 'Deskripsi diperbarui.',
        ]);
    }

    public function test_dapat_delete_karya(): void
    {
        $karya = Karya::create([
            'id_pengguna' => $this->pengguna->id_pengguna,
            'id_kategori' => $this->kategori->id_kategori,
            'judul' => 'Karya Akan Dihapus',
            'jenis' => 'poster',
            'deskripsi' => 'Akan dihapus pada uji CRUD.',
            'file' => 'karya/delete_uji.png',
        ]);

        $idKarya = $karya->id_karya;

        // Soft delete (menjaga audit trail VEN) lalu forceDelete untuk menguji penghapusan permanen
        $karya->delete();
        $this->assertSoftDeleted('karya', ['id_karya' => $idKarya]);

        $karya->forceDelete();
        $this->assertDatabaseMissing('karya', ['id_karya' => $idKarya]);
    }
}
