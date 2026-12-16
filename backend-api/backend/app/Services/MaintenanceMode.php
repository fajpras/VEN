<?php

namespace App\Services;

use Illuminate\Support\Facades\Storage;
use Throwable;

/**
 * Mengelola status dan pesan Mode Maintenance aplikasi mobile tanpa tabel database,
 * disimpan secara aman di disk `local` (storage/app/private/maintenance.json).
 */
class MaintenanceMode
{
    private const FILE_PATH = 'maintenance.json';
    private const DEFAULT_MESSAGE = 'Aplikasi sedang dalam pemeliharaan untuk pembaruan sistem. Silakan coba lagi beberapa saat.';

    /**
     * Mengambil konfigurasi mode maintenance saat ini secara aman.
     *
     * @return array{active: bool, message: string, updated_at: ?string}
     */
    public static function get(): array
    {
        try {
            if (! Storage::disk('local')->exists(self::FILE_PATH)) {
                return [
                    'active' => false,
                    'message' => self::DEFAULT_MESSAGE,
                    'updated_at' => null,
                ];
            }

            $raw = Storage::disk('local')->get(self::FILE_PATH);
            $decoded = json_decode((string) $raw, true);
            if (! is_array($decoded)) {
                return [
                    'active' => false,
                    'message' => self::DEFAULT_MESSAGE,
                    'updated_at' => null,
                ];
            }

            return [
                'active' => (bool) ($decoded['active'] ?? false),
                'message' => self::sanitizeMessage((string) ($decoded['message'] ?? '')),
                'updated_at' => isset($decoded['updated_at']) && is_string($decoded['updated_at'])
                    ? $decoded['updated_at']
                    : null,
            ];
        } catch (Throwable) {
            return [
                'active' => false,
                'message' => self::DEFAULT_MESSAGE,
                'updated_at' => null,
            ];
        }
    }

    public static function isActive(): bool
    {
        return self::get()['active'];
    }

    public static function message(): string
    {
        return self::get()['message'];
    }

    /**
     * Menyimpan status aktif dan pesan maintenance yang sudah disanitasi sebagai plain text.
     *
     * @return array{active: bool, message: string, updated_at: string}
     */
    public static function set(bool $active, string $message): array
    {
        $payload = [
            'active' => $active,
            'message' => self::sanitizeMessage($message),
            'updated_at' => now()->utc()->toIso8601String(),
        ];

        Storage::disk('local')->put(
            self::FILE_PATH,
            (string) json_encode($payload, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE)
        );

        return $payload;
    }

    /**
     * Menghapus tag HTML/script dan karakter kontrol agar pesan aman dari XSS/log injection.
     */
    public static function sanitizeMessage(string $message): string
    {
        $clean = strip_tags($message);
        $clean = preg_replace('/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/u', '', $clean) ?? '';
        $clean = trim(mb_substr($clean, 0, 500));

        return $clean !== '' ? $clean : self::DEFAULT_MESSAGE;
    }
}
