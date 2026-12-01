<?php

namespace App\Http\Controllers\Pengguna;

use App\Http\Controllers\Controller;
use App\Models\FcmToken;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class NotifikasiController extends Controller
{
    /** Daftar notifikasi paginated milik pengguna aktif + jumlah belum dibaca. */
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = max(1, min((int) $request->integer('per_page', 20), 50));

        $paginated = $user->notifications()
            ->latest('created_at')
            ->paginate($perPage);

        $unreadCount = $user->unreadNotifications()->count();

        $items = $paginated->getCollection()->map(function ($notif) {
            $data = is_array($notif->data) ? $notif->data : [];

            return [
                'id' => (string) $notif->id,
                'event' => $data['event'] ?? 'umum',
                'judul' => $data['judul'] ?? 'Notifikasi',
                'pesan' => $data['pesan'] ?? '',
                'id_undangan' => $data['id_undangan'] ?? null,
                'judul_pameran' => $data['judul_pameran'] ?? null,
                'waktu_wib' => $data['waktu_wib'] ?? null,
                'deep_link' => $data['deep_link'] ?? null,
                'dibaca' => $notif->read_at !== null,
                'dibaca_pada' => $notif->read_at?->toIso8601String(),
                'dibuat_pada' => $notif->created_at?->setTimezone('Asia/Jakarta')->format('d M Y, H:i') . ' WIB',
            ];
        })->values();

        return $this->ok([
            'unread_count' => $unreadCount,
            'data' => $items,
            'current_page' => $paginated->currentPage(),
            'last_page' => $paginated->lastPage(),
            'total' => $paginated->total(),
        ], 'Daftar notifikasi berhasil dimuat.');
    }

    /** Tandai satu notifikasi milik pengguna sebagai terbaca. */
    public function tandaiTerbaca(Request $request, string $id): JsonResponse
    {
        $notif = $request->user()
            ->notifications()
            ->where('id', $id)
            ->first();

        if (! $notif) {
            return $this->notFound('Notifikasi tidak ditemukan.');
        }

        if ($notif->read_at === null) {
            $notif->markAsRead();
        }

        return $this->ok([
            'id' => (string) $notif->id,
            'dibaca' => true,
            'unread_count' => $request->user()->unreadNotifications()->count(),
        ], 'Notifikasi ditandai terbaca.');
    }

    /** Tandai seluruh notifikasi milik pengguna sebagai terbaca. */
    public function tandaiSemuaTerbaca(Request $request): JsonResponse
    {
        $request->user()->unreadNotifications()->update(['read_at' => now()]);

        return $this->ok([
            'unread_count' => 0,
        ], 'Semua notifikasi ditandai terbaca.');
    }

    /** Simpan atau perbarui token FCM perangkat pengguna aktif. */
    public function simpanTokenFcm(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'token' => ['required', 'string', 'min:10', 'max:255'],
            'platform' => ['nullable', 'string', 'in:android,ios,web'],
        ]);

        FcmToken::updateOrCreate(
            ['token' => $validated['token']],
            [
                'id_pengguna' => $request->user()->id_pengguna,
                'platform' => $validated['platform'] ?? 'android',
                'last_used_at' => now(),
            ],
        );

        return $this->ok(null, 'Token notifikasi perangkat berhasil disimpan.');
    }

    /** Hapus token FCM (per perangkat atau semua token milik pengguna saat logout). */
    public function hapusTokenFcm(Request $request): JsonResponse
    {
        $token = $request->input('token');

        $query = FcmToken::query()->where('id_pengguna', $request->user()->id_pengguna);
        if (is_string($token) && $token !== '') {
            $query->where('token', $token);
        }
        $deleted = $query->delete();

        return $this->ok(['terhapus' => $deleted], 'Token notifikasi perangkat berhasil dihapus.');
    }
}
