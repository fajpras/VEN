<?php

namespace App\Models;

use App\Enums\StatusUndangan;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Support\Carbon;

class Undangan extends Model
{
    public $timestamps = false;

    public const MENIT_BUKA_SEBELUM_JADWAL = 15;

    protected $table = 'undangan';
    protected $primaryKey = 'id_undangan';

    protected $hidden = ['tautan'];

    protected $fillable = [
        'id_pengguna',
        'id_ruangan',
        'status',
        'waktu',
        'durasi_menit',
        'catatan',
        'alasan',
        'dibatalkan_pada',
        'dibatalkan_oleh',
        'tautan',
        'kadaluarsa_pada',
        'pengingat_dikirim_pada',
    ];

    protected function casts(): array
    {
        return [
            'waktu'                  => 'datetime',
            'durasi_menit'           => 'integer',
            'dibatalkan_pada'        => 'datetime',
            'kadaluarsa_pada'        => 'datetime',
            'pengingat_dikirim_pada' => 'datetime',
            'created_at'             => 'datetime',
        ];
    }

    public function statusEnum(): StatusUndangan
    {
        return StatusUndangan::tryFrom((string) $this->status) ?? StatusUndangan::Diproses;
    }

    /**
     * Jendela masuk dibuka 15 menit sebelum jadwal dimulai (UTC).
     */
    public function jendelaMasukMulai(): ?Carbon
    {
        return $this->waktu?->copy()->subMinutes(self::MENIT_BUKA_SEBELUM_JADWAL);
    }

    /**
     * Jendela masuk berakhir pada jadwal + durasi sesi (UTC).
     */
    public function jendelaMasukBerakhir(): ?Carbon
    {
        if (! $this->waktu) {
            return null;
        }

        return $this->waktu->copy()->addMinutes($this->durasi_menit ?: 30);
    }

    public function dalamJendelaMasuk(?Carbon $sekarang = null): bool
    {
        if ($this->status !== StatusUndangan::Disetujui->value) {
            return false;
        }

        $mulai = $this->jendelaMasukMulai();
        $berakhir = $this->jendelaMasukBerakhir();
        if (! $mulai || ! $berakhir) {
            return false;
        }

        $now = $sekarang ?? now();

        return $now->betweenIncluded($mulai, $berakhir);
    }

    public function bisaDimasukiSekarang(?Carbon $sekarang = null): bool
    {
        return $this->dalamJendelaMasuk($sekarang) && ! $this->sudahKadaluarsa();
    }

    /**
     * Batas berlaku sesi ruang privat: akhir hari jadwal atau akhir jendela sesi (bila melintasi 00:00 UTC).
     */
    public function batasKadaluarsa(): ?Carbon
    {
        $akhirHari = $this->waktu?->copy()->endOfDay();
        $akhirJendela = $this->jendelaMasukBerakhir();

        if ($this->kadaluarsa_pada) {
            if ($akhirJendela && $akhirJendela->greaterThan($this->kadaluarsa_pada)) {
                return $akhirJendela;
            }

            return $this->kadaluarsa_pada;
        }

        if ($akhirHari && $akhirJendela) {
            return $akhirJendela->greaterThan($akhirHari) ? $akhirJendela : $akhirHari;
        }

        return $akhirHari ?? $akhirJendela;
    }

    public function sudahKadaluarsa(): bool
    {
        $batas = $this->batasKadaluarsa();

        return $batas !== null && now()->greaterThan($batas);
    }

    public function pengguna(): BelongsTo
    {
        return $this->belongsTo(Pengguna::class, 'id_pengguna', 'id_pengguna');
    }

    public function ruangan(): BelongsTo
    {
        return $this->belongsTo(Ruangan::class, 'id_ruangan', 'id_ruangan');
    }

    public function sesiTokens(): HasMany
    {
        return $this->hasMany(SesiRuanganToken::class, 'id_undangan', 'id_undangan');
    }
}
