<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Support\Carbon;
use Illuminate\Support\Str;

class SesiRuanganToken extends Model
{
    protected $table = 'sesi_ruangan_tokens';
    protected $primaryKey = 'id_token';

    protected $fillable = [
        'id_undangan',
        'id_ruangan',
        'id_pengguna',
        'token_hash',
        'berlaku_hingga',
        'dicabut_pada',
        'digunakan_pada',
    ];

    protected function casts(): array
    {
        return [
            'berlaku_hingga' => 'datetime',
            'dicabut_pada'   => 'datetime',
            'digunakan_pada' => 'datetime',
        ];
    }

    public function undangan(): BelongsTo
    {
        return $this->belongsTo(Undangan::class, 'id_undangan', 'id_undangan');
    }

    public function ruangan(): BelongsTo
    {
        return $this->belongsTo(Ruangan::class, 'id_ruangan', 'id_ruangan');
    }

    public function pengguna(): BelongsTo
    {
        return $this->belongsTo(Pengguna::class, 'id_pengguna', 'id_pengguna');
    }

    public function masihAktif(): bool
    {
        return $this->dicabut_pada === null && now()->lessThanOrEqualTo($this->berlaku_hingga);
    }

    /**
     * Terbitkan token sesi masuk jangka pendek (terikat user + undangan + ruangan).
     * Token lama milik user pada sesi yang sama dicabut agar hanya 1 sesi aktif per perangkat.
     *
     * @return array{token: string, record: self}
     */
    public static function terbitkan(Undangan $undangan, Pengguna $pengguna): array
    {
        self::where('id_undangan', $undangan->id_undangan)
            ->where('id_pengguna', $pengguna->id_pengguna)
            ->whereNull('dicabut_pada')
            ->update(['dicabut_pada' => now()]);

        $plain = 'pst_'.Str::random(48);
        $batasSesi = $undangan->jendelaMasukBerakhir() ?? now()->addMinutes(30);
        // Token berumur pendek: maksimal 30 menit atau sampai akhir sesi (mana lebih cepat).
        $berlakuHingga = now()->addMinutes(30)->min($batasSesi);
        if ($berlakuHingga->lte(now())) {
            $berlakuHingga = now()->addMinutes(5);
        }

        $record = self::create([
            'id_undangan'    => $undangan->id_undangan,
            'id_ruangan'     => $undangan->id_ruangan,
            'id_pengguna'    => $pengguna->id_pengguna,
            'token_hash'     => hash('sha256', $plain),
            'berlaku_hingga' => $berlakuHingga,
        ]);

        return [
            'token'  => $plain,
            'record' => $record,
        ];
    }

    public static function validasi(string $plainToken, int $idRuangan, string $idPengguna): ?self
    {
        $hash = hash('sha256', trim($plainToken));

        $record = self::with('undangan')
            ->where('token_hash', $hash)
            ->where('id_ruangan', $idRuangan)
            ->where('id_pengguna', $idPengguna)
            ->whereNull('dicabut_pada')
            ->first();

        if (! $record || ! $record->masihAktif()) {
            return null;
        }

        if (! $record->undangan || $record->undangan->status !== 'disetujui') {
            return null;
        }

        if ($record->digunakan_pada === null) {
            $record->forceFill(['digunakan_pada' => now()])->save();
        }

        return $record;
    }

    public static function cabutUntukUndangan(int $idUndangan): int
    {
        return self::where('id_undangan', $idUndangan)
            ->whereNull('dicabut_pada')
            ->update(['dicabut_pada' => now()]);
    }
}
