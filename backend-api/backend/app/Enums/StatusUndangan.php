<?php

namespace App\Enums;

enum StatusUndangan: string
{
    case Diproses   = 'diproses';
    case Disetujui  = 'disetujui';
    case Ditolak    = 'ditolak';
    case Dibatalkan = 'dibatalkan';

    /**
     * State machine transisi status undangan ruang privat:
     * - diproses   -> disetujui | ditolak | dibatalkan
     * - disetujui  -> dibatalkan
     * - ditolak    -> (terminal)
     * - dibatalkan -> (terminal)
     */
    public function bisaTransisiKe(self $target): bool
    {
        return match ($this) {
            self::Diproses   => in_array($target, [self::Disetujui, self::Ditolak, self::Dibatalkan], true),
            self::Disetujui  => $target === self::Dibatalkan,
            self::Ditolak,
            self::Dibatalkan => false,
        };
    }

    public function label(): string
    {
        return match ($this) {
            self::Diproses   => 'Menunggu Persetujuan',
            self::Disetujui  => 'Disetujui',
            self::Ditolak    => 'Ditolak',
            self::Dibatalkan => 'Dibatalkan',
        };
    }
}
