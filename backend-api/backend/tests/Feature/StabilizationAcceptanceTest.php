<?php

namespace Tests\Feature;

use App\Http\Middleware\PilihKoneksi;
use App\Models\FcmToken;
use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Model3D;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\Undangan;
use App\Notifications\NotifikasiUndanganPrivat;
use App\Services\Ai\LayananAsistenVen;
use Illuminate\Foundation\Testing\DatabaseTransactions;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\URL;
use Laravel\Sanctum\PersonalAccessToken;
use Tests\TestCase;

class StabilizationAcceptanceTest extends TestCase
{
    use DatabaseTransactions;

    protected function tearDown(): void
    {
        Carbon::setTestNow();
        DB::setDefaultConnection('mysql');
        parent::tearDown();
    }

    public function test_r1_auth_refresh_extends_session_and_preserves_single_session_login_contract(): void
    {
        $userA = Pengguna::create([
            'nama' => 'Acceptance User A',
            'nama_panggilan' => 'acc_a_'.random_int(1000, 9999),
            'email' => 'acc_a_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);

        $userB = Pengguna::create([
            'nama' => 'Acceptance User B',
            'nama_panggilan' => 'acc_b_'.random_int(1000, 9999),
            'email' => 'acc_b_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);

        // Device 1 login for User A and User B
        $tokenA1 = $this->postJson('/api/auth/masuk', [
            'identitas' => $userA->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk()->json('data.token');

        DB::setDefaultConnection('mysql');

        $tokenB = $this->postJson('/api/auth/masuk', [
            'identitas' => $userB->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk()->json('data.token');

        DB::setDefaultConnection('mysql');

        $patA = PersonalAccessToken::findToken($tokenA1);
        $this->assertNotNull($patA);
        $patA->forceFill(['expires_at' => now()->addHours(12)])->save();
        $beforeRefresh = $patA->fresh()->expires_at;

        // Refresh User A session -> extends expires_at & keeps token active without revoking User B
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $refreshRes = $this->postJson('/api/auth/refresh', [], [
            'Authorization' => 'Bearer '.$tokenA1,
        ])->assertOk()
            ->assertJsonPath('data.token', $tokenA1)
            ->assertJsonPath('data.pengguna.id_pengguna', $userA->id_pengguna);

        $afterRefresh = Carbon::parse($refreshRes->json('data.expires_at'));
        $this->assertTrue($afterRefresh->greaterThan($beforeRefresh));

        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $this->getJson('/api/profil', ['Authorization' => 'Bearer '.$tokenB])
            ->assertOk()
            ->assertJsonPath('data.id_pengguna', $userB->id_pengguna);

        // Device 2 login for User A revokes Device 1 tokenA1 (SingleSessionLoginTest contract)
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $tokenA2 = $this->postJson('/api/auth/masuk', [
            'identitas' => $userA->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk()->json('data.token');

        $this->assertNotSame($tokenA1, $tokenA2);

        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $this->getJson('/api/profil', ['Authorization' => 'Bearer '.$tokenA1])
            ->assertStatus(401);

        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $this->getJson('/api/profil', ['Authorization' => 'Bearer '.$tokenA2])
            ->assertOk()
            ->assertJsonPath('data.id_pengguna', $userA->id_pengguna);
    }

    public function test_r1_login_and_register_allow_more_than_five_consecutive_attempts_without_429(): void
    {
        Mail::fake();

        $user = Pengguna::create([
            'nama' => 'Throttle Acceptance',
            'nama_panggilan' => 'acc_thr_'.random_int(1000, 9999),
            'email' => 'acc_thr_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);

        // 8 consecutive login+logout attempts succeed without 429
        for ($i = 0; $i < 8; $i++) {
            app('auth')->forgetGuards();
            DB::setDefaultConnection('mysql');

            $login = $this->postJson('/api/auth/masuk', [
                'identitas' => $user->email,
                'kata_sandi' => 'Rahasia123!',
            ]);
            $this->assertNotSame(429, $login->getStatusCode());
            $login->assertOk();
            $token = $login->json('data.token');

            app('auth')->forgetGuards();
            DB::setDefaultConnection('mysql');
            $this->postJson('/api/auth/keluar', [], [
                'Authorization' => 'Bearer '.$token,
            ])->assertOk();
        }

        // 8 consecutive registration OTP requests succeed without 429
        for ($i = 0; $i < 8; $i++) {
            DB::setDefaultConnection('mysql');
            $otpRes = $this->postJson('/api/auth/daftar/kirim-otp', [
                'email' => 'acc_reg_'.$i.'_'.random_int(1000, 9999).'@ven.test',
            ]);
            $this->assertNotSame(429, $otpRes->getStatusCode());
            $otpRes->assertOk();
        }
    }

    public function test_r1_deactivating_account_hides_artworks_exhibitions_search_ai_and_deletes_fcm_until_relogin(): void
    {
        $this->withoutMiddleware(PilihKoneksi::class);

        $owner = Pengguna::factory()->create([
            'nama' => 'Owner Acceptance',
            'nama_panggilan' => 'acc_owner_'.random_int(1000, 9999),
            'email' => 'acc_owner_'.random_int(1000, 9999).'@ven.test',
            'kata_sandi' => 'Rahasia123!',
            'status' => 'aktif',
        ]);
        $viewer = Pengguna::factory()->create(['status' => 'aktif']);

        $kategori = Kategori::firstOrCreate(['kategori' => '3D']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Template Acceptance Deactivate'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );

        $unique = uniqid('AccDeact_', true);
        $pameran = Pameran::create([
            'id_pengguna' => $owner->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran '.$unique,
            'banner' => 'pameran/banner/test.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);

        $karya = Karya::create([
            'id_pengguna' => $owner->id_pengguna,
            'id_pameran' => $pameran->id_pameran,
            'id_kategori' => $kategori->id_kategori,
            'judul' => 'Karya '.$unique,
            'jenis' => 'poster',
            'deskripsi' => 'Deskripsi '.$unique,
            'file' => 'karya/test.jpg',
        ]);

        FcmToken::create([
            'id_pengguna' => $owner->id_pengguna,
            'token' => 'acc_fcm_token_'.uniqid(),
            'platform' => 'android',
        ]);

        $ownerToken = $owner->createToken('mobile')->plainTextToken;

        $this->withHeader('Authorization', 'Bearer '.$ownerToken)
            ->putJson('/api/profil/status', [
                'status' => 'nonaktifkan',
                'kata_sandi' => 'Rahasia123!',
            ])
            ->assertOk();

        $this->assertSame('nonaktifkan', $owner->fresh()->status);
        $this->assertSame(0, $owner->tokens()->count());
        $this->assertSame(0, FcmToken::where('id_pengguna', $owner->id_pengguna)->count());

        // All endpoints & AI context must hide deactivated owner's data
        $this->actingAs($viewer, 'sanctum')->getJson('/api/karya/'.$karya->id_karya)->assertNotFound();
        $this->actingAs($viewer, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran)->assertNotFound();
        $this->actingAs($viewer, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran.'/karya')->assertNotFound();
        $this->actingAs($viewer, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran.'/room-dto')->assertNotFound();
        $this->actingAs($viewer, 'sanctum')->getJson('/api/pengguna/'.$owner->id_pengguna)->assertNotFound();
        $this->get(URL::temporarySignedRoute('karya.berkas', now()->addMinutes(5), ['karya' => $karya->id_karya]))
            ->assertNotFound();

        $searchAll = $this->actingAs($viewer, 'sanctum')
            ->getJson('/api/pencarian?q='.urlencode($unique))
            ->assertOk();
        $this->assertEmpty($searchAll->json('data.karya'));
        $this->assertEmpty($searchAll->json('data.pameran'));
        $this->assertEmpty($searchAll->json('data.pengguna'));

        $aiContext = app(LayananAsistenVen::class)->bangunKonteks($karya->judul.' '.$pameran->judul);
        $this->assertStringNotContainsString($karya->judul, $aiContext);
        $this->assertStringNotContainsString($pameran->judul, $aiContext);

        // Re-login restores status = 'aktif' and restores visibility
        app('auth')->forgetGuards();
        DB::setDefaultConnection('mysql');
        $this->postJson('/api/auth/masuk', [
            'identitas' => $owner->email,
            'kata_sandi' => 'Rahasia123!',
        ])->assertOk();

        $this->assertSame('aktif', $owner->fresh()->status);
        $this->actingAs($viewer, 'sanctum')->getJson('/api/karya/'.$karya->id_karya)->assertOk();
        $this->actingAs($viewer, 'sanctum')->getJson('/api/pameran/'.$pameran->id_pameran)->assertOk();
    }

    public function test_r2_publish_1_wall_panel_plus_9_floor_objects_succeeds_and_excess_fails_422_with_clear_message(): void
    {
        $this->withoutMiddleware(PilihKoneksi::class);

        Kategori::firstOrCreate(['kategori' => 'General']);
        $creator = Pengguna::factory()->create(['status' => 'aktif']);

        // 1 wall panel + 9 floor objects on template01 (max_panels=9, max_objects=9) -> succeeds
        $validItems = [
            [
                'prefabId' => 'Artwork Panel',
                'surface' => 'wall',
                'x' => 0.0,
                'y' => 1.5,
                'z' => 2.0,
                'rotY' => 0.0,
                'contentUrl' => 'https://example.com/poster-acc.jpg',
                'artworkTitle' => 'Acceptance Artwork',
            ],
        ];
        for ($i = 0; $i < 9; $i++) {
            $validItems[] = [
                'prefabId' => 'Chair Modern',
                'surface' => 'floor',
                'x' => (float) $i,
                'y' => 0.0,
                'z' => 1.0,
            ];
        }

        $publishRes = $this->actingAs($creator, 'sanctum')->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Acceptance Valid',
            'description' => '1 panel dinding + 9 objek lantai',
            'items' => $validItems,
        ]);
        $this->assertContains($publishRes->getStatusCode(), [200, 201]);
        $publishRes->assertJsonPath('message', 'pameran berhasil dipublikasi');

        // Exceeding max_panels (10 > 9) -> 422 with clear message
        $tooManyPanels = [];
        for ($i = 0; $i < 10; $i++) {
            $tooManyPanels[] = [
                'prefabId' => 'Artwork Panel',
                'surface' => 'wall',
                'x' => (float) $i,
                'y' => 1.5,
                'z' => 1.0,
            ];
        }
        $panelFail = $this->actingAs($creator, 'sanctum')->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Panel Berlebih',
            'description' => 'Harus ditolak',
            'items' => $tooManyPanels,
        ]);
        $panelFail->assertStatus(422)
            ->assertJsonPath('message', 'panel melebihi jumlah maksimal');

        // Exceeding max_objects (10 > 9) -> 422 with clear message
        $tooManyObjects = [];
        for ($i = 0; $i < 10; $i++) {
            $tooManyObjects[] = [
                'prefabId' => 'Chair Modern',
                'surface' => 'floor',
                'x' => (float) $i,
                'y' => 0.0,
                'z' => 1.0,
            ];
        }
        $objectFail = $this->actingAs($creator, 'sanctum')->postJson('/api/exhibitions', [
            'templateId' => 'template01',
            'title' => 'Pameran Objek Berlebih',
            'description' => 'Harus ditolak',
            'items' => $tooManyObjects,
        ]);
        $objectFail->assertStatus(422)
            ->assertJsonPath('message', 'objek melebihi jumlah maksimal');
    }

    public function test_r2_newly_created_exhibitions_appear_promptly_sorted_by_created_at(): void
    {
        $this->withoutMiddleware(PilihKoneksi::class);

        $newCreator = Pengguna::factory()->create(['status' => 'aktif']);
        $viewer = Pengguna::factory()->create(['status' => 'aktif']);
        $model = Model3D::firstOrCreate(
            ['nama' => 'Template Acceptance Sort'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );

        $tokenTag = 'AccSort_'.uniqid();
        Carbon::setTestNow(Carbon::create(2026, 12, 2, 10, 0, 0, 'UTC'));
        $older = Pameran::create([
            'id_pengguna' => $newCreator->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => $tokenTag.' Older',
            'banner' => 'pameran/banner/old.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);

        Carbon::setTestNow(Carbon::create(2026, 12, 2, 12, 0, 0, 'UTC'));
        $newer = Pameran::create([
            'id_pengguna' => $newCreator->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => $tokenTag.' Newer',
            'banner' => 'pameran/banner/new.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);

        // 1. /api/pameran sorted newest created_at first
        $indexRes = $this->actingAs($viewer, 'sanctum')
            ->getJson('/api/pameran?judul='.urlencode($tokenTag))
            ->assertOk();
        $indexIds = array_column($indexRes->json('data.data'), 'id_pameran');
        $this->assertSame([$newer->id_pameran, $older->id_pameran], $indexIds);

        // 2. /api/pameran/rekomendasi includes creator's own newly created exhibitions sorted by created_at (not pushed to tail)
        $rekomRes = $this->actingAs($newCreator, 'sanctum')
            ->getJson('/api/pameran/rekomendasi?per_page=16')
            ->assertOk();
        $rekomIds = array_column($rekomRes->json('data.data'), 'id_pameran');
        $posNew = array_search($newer->id_pameran, $rekomIds, true);
        $posOld = array_search($older->id_pameran, $rekomIds, true);
        $this->assertNotFalse($posNew);
        $this->assertNotFalse($posOld);
        $this->assertLessThan($posOld, $posNew);

        // 3. /api/pencarian?tipe=pameran returns newest created_at first
        $searchRes = $this->actingAs($viewer, 'sanctum')
            ->getJson('/api/pencarian?tipe=pameran&q='.urlencode($tokenTag))
            ->assertOk();
        $searchIds = array_column($searchRes->json('data.data'), 'id_pameran');
        $this->assertSame([$newer->id_pameran, $older->id_pameran], $searchIds);
    }

    public function test_r3_private_room_iso8601_utc_exclusive_access_no_links_and_db_notifications_without_mail(): void
    {
        $this->withoutMiddleware(PilihKoneksi::class);
        Mail::fake();

        config([
            'services.livekit.url' => 'wss://livekit-acc.test',
            'services.livekit.key' => 'acc-key',
            'services.livekit.secret' => 'acc-secret',
        ]);

        Carbon::setTestNow(Carbon::create(2026, 12, 4, 1, 0, 0, 'UTC'));

        $host = Pengguna::factory()->create(['status' => 'aktif']);
        $guest = Pengguna::factory()->create(['status' => 'aktif']);
        $outsider = Pengguna::factory()->create(['status' => 'aktif']);
        $admin = Pengguna::factory()->create(['role' => 'admin', 'status' => 'aktif']);

        $model = Model3D::firstOrCreate(
            ['nama' => 'Hall Acceptance Private'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );
        $pameran = Pameran::create([
            'id_pengguna' => $host->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran Privat Acceptance',
            'banner' => 'banner/privat.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);

        // Create with +07:00 offset -> stored as UTC 07:30:00 and returned as ISO-8601 UTC without WIB/tautan/deep_link
        $createRes = $this->actingAs($guest, 'sanctum')->postJson('/api/undangan', [
            'id_pameran' => $pameran->id_pameran,
            'waktu' => '2026-12-05T14:30:00+07:00',
            'durasi_menit' => 30,
            'catatan' => 'Diskusi kuratorial ruang privat',
        ]);
        $createRes->assertCreated();
        $idUndangan = (int) $createRes->json('data.id_undangan');
        $idRuangan = (int) $createRes->json('data.id_ruangan');

        $this->assertSame('2026-12-05T07:30:00+00:00', $createRes->json('data.waktu_iso'));
        $this->assertArrayNotHasKey('tautan', $createRes->json('data'));
        $this->assertArrayNotHasKey('deep_link', $createRes->json('data'));

        $undangan = Undangan::findOrFail($idUndangan);
        $this->assertSame('2026-12-05 07:30:00', $undangan->waktu->copy()->utc()->format('Y-m-d H:i:s'));
        $this->assertNull($undangan->tautan);

        Mail::assertNothingSent();
        $hostNotif = $host->notifications()->latest('created_at')->first();
        $this->assertNotNull($hostNotif);
        $this->assertSame(NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBUAT, $hostNotif->data['event']);
        $this->assertSame('2026-12-05T07:30:00+00:00', $hostNotif->data['waktu_iso']);
        $this->assertStringNotContainsString('WIB', (string) ($hostNotif->data['pesan'] ?? ''));

        // Removed link endpoint returns 404
        $this->actingAs($guest, 'sanctum')
            ->getJson('/api/undangan/tautan/sample-token')
            ->assertStatus(404);

        // Host approves -> DB notification with waktu_iso, zero email
        $this->actingAs($host, 'sanctum')
            ->patchJson("/api/undangan/{$idUndangan}", ['status' => 'disetujui'])
            ->assertOk();

        Mail::assertNothingSent();
        $guestApproveNotif = $guest->notifications()->latest('created_at')->first();
        $this->assertNotNull($guestApproveNotif);
        $this->assertSame(NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DISETUJUI, $guestApproveNotif->data['event']);
        $this->assertSame('2026-12-05T07:30:00+00:00', $guestApproveNotif->data['waktu_iso']);

        // Enter active session window (07:25 UTC for 07:30 UTC meeting)
        Carbon::setTestNow(Carbon::create(2026, 12, 5, 7, 25, 0, 'UTC'));

        // Non-host/non-invited user AND admin must get 403 on all private room endpoints
        foreach ([$outsider, $admin] as $unauthorizedUser) {
            $this->actingAs($unauthorizedUser, 'sanctum')->getJson("/api/undangan/{$idUndangan}")->assertForbidden();
            $this->actingAs($unauthorizedUser, 'sanctum')->getJson("/api/undangan/{$idUndangan}/status")->assertForbidden();
            $this->actingAs($unauthorizedUser, 'sanctum')->postJson("/api/undangan/{$idUndangan}/masuk")->assertForbidden();
            $this->actingAs($unauthorizedUser, 'sanctum')->getJson("/api/ruangan/{$idRuangan}/voice?undangan={$idUndangan}")->assertForbidden();
            $this->actingAs($unauthorizedUser, 'sanctum')->getJson("/api/ruangan/{$idRuangan}/room-dto")->assertForbidden();
        }

        // Invited guest can access status, enter, voice, and room-dto cleanly
        $statusPayload = $this->actingAs($guest, 'sanctum')
            ->getJson("/api/undangan/{$idUndangan}/status")
            ->assertOk()
            ->json('data');
        $this->assertSame('2026-12-05T07:30:00+00:00', $statusPayload['waktu_iso']);
        $this->assertArrayNotHasKey('tautan', $statusPayload);
        $this->assertArrayNotHasKey('deep_link', $statusPayload);

        $masukPayload = $this->actingAs($guest, 'sanctum')
            ->postJson("/api/undangan/{$idUndangan}/masuk")
            ->assertOk()
            ->json('data');
        $sessionToken = $masukPayload['session_token'];

        $this->actingAs($guest, 'sanctum')
            ->getJson("/api/ruangan/{$idRuangan}/voice?undangan={$idUndangan}")
            ->assertOk()
            ->assertJsonStructure(['data' => ['url', 'room', 'token']]);

        $this->actingAs($guest, 'sanctum')
            ->withHeader('X-Session-Token', $sessionToken)
            ->getJson("/api/ruangan/{$idRuangan}/room-dto")
            ->assertOk();

        // Host cancels -> guest receives cancellation DB notification with waktu_iso, zero email
        $this->actingAs($host, 'sanctum')
            ->postJson("/api/undangan/{$idUndangan}/batal", ['alasan' => 'Jadwal dipindahkan'])
            ->assertOk();

        Mail::assertNothingSent();
        $cancelNotif = $guest->notifications()->latest('created_at')->first();
        $this->assertNotNull($cancelNotif);
        $this->assertSame(NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBATALKAN, $cancelNotif->data['event']);
        $this->assertSame('2026-12-05T07:30:00+00:00', $cancelNotif->data['waktu_iso']);
    }
}
