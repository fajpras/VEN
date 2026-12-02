<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Kategori;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Mail;
use Tests\TestCase;

/**
 * Gate 2 regression tests for reproducible backend boundary & security bugs.
 */
class Gate2StabilizationRegressionTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
        Mail::fake();
    }

    protected function tearDown(): void
    {
        Carbon::setTestNow();
        parent::tearDown();
    }

    public function test_exhibitions_with_zero_panels_and_max_objects_must_fail_with_422(): void
    {
        Kategori::firstOrCreate(['kategori' => 'General']);
        $creator = Pengguna::factory()->create(['status' => 'aktif']);

        $zeroPanelItems = [];
        for ($i = 0; $i < 9; $i++) {
            $zeroPanelItems[] = [
                'prefabId' => 'Chair Modern',
                'surface' => 'floor',
                'x' => (float) $i,
                'y' => 0.0,
                'z' => 1.0,
            ];
        }

        $resCreate = $this->actingAs($creator, 'sanctum')->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Tanpa Panel',
            'items' => $zeroPanelItems,
        ]);

        $resCreate->assertStatus(422);
    }

    public function test_update_medium_exhibition_without_template_id_preserves_medium_capacity(): void
    {
        Kategori::firstOrCreate(['kategori' => 'General']);
        $creator = Pengguna::factory()->create(['status' => 'aktif']);

        $medItems = [];
        for ($i = 0; $i < 12; $i++) {
            $medItems[] = [
                'prefabId' => 'Artwork Panel',
                'surface' => 'wall',
                'x' => (float) $i,
                'y' => 1.5,
                'z' => 1.0,
            ];
        }

        $createRes = $this->actingAs($creator, 'sanctum')->postJson('/api/exhibitions', [
            'templateId' => 'template02',
            'title' => 'Pameran Medium Awal',
            'items' => $medItems,
        ])->assertOk();

        $idPameran = $createRes->json('data.id_pameran');
        $this->assertSame('sedang', $createRes->json('data.pameran.tipe'));

        $updateRes = $this->actingAs($creator, 'sanctum')->putJson('/api/exhibitions/'.$idPameran, [
            'title' => 'Pameran Medium Diperbarui Tanpa TemplateId',
            'items' => $medItems,
        ]);

        $updateRes->assertOk()
            ->assertJsonPath('data.pameran.tipe', 'sedang');
    }

    public function test_deactivated_exhibition_owner_hides_private_room_and_room_server_endpoints(): void
    {
        config([
            'services.livekit.url' => 'wss://livekit-reg.test',
            'services.livekit.key' => 'reg-key',
            'services.livekit.secret' => 'reg-secret',
            'services.edgegap.url' => 'https://api.edgegap.com',
            'services.edgegap.token' => 'test-key',
            'services.edgegap.app_name' => 'ven',
            'services.edgegap.app_version' => '1.0',
        ]);

        Http::fake([
            'https://api.edgegap.com/*' => Http::response(['data' => []], 200),
        ]);

        $owner = Pengguna::factory()->create([
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);
        $guest = Pengguna::factory()->create(['status' => 'aktif']);

        $model = Model3D::firstOrCreate(
            ['nama' => 'Hall Reg Deact'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );
        $pameran = Pameran::create([
            'id_pengguna' => $owner->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Reg Deact',
            'banner' => 'banner/deact.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);
        $ruanganPrivat = Ruangan::create(['id_pameran' => $pameran->id_pameran, 'jenis' => 'privat']);

        Carbon::setTestNow(Carbon::create(2026, 12, 3, 10, 0, 0, 'UTC'));
        $undangan = Undangan::forceCreate([
            'id_pengguna' => $guest->id_pengguna,
            'id_ruangan' => $ruanganPrivat->id_ruangan,
            'waktu' => Carbon::create(2026, 12, 3, 10, 10, 0, 'UTC'),
            'durasi_menit' => 30,
            'catatan' => 'Sesi sebelum owner nonaktif',
            'status' => 'disetujui',
            'kadaluarsa_pada' => Carbon::create(2026, 12, 3, 23, 59, 59, 'UTC'),
        ]);

        $ownerToken = $owner->createToken('mobile')->plainTextToken;
        $this->withHeader('Authorization', 'Bearer '.$ownerToken)
            ->putJson('/api/profil/status', ['status' => 'nonaktifkan', 'kata_sandi' => 'Rahasia123!'])
            ->assertOk();

        $sesiAktif = $this->actingAs($guest, 'sanctum')->getJson('/api/undangan/sesi-aktif')->assertOk()->json('data');
        $this->assertEmpty($sesiAktif);

        $this->actingAs($guest, 'sanctum')->postJson('/api/undangan/'.$undangan->id_undangan.'/masuk')->assertNotFound();
        $this->actingAs($guest, 'sanctum')->getJson('/api/ruangan/'.$ruanganPrivat->id_ruangan.'/voice')->assertNotFound();
        $this->actingAs($guest, 'sanctum')->getJson('/api/ruangan/'.$ruanganPrivat->id_ruangan.'/room-dto')->assertNotFound();
        $this->actingAs($guest, 'sanctum')->postJson('/api/room-server/ruangan-'.$ruanganPrivat->id_ruangan)->assertNotFound();
        $this->actingAs($guest, 'sanctum')->postJson('/api/ruangan/'.$ruanganPrivat->id_ruangan.'/server')->assertNotFound();
    }

    public function test_meeting_spanning_midnight_utc_remains_accessible_until_jendela_berakhir(): void
    {
        config([
            'services.livekit.url' => 'wss://livekit-tz.test',
            'services.livekit.key' => 'tz-key',
            'services.livekit.secret' => 'tz-secret',
        ]);

        $host = Pengguna::factory()->create(['status' => 'aktif']);
        $guest = Pengguna::factory()->create(['status' => 'aktif']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Hall Reg TZ'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );
        $pameran = Pameran::create([
            'id_pengguna' => $host->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Reg Midnight UTC',
            'banner' => 'banner/tz.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);

        Carbon::setTestNow(Carbon::create(2026, 12, 2, 10, 0, 0, 'UTC'));

        // 06:45+07:00 = 23:45 UTC on Dec 2, duration 60m -> ends 00:45 UTC on Dec 3
        $createRes = $this->actingAs($guest, 'sanctum')->postJson('/api/undangan', [
            'id_pameran' => $pameran->id_pameran,
            'waktu' => '2026-12-03T06:45:00+07:00',
            'durasi_menit' => 60,
            'catatan' => 'Rapat lintas tengah malam UTC',
        ])->assertCreated();

        $idUndangan = (int) $createRes->json('data.id_undangan');
        $idRuangan = (int) $createRes->json('data.id_ruangan');

        $this->actingAs($host, 'sanctum')->patchJson('/api/undangan/'.$idUndangan, ['status' => 'disetujui'])->assertOk();

        // 20 minutes into the 60-minute meeting (00:05 UTC Dec 3)
        Carbon::setTestNow(Carbon::create(2026, 12, 3, 0, 5, 0, 'UTC'));

        $this->actingAs($guest, 'sanctum')
            ->getJson('/api/undangan/'.$idUndangan.'/status')
            ->assertOk()
            ->assertJsonPath('data.bisa_masuk', true)
            ->assertJsonPath('data.sudah_kadaluarsa', false);

        $this->actingAs($guest, 'sanctum')
            ->postJson('/api/undangan/'.$idUndangan.'/masuk')
            ->assertOk();

        $this->actingAs($guest, 'sanctum')
            ->getJson('/api/ruangan/'.$idRuangan.'/voice')
            ->assertOk();
    }
}
