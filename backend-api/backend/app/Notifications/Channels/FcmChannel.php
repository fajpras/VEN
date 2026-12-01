<?php

namespace App\Notifications\Channels;

use App\Models\FcmToken;
use Illuminate\Notifications\Notification;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Facades\Log;

/**
 * Channel pengiriman push notification FCM (siap aktif otomatis begitu
 * kredensial Firebase/FCM dikonfigurasi di environment).
 */
class FcmChannel
{
    public function send(object $notifiable, Notification $notification): void
    {
        if (! method_exists($notification, 'toFcm')) {
            return;
        }

        $serverKey = config('services.fcm.server_key');
        if (empty($serverKey)) {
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

        try {
            $response = Http::withHeaders([
                'Authorization' => 'key='.$serverKey,
                'Content-Type' => 'application/json',
            ])->timeout(5)->post('https://fcm.googleapis.com/fcm/send', [
                'registration_ids' => $tokens,
                'notification' => [
                    'title' => $payload['title'] ?? 'VEN',
                    'body' => $payload['body'] ?? '',
                ],
                'data' => $payload['data'] ?? [],
            ]);

            if (! $response->successful()) {
                Log::warning('FCM push gagal terkirim', [
                    'status' => $response->status(),
                    'user_id' => $notifiable->getKey(),
                ]);
            }
        } catch (\Throwable $e) {
            Log::warning('Exception saat mengirim FCM push: '.$e->getMessage());
        }
    }
}
