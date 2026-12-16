<?php

namespace App\Services;

use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\Storage;
use Throwable;

/**
 * Mengelola status, pesan, dan jadwal (mulai/estimasi selesai) Mode Maintenance aplikasi mobile
 * tanpa tabel database, disimpan secara aman di disk `local` (storage/app/private/maintenance.json).
 */
class MaintenanceMode
{
    private const FILE_PATH = 'maintenance.json';
    private const DEFAULT_MESSAGE = 'Aplikasi sedang dalam pemeliharaan untuk pembaruan sistem. Silakan coba lagi beberapa saat.';
    public const DISPLAY_TIMEZONE = 'Asia/Jakarta';

    /**
     * Mengambil konfigurasi mode maintenance saat ini secara aman.
     *
     * @return array{active: bool, message: string, starts_at: ?string, ends_at: ?string, updated_at: ?string}
     */
    public static function get(): array
    {
        $defaults = [
            'active' => false,
            'message' => self::DEFAULT_MESSAGE,
            'starts_at' => null,
            'ends_at' => null,
            'updated_at' => null,
        ];

        try {
            if (! Storage::disk('local')->exists(self::FILE_PATH)) {
                return $defaults;
            }

            $raw = Storage::disk('local')->get(self::FILE_PATH);
            $decoded = json_decode((string) $raw, true);
            if (! is_array($decoded)) {
                return $defaults;
            }

            return [
                'active' => (bool) ($decoded['active'] ?? false),
                'message' => self::sanitizeMessage((string) ($decoded['message'] ?? '')),
                'starts_at' => self::normalizeTimestamp($decoded['starts_at'] ?? null),
                'ends_at' => self::normalizeTimestamp($decoded['ends_at'] ?? null),
                'updated_at' => isset($decoded['updated_at']) && is_string($decoded['updated_at'])
                    ? $decoded['updated_at']
                    : null,
            ];
        } catch (Throwable) {
            return $defaults;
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
     * Menyimpan status aktif, pesan maintenance tersanitasi, dan jadwal mulai/selesai (ISO-8601 UTC).
     *
     * @return array{active: bool, message: string, starts_at: ?string, ends_at: ?string, updated_at: string}
     */
    public static function set(
        bool $active,
        string $message,
        ?string $startsAt = null,
        ?string $endsAt = null,
        string $inputTimezone = self::DISPLAY_TIMEZONE,
    ): array {
        $payload = [
            'active' => $active,
            'message' => self::sanitizeMessage($message),
            'starts_at' => self::normalizeTimestamp($startsAt, $inputTimezone),
            'ends_at' => self::normalizeTimestamp($endsAt, $inputTimezone),
            'updated_at' => now()->utc()->toIso8601String(),
        ];

        Storage::disk('local')->put(
            self::FILE_PATH,
            (string) json_encode($payload, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE)
        );

        return $payload;
    }

    /**
     * Mengonversi input timestamp (ISO-8601 atau datetime-local WIB) ke format ISO-8601 UTC.
     */
    public static function normalizeTimestamp(mixed $value, string $defaultTimezone = self::DISPLAY_TIMEZONE): ?string
    {
        if (! is_string($value)) {
            return null;
        }

        $trimmed = trim($value);
        if ($trimmed === '') {
            return null;
        }

        try {
            $hasExplicitTz = (bool) preg_match('/(Z|[+-]\d{2}:?\d{2})$/i', $trimmed);
            $carbon = $hasExplicitTz
                ? Carbon::parse($trimmed)
                : Carbon::parse($trimmed, $defaultTimezone);

            return $carbon->utc()->toIso8601String();
        } catch (Throwable) {
            return null;
        }
    }

    /**
     * Memformat timestamp UTC menjadi nilai input HTML `datetime-local` pada zona waktu tampilan (WIB).
     */
    public static function toLocalInputValue(?string $isoUtc, string $timezone = self::DISPLAY_TIMEZONE): string
    {
        if ($isoUtc === null || trim($isoUtc) === '') {
            return '';
        }

        try {
            return Carbon::parse($isoUtc)->setTimezone($timezone)->format('Y-m-d\TH:i');
        } catch (Throwable) {
            return '';
        }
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
