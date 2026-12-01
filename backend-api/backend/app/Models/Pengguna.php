<?php

namespace App\Models;

use App\Services\Crypto\LayananEnkripsi;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Concerns\HasUuids;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\SoftDeletes;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Illuminate\Notifications\Notifiable;
use Illuminate\Support\Carbon;
use Laravel\Sanctum\HasApiTokens;

class Pengguna extends Authenticatable
{
    use HasApiTokens, HasFactory, HasUuids, Notifiable, SoftDeletes;

    protected $table = 'pengguna';

    protected $primaryKey = 'id_pengguna';

    protected $keyType = 'string';

    public $incrementing = false;

    protected $fillable = [
        'nama', 'nama_panggilan', 'kata_sandi', 'deskripsi', 'google_id',
        'email', 'nomor_hp', 'foto_profil', 'role', 'status', 'onboarding_selesai',
    ];

    protected $hidden = ['kata_sandi', 'google_id', 'google_id_bidx', 'role'];

    protected $attributes = ['status' => 'aktif'];

    protected function casts(): array
    {
        return [
            'kata_sandi' => 'hashed',
            'onboarding_selesai' => 'boolean',
            'created_at' => 'datetime',
            'updated_at' => 'datetime',
            'deleted_at' => 'datetime',
        ];
    }

    /**
     * google_id disimpan sebagai ciphertext AES-256-GCM; accessor mengembalikan
     * nilai asli, mutator mengenkripsi sekaligus mengisi blind index untuk lookup.
     */
    protected function googleId(): Attribute
    {
        return Attribute::make(
            get: fn (?string $nilai): ?string => $this->layananEnkripsi()->dekripsi($nilai),
            set: function (?string $nilai): array {
                $layanan = $this->layananEnkripsi();

                return [
                    'google_id' => $layanan->enkripsi($nilai),
                    'google_id_bidx' => $layanan->blindIndex($nilai),
                ];
            },
        );
    }

    private function layananEnkripsi(): LayananEnkripsi
    {
        return app(LayananEnkripsi::class);
    }

    public function getAuthPasswordName(): string
    {
        return 'kata_sandi';
    }

    public function isAdmin(): bool
    {
        return $this->role === 'admin';
    }

    public function resetKataSandi(): HasMany
    {
        return $this->hasMany(ResetKataSandi::class, 'id_pengguna', 'id_pengguna');
    }

    public function sanksi(): HasMany
    {
        return $this->hasMany(SanksiAkun::class, 'id_pengguna', 'id_pengguna');
    }

    public function fcmTokens(): HasMany
    {
        return $this->hasMany(FcmToken::class, 'id_pengguna', 'id_pengguna');
    }

    public function kategori(): BelongsToMany
    {
        return $this->belongsToMany(Kategori::class, 'pengguna_kategori', 'id_pengguna', 'id_kategori')
            ->using(PenggunaKategori::class)
            ->withPivot('bobot');
    }

    public function pameran(): HasMany
    {
        return $this->hasMany(Pameran::class, 'id_pengguna', 'id_pengguna');
    }

    public function karya(): HasMany
    {
        return $this->hasMany(Karya::class, 'id_pengguna', 'id_pengguna');
    }

    public function undangan(): HasMany
    {
        return $this->hasMany(Undangan::class, 'id_pengguna', 'id_pengguna');
    }

    public function logAktivitas(): HasMany
    {
        return $this->hasMany(LogAktivitas::class, 'id_pengguna', 'id_pengguna');
    }

    public function logKeamanan(): HasMany
    {
        return $this->hasMany(LogKeamanan::class, 'id_pengguna', 'id_pengguna');
    }

    public function sanksiAktif(): ?SanksiAkun
    {
        return $this->sanksi()
            ->where('mulai', '<=', now())
            ->where(fn ($q) => $q->whereNull('berakhir')->orWhere('berakhir', '>', now()))
            ->orderByRaw("jenis_sanksi = 'diblokir' desc")
            ->latest('id_sanksi')
            ->first();
    }

    public function sinkronStatusSanksi(): void
    {
        $sanksi = $this->sanksiAktif();

        $status = match ($sanksi?->jenis_sanksi) {
            'diblokir' => 'nonaktifkan',
            'ditangguhkan' => 'ditangguhkan',
            default => 'aktif',
        };

        if ($this->status !== $status) {
            $this->forceFill(['status' => $status])->save();
        }

        if ($sanksi) {
            $this->tokens()->delete();
        }
    }

    public function cekAksesLogin(): ?string
    {
        if ($sanksi = $this->sanksiAktif()) {
            $this->sinkronStatusSanksi();

            if ($sanksi->berakhir) {
                $until = Carbon::parse($sanksi->berakhir)->translatedFormat('d M Y H:i');

                return __('api.auth.account_suspended_until', [
                    'until' => $until,
                    'reason' => $sanksi->alasan,
                ]);
            }

            return __('api.auth.account_suspended_permanent', [
                'reason' => $sanksi->alasan,
            ]);
        }

        if ($this->status !== 'aktif') {
            $this->forceFill(['status' => 'aktif'])->saveQuietly();
        }

        return null;
    }

    /**
     * Detail terstruktur sanksi aktif untuk ditampilkan pada dialog suspensi klien mobile.
     *
     * @return array<string, mixed>|null
     */
    public function detailSanksiAktif(): ?array
    {
        $sanksi = $this->sanksiAktif();
        if (! $sanksi) {
            return null;
        }

        $berakhir = $sanksi->berakhir ? Carbon::parse($sanksi->berakhir) : null;

        return [
            'jenis_sanksi' => $sanksi->jenis_sanksi,
            'alasan' => $sanksi->alasan,
            'mulai' => $sanksi->mulai ? Carbon::parse($sanksi->mulai)->toIso8601String() : null,
            'berakhir' => $berakhir?->toIso8601String(),
            'berakhir_teks' => $berakhir?->translatedFormat('d M Y H:i'),
            'permanen' => $berakhir === null || $sanksi->jenis_sanksi === 'diblokir',
        ];
    }
}
