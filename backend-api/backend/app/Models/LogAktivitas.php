<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class LogAktivitas extends Model
{
    public const JENIS = [
        'pameran', 'karya', 'model', 'profil', 'pengguna',
        'ruangan', 'undangan', 'kategori', 'objek', 'sanksi',
    ];

    /**
     * Daftar aksi aktivitas yang dicatat oleh sistem:
     * - 'tambah'     : Pembuatan entitas/data baru
     * - 'ubah'       : Pembaruan atau modifikasi data
     * - 'hapus'      : Penghapusan data (soft delete atau delete)
     * - 'pulih'      : Pemulihan data yang sempat dihapus (soft-delete restore)
     * - 'lihat'      : Pengaksesan/pemeriksaan data sensitif
     * - 'registrasi' : Pendaftaran akun pengguna baru
     */
    public const AKSI = ['tambah', 'lihat', 'ubah', 'hapus', 'pulih', 'registrasi'];

    public $timestamps = false;

    protected $table = 'log_aktivitas';

    protected $primaryKey = 'id_log';

    protected $fillable = [
        'id_request', 'id_pengguna', 'entitas', 'jenis', 'aksi', 'endpoint', 'method', 'status_kode', 'status', 'pesan', 'ip_address', 'user_agent', 'waktu',
    ];

    protected function casts(): array
    {
        return [
            'status_kode' => 'integer',
            'waktu'       => 'datetime',
        ];
    }

    protected static function booted(): void
    {
        static::updating(fn () => false);
        static::deleting(fn () => false);
    }

    public function pengguna(): BelongsTo
    {
        return $this->belongsTo(Pengguna::class, 'id_pengguna', 'id_pengguna');
    }
}
