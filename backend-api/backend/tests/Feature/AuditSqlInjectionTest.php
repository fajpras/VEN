<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Facades\DB;
use Tests\TestCase;

class AuditSqlInjectionTest extends TestCase
{
    use DatabaseTransactions;

    public function test_simulasi_query_rentan_berhasil_dibypass_payload_sqli(): void
    {
        $pemilik = Pengguna::factory()->create(['status' => 'aktif']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Template SQLi Audit'],
            ['jenis' => 'hall', 'file' => 'models/hall.glb', 'kapasitas' => '1', 'gambar' => 'models/hall.png']
        );

        Pameran::create([
            'id_pengguna' => $pemilik->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Rahasia Internal',
            'banner' => 'pameran/banner/sqli.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
            'visibilitas' => 'publik',
        ]);

        $payload = "' OR '1'='1";

        // Contoh query rentan (string concatenation tanpa parameter binding)
        $hasilRentan = DB::select("SELECT id_pameran, judul FROM pameran WHERE judul LIKE '%{$payload}%'");

        $this->assertNotEmpty(
            $hasilRentan,
            'Query string concatenation tanpa binding rentan dibypass oleh payload SQLi.'
        );
    }

    public function test_retest_endpoint_pencarian_dan_login_aman_dengan_parameterized_query(): void
    {
        $this->withoutMiddleware(PilihKoneksi::class);

        $pengguna = Pengguna::factory()->create(['status' => 'aktif']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Template SQLi Audit'],
            ['jenis' => 'hall', 'file' => 'models/hall.glb', 'kapasitas' => '1', 'gambar' => 'models/hall.png']
        );

        Pameran::create([
            'id_pengguna' => $pengguna->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Valid Uji',
            'banner' => 'pameran/banner/valid.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
            'visibilitas' => 'publik',
        ]);

        $payload = "' OR '1'='1";

        DB::flushQueryLog();
        DB::enableQueryLog();

        // Retest endpoint pencarian dengan payload SQLi yang sama
        $searchRes = $this->actingAs($pengguna, 'sanctum')
            ->getJson('/api/pencarian?q='.urlencode($payload));

        $queries = DB::getQueryLog();
        DB::disableQueryLog();

        $searchRes->assertOk()
            ->assertJsonPath('data.karya', [])
            ->assertJsonPath('data.pameran', [])
            ->assertJsonPath('data.pengguna', []);

        // Pastikan seluruh query LIKE memakai placeholder ? (parameterized binding), bukan interpolasi payload
        $queryPameran = collect($queries)->first(
            fn (array $q): bool => str_contains(strtolower($q['query']), 'from `pameran`')
                && str_contains(strtolower($q['query']), 'like ?')
        );
        $this->assertNotNull($queryPameran, 'Query pencarian pameran harus menggunakan placeholder binding (?).');
        $this->assertStringNotContainsString($payload, $queryPameran['query']);

        // Retest endpoint login dengan payload SQLi yang sama -> tetap ditolak 401
        $this->postJson('/api/auth/masuk', [
            'identitas' => $payload,
            'kata_sandi' => 'asal-saja',
        ])->assertStatus(401);
    }
}
