<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\SoftDeletes;

class Pameran extends Model
{
    use HasUuids, SoftDeletes;

    public $timestamps = false;

    protected $table = 'pameran';
    protected $primaryKey = 'id_pameran';
    protected $keyType = 'string';
    public $incrementing = false;

    protected $fillable = ['id_pengguna', 'id_model', 'judul', 'warna', 'banner', 'tipe'];

    protected function casts(): array
    {
        return [
            'created_at' => 'datetime',
            'updated_at' => 'datetime',
            'deleted_at' => 'datetime',
        ];
    }

    public function pengguna(): BelongsTo
    {
        return $this->belongsTo(Pengguna::class, 'id_pengguna', 'id_pengguna');
    }

    public function model3d(): BelongsTo
    {
        return $this->belongsTo(Model3D::class, 'id_model', 'id_model');
    }

    public function ruangan(): HasMany
    {
        return $this->hasMany(Ruangan::class, 'id_pameran', 'id_pameran');
    }

    public function karya(): HasMany
    {
        return $this->hasMany(Karya::class, 'id_pameran', 'id_pameran');
    }

    public function objek(): HasMany
    {
        return $this->hasMany(Objek::class, 'id_pameran', 'id_pameran');
    }

    public function scopeAktifPemilik(Builder $query): Builder
    {
        return $query->whereHas('pengguna', fn (Builder $u) => $u->where('status', 'aktif'));
    }
}