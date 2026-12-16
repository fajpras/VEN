<?php

namespace App\Services;

use Illuminate\Support\Facades\Storage;
use Throwable;

/**
 * Mengelola konfigurasi versi aplikasi mobile (Soft Update & Force Update) tanpa tabel database,
 * disimpan secara aman di disk `local` (storage/app/private/app-version.json).
 */
class AppVersionConfig
{
    private const FILE_PATH = 'app-version.json';
    private const DEFAULT_VERSION_CODE = 1;
    private const DEFAULT_VERSION_NAME = '1.0';
    private const DEFAULT_MESSAGE = 'Versi terbaru VEN telah tersedia. Perbarui aplikasi Anda untuk mendapatkan fitur dan perbaikan keamanan terbaru.';

    /**
     * Mengambil konfigurasi versi aplikasi saat ini secara aman.
     *
     * @return array{
     *     latest_version_code: int,
     *     latest_version_name: string,
     *     min_version_code: int,
     *     enforce_legacy_clients: bool,
     *     update_url: string,
     *     update_message: string,
     *     updated_at: ?string
     * }
     */
    public static function get(): array
    {
        $defaults = [
            'latest_version_code' => self::DEFAULT_VERSION_CODE,
            'latest_version_name' => self::DEFAULT_VERSION_NAME,
            'min_version_code' => self::DEFAULT_VERSION_CODE,
            'enforce_legacy_clients' => false,
            'update_url' => '',
            'update_message' => self::DEFAULT_MESSAGE,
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

            $latestCode = max(1, (int) ($decoded['latest_version_code'] ?? self::DEFAULT_VERSION_CODE));
            $minCode = max(1, min($latestCode, (int) ($decoded['min_version_code'] ?? self::DEFAULT_VERSION_CODE)));

            return [
                'latest_version_code' => $latestCode,
                'latest_version_name' => self::sanitizeVersionName((string) ($decoded['latest_version_name'] ?? '')),
                'min_version_code' => $minCode,
                'enforce_legacy_clients' => (bool) ($decoded['enforce_legacy_clients'] ?? false),
                'update_url' => self::sanitizeUrl((string) ($decoded['update_url'] ?? '')),
                'update_message' => self::sanitizeMessage((string) ($decoded['update_message'] ?? '')),
                'updated_at' => isset($decoded['updated_at']) && is_string($decoded['updated_at'])
                    ? $decoded['updated_at']
                    : null,
            ];
        } catch (Throwable) {
            return $defaults;
        }
    }

    /**
     * Menyimpan konfigurasi versi aplikasi yang sudah disanitasi ke disk lokal.
     *
     * @return array{
     *     latest_version_code: int,
     *     latest_version_name: string,
     *     min_version_code: int,
     *     enforce_legacy_clients: bool,
     *     update_url: string,
     *     update_message: string,
     *     updated_at: string
     * }
     */
    public static function set(
        int $latestVersionCode,
        string $latestVersionName,
        int $minVersionCode,
        bool $enforceLegacyClients,
        string $updateUrl,
        string $updateMessage,
    ): array {
        $latestCode = max(1, $latestVersionCode);
        $minCode = max(1, min($latestCode, $minVersionCode));

        $payload = [
            'latest_version_code' => $latestCode,
            'latest_version_name' => self::sanitizeVersionName($latestVersionName),
            'min_version_code' => $minCode,
            'enforce_legacy_clients' => $enforceLegacyClients,
            'update_url' => self::sanitizeUrl($updateUrl),
            'update_message' => self::sanitizeMessage($updateMessage),
            'updated_at' => now()->utc()->toIso8601String(),
        ];

        Storage::disk('local')->put(
            self::FILE_PATH,
            (string) json_encode($payload, JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE)
        );

        return $payload;
    }

    /**
     * Mengevaluasi apakah klien dengan versionCode tertentu perlu Soft Update atau Force Update.
     *
     * @return array{
     *     latest_version_code: int,
     *     latest_version_name: string,
     *     min_version_code: int,
     *     enforce_legacy_clients: bool,
     *     update_available: bool,
     *     force_update: bool,
     *     update_url: string,
     *     update_message: string,
     *     updated_at: ?string
     * }
     */
    public static function evaluate(?int $clientVersionCode): array
    {
        $config = self::get();

        if ($clientVersionCode === null) {
            $forceUpdate = $config['enforce_legacy_clients'] && $config['min_version_code'] > 1;
            $updateAvailable = $forceUpdate || $config['latest_version_code'] > 1;
        } else {
            $forceUpdate = $clientVersionCode < $config['min_version_code'];
            $updateAvailable = $forceUpdate || $clientVersionCode < $config['latest_version_code'];
        }

        return [
            ...$config,
            'update_available' => $updateAvailable,
            'force_update' => $forceUpdate,
        ];
    }

    /**
     * Mem-parsing nilai versionCode dari header/query menjadi bilangan bulat non-negatif yang valid.
     */
    public static function parseVersionCode(mixed $value): ?int
    {
        if (is_int($value) && $value >= 0) {
            return $value;
        }

        if (! is_string($value)) {
            return null;
        }

        $trimmed = trim($value);
        if ($trimmed === '' || ! ctype_digit($trimmed)) {
            return null;
        }

        return (int) $trimmed;
    }

    public static function sanitizeVersionName(string $versionName): string
    {
        $clean = preg_replace('/[^0-9A-Za-z._+-]/', '', trim($versionName)) ?? '';
        $clean = mb_substr($clean, 0, 32);

        return $clean !== '' ? $clean : self::DEFAULT_VERSION_NAME;
    }

    public static function sanitizeUrl(string $url): string
    {
        $clean = trim(strip_tags($url));
        if ($clean === '') {
            return '';
        }

        if (! filter_var($clean, FILTER_VALIDATE_URL)) {
            return '';
        }

        $scheme = strtolower((string) parse_url($clean, PHP_URL_SCHEME));
        if (! in_array($scheme, ['http', 'https'], true)) {
            return '';
        }

        return mb_substr($clean, 0, 500);
    }

    public static function sanitizeMessage(string $message): string
    {
        $clean = strip_tags($message);
        $clean = preg_replace('/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/u', '', $clean) ?? '';
        $clean = trim(mb_substr($clean, 0, 500));

        return $clean !== '' ? $clean : self::DEFAULT_MESSAGE;
    }
}
