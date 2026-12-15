<?php

namespace App\Services;

use Illuminate\Validation\ValidationException;

class ProfanityFilter
{
    private const LEET_MAP = [
        '0' => 'o',
        '1' => 'i',
        '3' => 'e',
        '4' => 'a',
        '5' => 's',
        '7' => 't',
        '@' => 'a',
        '$' => 's',
    ];

    /**
     * Memeriksa apakah teks mengandung kata kasar/jorok (termasuk variasi leetspeak).
     *
     * @param string|null ...$texts Teks yang ingin diperiksa (judul, deskripsi, dll)
     * @return bool True jika terdeteksi kata terlarang, false jika bersih.
     */
    public static function containsProfanity(?string ...$texts): bool
    {
        $bannedWords = config('exhibition_templates.banned_words', []);
        if (empty($bannedWords)) {
            return false;
        }

        $words = [];
        foreach ($bannedWords as $word) {
            $w = trim(mb_strtolower((string) $word));
            if ($w !== '') {
                $words[] = $w;
            }
        }
        if ($words === []) {
            return false;
        }

        $pattern = '/\b(?:' . implode('|', array_map(fn (string $w) => preg_quote($w, '/'), $words)) . ')\b/iu';

        foreach ($texts as $text) {
            if ($text === null || trim($text) === '') {
                continue;
            }

            $raw = mb_strtolower($text);
            if (preg_match($pattern, $raw)) {
                return true;
            }

            // Normalisasi karakter leetspeak (mis. anj1ng, g0blok) & simbol pemisah berulang
            $leet = strtr($raw, self::LEET_MAP);
            if (preg_match($pattern, $leet)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Memvalidasi peta field => teks dan melempar ValidationException (422) per field
     * bila ditemukan kata kasar, jorok, atau tidak pantas.
     *
     * @param array<string, string|null> $fields
     */
    public static function ensureClean(array $fields, ?string $message = null): void
    {
        $errors = [];
        $pesan = $message ?: __('api.profanity_detected');

        foreach ($fields as $field => $value) {
            if (self::containsProfanity($value)) {
                $errors[$field] = [$pesan];
            }
        }

        if ($errors !== []) {
            throw ValidationException::withMessages($errors);
        }
    }
}
