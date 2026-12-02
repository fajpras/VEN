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
use Illuminate\Http\Client\Request as HttpClientRequest;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class FcmHttpV1ChannelTest extends TestCase
{
    use DatabaseTransactions;

    protected function setUp(): void
    {
        parent::setUp();
        $this->withoutMiddleware(PilihKoneksi::class);
        Cache::flush();
    }

    public function test_fcm_channel_menukar_rs256_jwt_dan_mengirim_ke_fcm_http_v1_dengan_cache(): void
    {
        $rsaOpts = [
            'private_key_bits' => 2048,
            'private_key_type' => OPENSSL_KEYTYPE_RSA,
        ];
        $keyResource = @openssl_pkey_new($rsaOpts);
        if ($keyResource === false) {
            $cnfPath = dirname(PHP_BINARY).DIRECTORY_SEPARATOR.'extras'.DIRECTORY_SEPARATOR.'ssl'.DIRECTORY_SEPARATOR.'openssl.cnf';
            if (is_file($cnfPath)) {
                $keyResource = @openssl_pkey_new($rsaOpts + ['config' => $cnfPath]);
            }
        }
        if ($keyResource === false) {
            $this->markTestSkipped('OpenSSL RSA key generation unavailable in test environment.');
        }

        $privateKeyPem = '';
        $exported = @openssl_pkey_export($keyResource, $privateKeyPem);
        if (! $exported) {
            $cnfPath = dirname(PHP_BINARY).DIRECTORY_SEPARATOR.'extras'.DIRECTORY_SEPARATOR.'ssl'.DIRECTORY_SEPARATOR.'openssl.cnf';
            $exported = is_file($cnfPath) && @openssl_pkey_export($keyResource, $privateKeyPem, null, ['config' => $cnfPath]);
        }
        if (! $exported || $privateKeyPem === '') {
            $this->markTestSkipped('OpenSSL RSA key export unavailable in test environment.');
        }

        $serviceAccountJson = json_encode([
            'type' => 'service_account',
            'project_id' => 'ven-test-proj',
            'client_email' => 'firebase-adminsdk@ven-test-proj.iam.gserviceaccount.com',
            'private_key' => $privateKeyPem,
        ]);

        config([
            'services.fcm.project_id' => 'ven-test-proj',
            'services.fcm.credentials_json' => $serviceAccountJson,
            'services.fcm.access_token' => null,
        ]);

        Http::fake([
            'https://oauth2.googleapis.com/token' => Http::response([
                'access_token' => 'ya29.test_oauth_access_token',
                'expires_in' => 3600,
                'token_type' => 'Bearer',
            ], 200),
            'https://fcm.googleapis.com/v1/projects/ven-test-proj/messages:send' => Http::response([
                'name' => 'projects/ven-test-proj/messages/0:123456',
            ], 200),
        ]);

        $host = Pengguna::factory()->create(['status' => 'aktif']);
        $tamu = Pengguna::factory()->create(['status' => 'aktif']);

        FcmToken::create([
            'id_pengguna' => $host->id_pengguna,
            'token' => 'device_fcm_token_abcdef_123456',
            'platform' => 'android',
        ]);

        $model = Model3D::firstOrCreate(
            ['nama' => 'Hall FCM Test'],
            ['jenis' => 'hall', 'file' => 'models/template01.glb', 'kapasitas' => '9', 'gambar' => 'models/preview.png']
        );
        $pameran = Pameran::create([
            'id_pengguna' => $host->id_pengguna,
            'id_model' => $model->id_model,
            'judul' => 'Pameran FCM Test',
            'banner' => 'banner/fcm.jpg',
            'warna' => '#1565C0',
            'tipe' => 'kecil',
        ]);
        $ruangan = Ruangan::create(['id_pameran' => $pameran->id_pameran, 'jenis' => 'privat']);
        $undangan = Undangan::forceCreate([
            'id_pengguna' => $tamu->id_pengguna,
            'id_ruangan' => $ruangan->id_ruangan,
            'waktu' => now()->addHours(2),
            'durasi_menit' => 30,
            'catatan' => 'Uji push FCM v1',
            'status' => 'diproses',
        ]);

        $sent1 = NotifikasiUndanganPrivat::kirimSekali(
            $host,
            NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBUAT,
            $undangan
        );
        $this->assertTrue($sent1);

        $sent2 = NotifikasiUndanganPrivat::kirimSekali(
            $host,
            NotifikasiUndanganPrivat::EVENT_UNDANGAN_DITERIMA,
            $undangan
        );
        $this->assertTrue($sent2);

        Http::assertSent(function (HttpClientRequest $req): bool {
            if ($req->url() !== 'https://oauth2.googleapis.com/token') {
                return false;
            }

            $assertion = (string) ($req['assertion'] ?? '');
            $parts = explode('.', $assertion);

            return $req['grant_type'] === 'urn:ietf:params:oauth:grant-type:jwt-bearer'
                && count($parts) === 3;
        });

        Http::assertSent(function (HttpClientRequest $req): bool {
            if ($req->url() !== 'https://fcm.googleapis.com/v1/projects/ven-test-proj/messages:send') {
                return false;
            }

            $body = $req->data();

            return $req->hasHeader('Authorization', 'Bearer ya29.test_oauth_access_token')
                && ($body['message']['token'] ?? null) === 'device_fcm_token_abcdef_123456'
                && isset($body['message']['notification']['title'])
                && isset($body['message']['data']['waktu_iso'])
                && ! isset($body['message']['data']['deep_link']);
        });

        // Token OAuth2 di-cache sehingga hanya 1 permintaan ke oauth2.googleapis.com, plus 2 permintaan push FCM
        Http::assertSentCount(3);
    }
}
