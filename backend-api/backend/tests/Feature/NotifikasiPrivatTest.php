<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\FcmToken;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;
use App\Notifications\NotifikasiUndanganPrivat;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Tests\TestCase;

class NotifikasiPrivatTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
    }

    private function buatPameranDanRuanganPrivat(Pengguna $kreator): array
    {
        $model = Model3D::first() ?? Model3D::create(['nama' => 'Hall Notif', 'jenis' => 'hall', 'file' => 'template01', 'kapasitas' => 10, 'gambar' => 'model/template01.png']);
        $pameran = Pameran::create([
            'id_pengguna' => $kreator->id_pengguna,
            'id_model'    => $model->id_model,
            'judul'       => 'Pameran Notifikasi Privat',
            'deskripsi'   => 'Uji notifikasi',
            'banner'      => 'banner/notif.png',
            'tipe'        => 'kecil',
            'visibilitas' => 'publik',
        ]);

        $ruangan = Ruangan::firstOrCreate([
            'id_pameran' => $pameran->id_pameran,
            'jenis'      => 'privat',
        ]);

        return [$pameran, $ruangan];
    }

    public function test_siklus_notifikasi_pengajuan_disetujui_dibatalkan_dan_tandai_baca(): void
    {
        $kreator = Pengguna::factory()->create(['status' => 'aktif']);
        $pengunjung = Pengguna::factory()->create(['status' => 'aktif']);
        [$pameran] = $this->buatPameranDanRuanganPrivat($kreator);

        // 1. Pengunjung membuat pengajuan -> kreator menerima notifikasi pengajuan_dibuat
        $resBuat = $this->actingAs($pengunjung, 'sanctum')->postJson('/api/undangan', [
            'id_pameran'   => $pameran->id_pameran,
            'waktu'        => now()->addMinutes(5)->toIso8601String(),
            'durasi_menit' => 30,
            'catatan'      => 'Ingin diskusi karya secara privat',
        ]);
        $resBuat->assertCreated();
        $idUndangan = $resBuat->json('data.id_undangan');

        $notifKreator = $this->actingAs($kreator, 'sanctum')->getJson('/api/notifikasi');
        $notifKreator->assertOk()
            ->assertJsonPath('data.unread_count', 1)
            ->assertJsonPath('data.data.0.event', NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBUAT);

        $notifId = $notifKreator->json('data.data.0.id');

        // Pengunjung tidak boleh menandai notifikasi milik kreator
        $this->actingAs($pengunjung, 'sanctum')
            ->postJson("/api/notifikasi/{$notifId}/baca")
            ->assertNotFound();

        // Kreator menandai notifikasinya terbaca
        $this->actingAs($kreator, 'sanctum')
            ->postJson("/api/notifikasi/{$notifId}/baca")
            ->assertOk()
            ->assertJsonPath('data.unread_count', 0);

        // 2. Kreator menyetujui -> pengunjung menerima pengajuan_disetujui & kreator menerima undangan_diterima
        $this->actingAs($kreator, 'sanctum')->patchJson("/api/undangan/{$idUndangan}", [
            'status' => 'disetujui',
        ])->assertOk();

        $notifPengunjung = $this->actingAs($pengunjung, 'sanctum')->getJson('/api/notifikasi');
        $notifPengunjung->assertOk()
            ->assertJsonPath('data.unread_count', 1)
            ->assertJsonPath('data.data.0.event', NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DISETUJUI);

        // 3. Pengingat sesi via sesi-aktif (dalam H-15 menit) -> tidak ganda walau dipanggil 2x
        $this->actingAs($pengunjung, 'sanctum')->getJson('/api/undangan/sesi-aktif')->assertOk();
        $this->actingAs($pengunjung, 'sanctum')->getJson('/api/undangan/sesi-aktif')->assertOk();

        $reminderCount = $pengunjung->notifications()
            ->where('data', 'like', '%"event":"'.NotifikasiUndanganPrivat::EVENT_PENGINGAT_SESI.'"%')
            ->count();
        $this->assertSame(1, $reminderCount, 'Notifikasi pengingat sesi tidak boleh ganda (idempotent).');

        // 4. Pembatalan oleh pengunjung -> kreator menerima pengajuan_dibatalkan
        $this->actingAs($pengunjung, 'sanctum')->postJson("/api/undangan/{$idUndangan}/batal", [
            'alasan' => 'Ada jadwal mendadak',
        ])->assertOk();

        $this->actingAs($kreator, 'sanctum')
            ->postJson('/api/notifikasi/baca-semua')
            ->assertOk()
            ->assertJsonPath('data.unread_count', 0);
    }

    public function test_idempotency_mencegah_notifikasi_ganda(): void
    {
        $kreator = Pengguna::factory()->create(['status' => 'aktif']);
        $pengunjung = Pengguna::factory()->create(['status' => 'aktif']);
        [, $ruangan] = $this->buatPameranDanRuanganPrivat($kreator);

        $undangan = Undangan::forceCreate([
            'id_pengguna'  => $pengunjung->id_pengguna,
            'id_ruangan'   => $ruangan->id_ruangan,
            'waktu'        => now()->addHour(),
            'durasi_menit' => 30,
            'catatan'      => 'Uji idempotency',
            'status'       => 'diproses',
        ]);

        $pertama = NotifikasiUndanganPrivat::kirimSekali($kreator, NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBUAT, $undangan);
        $kedua = NotifikasiUndanganPrivat::kirimSekali($kreator, NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBUAT, $undangan);

        $this->assertTrue($pertama);
        $this->assertFalse($kedua);
        $this->assertSame(1, $kreator->notifications()->count());
    }

    public function test_token_fcm_disimpan_dan_otomatis_dihapus_saat_logout(): void
    {
        $user = Pengguna::factory()->create(['status' => 'aktif']);
        $token = $user->createToken('mobile')->plainTextToken;

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/fcm-token', [
                'token'    => 'fcm_device_token_1234567890_abcdef',
                'platform' => 'android',
            ])
            ->assertOk();

        $this->assertSame(1, FcmToken::where('id_pengguna', $user->id_pengguna)->count());

        // Logout otomatis menghapus token FCM pengguna agar tidak terima notif setelah keluar
        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/auth/keluar')
            ->assertOk();

        $this->assertSame(0, FcmToken::where('id_pengguna', $user->id_pengguna)->count());
    }
}
