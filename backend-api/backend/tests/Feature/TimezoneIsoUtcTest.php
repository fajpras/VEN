<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;
use App\Notifications\NotifikasiUndanganPrivat;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Carbon;
use Tests\TestCase;

class TimezoneIsoUtcTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
    }

    protected function tearDown(): void
    {
        Carbon::setTestNow();
        parent::tearDown();
    }

    public function test_pengajuan_dengan_offset_wib_disimpan_dan_dikembalikan_sebagai_iso8601_utc_tanpa_wib(): void
    {
        Carbon::setTestNow(Carbon::create(2026, 12, 2, 1, 0, 0, 'UTC'));

        $host = Pengguna::factory()->create(['status' => 'aktif']);
        $tamu = Pengguna::factory()->create(['status' => 'aktif']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Hall Tz Test'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );
        $pameran = Pameran::create([
            'id_pengguna' => $host->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Tz Test',
            'banner' => 'banner/tz.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);

        // Tamu mengajukan pukul 14:30 WIB (+07:00) -> harus menjadi 07:30:00+00:00 (UTC)
        $res = $this->actingAs($tamu, 'sanctum')->postJson('/api/undangan', [
            'id_pameran' => $pameran->id_pameran,
            'waktu' => '2026-12-03T14:30:00+07:00',
            'durasi_menit' => 45,
            'catatan' => 'Jadwal pukul 14:30 waktu lokal +07:00',
        ]);

        $res->assertCreated();
        $idUndangan = $res->json('data.id_undangan');

        $undangan = Undangan::findOrFail($idUndangan);
        $this->assertSame('2026-12-03 07:30:00', $undangan->waktu->copy()->utc()->format('Y-m-d H:i:s'));

        // Setujui undangan -> cek notifikasi & riwayat & status tanpa WIB/tautan/deep_link
        $this->actingAs($host, 'sanctum')->patchJson("/api/undangan/{$idUndangan}", [
            'status' => 'disetujui',
        ])->assertOk();

        $statusRes = $this->actingAs($tamu, 'sanctum')->getJson("/api/undangan/{$idUndangan}/status")->assertOk();
        $statusData = $statusRes->json('data');
        $this->assertSame('2026-12-03T07:30:00+00:00', $statusData['waktu_iso']);
        $this->assertSame('2026-12-03T07:15:00+00:00', $statusData['jendela_mulai']);
        $this->assertSame('2026-12-03T08:15:00+00:00', $statusData['jendela_berakhir']);
        $this->assertArrayNotHasKey('tautan', $statusData);
        $this->assertArrayNotHasKey('deep_link', $statusData);

        $riwayatRes = $this->actingAs($tamu, 'sanctum')->getJson('/api/undangan/riwayat')->assertOk();
        $riwayatItem = $riwayatRes->json('data.data.0');
        $this->assertSame('2026-12-03T07:30:00+00:00', $riwayatItem['waktu_iso']);
        $this->assertArrayNotHasKey('waktu_wib', $riwayatItem);

        $notifRes = $this->actingAs($host, 'sanctum')->getJson('/api/notifikasi')->assertOk();
        $notifItem = $notifRes->json('data.data.0');
        $this->assertSame('2026-12-03T07:30:00+00:00', $notifItem['waktu_iso']);
        $this->assertStringNotContainsString('WIB', (string) $notifItem['pesan']);
        $this->assertStringNotContainsString('WIB', (string) $notifItem['dibuat_pada']);
        $this->assertArrayNotHasKey('waktu_wib', $notifItem);
        $this->assertArrayNotHasKey('deep_link', $notifItem);
    }

    public function test_penjaga_akses_ruangan_pakai_durasi_menit_dan_tolak_admin_non_peserta(): void
    {
        $host = Pengguna::factory()->create(['status' => 'aktif']);
        $tamu = Pengguna::factory()->create(['status' => 'aktif']);
        $admin = Pengguna::factory()->create(['role' => 'admin', 'status' => 'aktif']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Hall Guard Test'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );
        $pameran = Pameran::create([
            'id_pengguna' => $host->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Guard Test',
            'banner' => 'banner/guard.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);
        $ruangan = Ruangan::create(['id_pameran' => $pameran->id_pameran, 'jenis' => 'privat']);

        $jadwal = Carbon::create(2026, 12, 3, 10, 0, 0, 'UTC');
        Undangan::forceCreate([
            'id_pengguna' => $tamu->id_pengguna,
            'id_ruangan' => $ruangan->id_ruangan,
            'waktu' => $jadwal,
            'durasi_menit' => 45,
            'catatan' => 'Sesi 45 menit',
            'status' => 'disetujui',
            'kadaluarsa_pada' => $jadwal->copy()->endOfDay(),
        ]);

        // 25 menit setelah jadwal mulai -> masih dalam durasi 45 menit!
        Carbon::setTestNow($jadwal->copy()->addMinutes(25));

        config([
            'services.edgegap.url' => 'https://api.edgegap.com',
            'services.edgegap.token' => 'test-key',
            'services.edgegap.app_name' => 'ven',
            'services.edgegap.app_version' => '1.0',
        ]);

        \Illuminate\Support\Facades\Http::fake([
            'https://api.edgegap.com/v1/deployments' => \Illuminate\Support\Facades\Http::response(['data' => []], 200),
            'https://api.edgegap.com/v1/deploy' => \Illuminate\Support\Facades\Http::response(['request_id' => 'req_guard_1'], 200),
            'https://api.edgegap.com/v1/status/req_guard_1' => \Illuminate\Support\Facades\Http::response([
                'request_id' => 'req_guard_1',
                'current_status' => 'Status.READY',
                'ready' => true,
                'fqdn' => 'guard.edgegap.net',
                'public_ip' => '1.2.3.4',
                'ports' => ['gameport' => ['external' => 7777]],
            ], 200),
        ]);

        // Admin non-peserta ditolak 403
        $this->actingAs($admin, 'sanctum')
            ->postJson('/api/room-server/ruangan-'.$ruangan->id_ruangan)
            ->assertForbidden();

        // Peserta dalam jendela durasi_menit (25/45 menit) diizinkan
        $this->actingAs($tamu, 'sanctum')
            ->postJson('/api/room-server/ruangan-'.$ruangan->id_ruangan)
            ->assertOk();
    }
}
