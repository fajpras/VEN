<?php

namespace App\Notifications\Channels;

use App\Models\FcmToken;
use Illuminate\Notifications\Notification;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;

/**
 * Channel pengiriman push notification FCM HTTP v1 menggunakan
 * OAuth2 Service Account RS256 JWT (pure-PHP openssl_sign) + Cache token.
 */
class FcmChannel
{
    private const SCOPE_MESSAGING = 'https://www.googleapis.com/auth/firebase.messaging';
    private const OAUTH_TOKEN_URL = 'https://oauth2.googleapis.com/token';

    /**
     * Mengirim push notification FCM HTTP v1 berprioritas tinggi ke seluruh token perangkat
     * milik penerima; kegagalan dicatat ke log tanpa melempar exception.
     */
    public function send(object $notifiable, Notification $notification): void
    {
        if (! method_exists($notification, 'toFcm')) {
            return;
        }

        $credentials = $this->resolveCredentials();
        $projectId = trim((string) (config('services.fcm.project_id') ?: ($credentials['project_id'] ?? '')));
        if ($projectId === '') {
            return;
        }

        $accessToken = $this->resolveAccessToken($credentials);
        if ($accessToken === null || $accessToken === '') {
            return;
        }

        $tokens = FcmToken::query()
            ->where('id_pengguna', $notifiable->getKey())
            ->pluck('token')
            ->all();

        if (empty($tokens)) {
            return;
        }

        $payload = $notification->toFcm($notifiable);
        $dataPayload = [];
        foreach (($payload['data'] ?? []) as $k => $v) {
            $dataPayload[(string) $k] = is_scalar($v) ? (string) $v : (string) json_encode($v);
        }

        $endpoint = "https://fcm.googleapis.com/v1/projects/{$projectId}/messages:send";

        foreach ($tokens as $deviceToken) {
            try {
                $response = Http::withToken($accessToken)
                    ->acceptJson()
                    ->timeout(5)
                    ->post($endpoint, [
                        'message' => [
                            'token' => (string) $deviceToken,
                            'notification' => [
                                'title' => (string) ($payload['title'] ?? 'VEN'),
                                'body' => (string) ($payload['body'] ?? ''),
                            ],
                            'data' => $dataPayload,
                            'android' => [
                                'priority' => 'high',
                            ],
                        ],
                    ]);

                if (! $response->successful()) {
                    Log::warning('FCM HTTP v1 push gagal terkirim', [
                        'status' => $response->status(),
                        'user_id' => $notifiable->getKey(),
                    ]);
                }
            } catch (\Throwable $e) {
                Log::warning('Exception saat mengirim FCM HTTP v1 push: '.$e->getMessage());
            }
        }
    }

    /**
     * Membaca dan mendekode JSON kredensial Service Account Firebase dari konfigurasi
     * (baik berupa string JSON langsung maupun path berkas).
     *
     * @return array<string, mixed>|null
     */
    private function resolveCredentials(): ?array
    {
        $raw = trim((string) config('services.fcm.credentials_json', ''));
        if ($raw === '') {
            return null;
        }

        $jsonContent = str_starts_with($raw, '{')
            ? $raw
            : (is_file($raw) ? (string) @file_get_contents($raw) : '');

        if ($jsonContent === '') {
            return null;
        }

        $decoded = json_decode($jsonContent, true);

        return is_array($decoded) ? $decoded : null;
    }

    /**
     * Mengambil OAuth2 access token FCM dari konfigurasi statis atau menukar RS256 JWT assertion
     * ke endpoint Google OAuth2 serta menyimpannya di cache hingga mendekati kedaluwarsa.
     *
     * @param  array<string, mixed>|null  $credentials
     */
    private function resolveAccessToken(?array $credentials): ?string
    {
        $configuredToken = trim((string) config('services.fcm.access_token', ''));
        if ($configuredToken !== '') {
            return $configuredToken;
        }

        if (! $credentials) {
            return null;
        }

        $clientEmail = trim((string) ($credentials['client_email'] ?? ''));
        $privateKey = (string) ($credentials['private_key'] ?? '');
        if ($clientEmail === '' || $privateKey === '') {
            return null;
        }

        $cacheKey = 'fcm_v1_oauth_token_'.md5($clientEmail);
        $cached = Cache::get($cacheKey);
        if (is_string($cached) && $cached !== '') {
            return $cached;
        }

        $assertion = $this->createJwtAssertion($clientEmail, $privateKey);
        if ($assertion === null) {
            return null;
        }

        try {
            $response = Http::asForm()
                ->acceptJson()
                ->timeout(5)
                ->post(self::OAUTH_TOKEN_URL, [
                    'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
                    'assertion' => $assertion,
                ]);

            if (! $response->successful()) {
                Log::warning('Gagal menukar JWT assertion ke OAuth2 access token FCM', [
                    'status' => $response->status(),
                ]);

                return null;
            }

            $token = (string) ($response->json('access_token') ?? '');
            if ($token === '') {
                return null;
            }

            $expiresIn = max(60, (int) $response->json('expires_in', 3600));
            Cache::put($cacheKey, $token, now()->addSeconds(max(60, $expiresIn - 120)));

            return $token;
        } catch (\Throwable $e) {
            Log::warning('Exception OAuth2 FCM: '.$e->getMessage());

            return null;
        }
    }

    /**
     * Menyusun dan menandatangani JWT assertion RS256 menggunakan `client_email` dan `private_key`
     * Service Account untuk pertukaran token OAuth2 Firebase Messaging.
     */
    private function createJwtAssertion(string $clientEmail, string $privateKey): ?string
    {
        $now = time();
        $b64 = static fn (string $data): string => rtrim(strtr(base64_encode($data), '+/', '-_'), '=');

        $header = $b64((string) json_encode(['alg' => 'RS256', 'typ' => 'JWT']));
        $claims = $b64((string) json_encode([
            'iss' => $clientEmail,
            'scope' => self::SCOPE_MESSAGING,
            'aud' => self::OAUTH_TOKEN_URL,
            'iat' => $now,
            'exp' => $now + 3600,
        ]));

        $signingInput = $header.'.'.$claims;
        $signature = '';
        $ok = @openssl_sign($signingInput, $signature, $privateKey, OPENSSL_ALGO_SHA256);

        if (! $ok || $signature === '') {
            Log::warning('Gagal menandatangani JWT RS256 untuk FCM HTTP v1.');

            return null;
        }

        return $signingInput.'.'.$b64($signature);
    }
}
