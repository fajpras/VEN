<?php

namespace App\Http\Controllers\Pengguna;

use App\Enums\StatusUndangan;
use App\Http\Controllers\Controller;
use App\Http\Requests\BatalUndanganRequest;
use App\Http\Requests\TanggapiUndanganRequest;
use App\Mail\UndanganDitanggapiMail;
use App\Mail\UndanganMasukMail;
use App\Models\Karya;
use App\Models\Pameran;
use App\Models\Ruangan;
use App\Models\SesiRuanganToken;
use App\Models\Undangan;
use App\Notifications\NotifikasiUndanganPrivat;
use App\Services\Livekit\LayananTokenVoice;
use App\Services\Pameran\PenyusunRoomDto;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Gate;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\URL;
use Illuminate\Support\Str;
use Illuminate\Validation\Rule;

class DiskusiController extends Controller
{
    public function index(Request $request)
    {
        $request->validate([
            'status'  => ['nullable', Rule::in(['diproses', 'disetujui', 'ditolak', 'dibatalkan'])],
            'sebagai' => ['nullable', Rule::in(['pengundang', 'penyelenggara'])],
        ]);

        $id = $request->user()->id_pengguna;

        $undangan = Undangan::with([
            'ruangan.pameran:id_pameran,judul,id_pengguna,banner',
            'ruangan.pameran.pengguna:id_pengguna,nama,nama_panggilan,foto_profil',
            'pengguna:id_pengguna,nama,nama_panggilan,foto_profil',
        ])
            ->when(
                $request->query('sebagai') === 'penyelenggara',
                fn ($q) => $q->whereHas('ruangan.pameran', fn ($p) => $p->where('id_pengguna', $id)),
                fn ($q) => $q->where('id_pengguna', $id),
            )
            ->when($request->filled('status'), fn ($q) => $q->where('status', $request->query('status')))
            ->latest('id_undangan')
            ->paginate(24);

        $undangan->getCollection()->transform(function (Undangan $item) {
            $item->setAttribute('jendela_mulai', $item->jendelaMasukMulai()?->toIso8601String());
            $item->setAttribute('jendela_berakhir', $item->jendelaMasukBerakhir()?->toIso8601String());
            $item->setAttribute('bisa_masuk', $item->bisaDimasukiSekarang());

            return $item;
        });

        return $this->ok($undangan);
    }

    /**
     * Riwayat pengajuan & undangan Ruang Privat (paginated) dengan filter status & peran.
     * Menghormati hak akses: pengguna hanya melihat data di mana ia menjadi pengaju atau pemilik pameran.
     */
    public function riwayat(Request $request)
    {
        $request->validate([
            'status'   => ['nullable', Rule::in(['diproses', 'disetujui', 'ditolak', 'dibatalkan'])],
            'peran'    => ['nullable', Rule::in(['pengundang', 'penyelenggara', 'pengunjung', 'kreator'])],
            'per_page' => ['nullable', 'integer', 'min:1', 'max:50'],
        ]);

        $id = (string) $request->user()->id_pengguna;
        $peran = $request->query('peran');
        $perPage = (int) $request->integer('per_page', 20);

        $query = Undangan::with([
            'ruangan.pameran:id_pameran,judul,id_pengguna,banner',
            'ruangan.pameran.pengguna:id_pengguna,nama,nama_panggilan,foto_profil',
            'pengguna:id_pengguna,nama,nama_panggilan,foto_profil',
        ]);

        if (in_array($peran, ['penyelenggara', 'kreator'], true)) {
            $query->whereHas('ruangan.pameran', fn ($p) => $p->where('id_pengguna', $id));
        } elseif (in_array($peran, ['pengundang', 'pengunjung'], true)) {
            $query->where('id_pengguna', $id);
        } else {
            $query->where(function ($q) use ($id) {
                $q->where('id_pengguna', $id)
                    ->orWhereHas('ruangan.pameran', fn ($p) => $p->where('id_pengguna', $id));
            });
        }

        if ($request->filled('status')) {
            $query->where('status', $request->query('status'));
        }

        $paginated = $query->latest('waktu')->latest('id_undangan')->paginate($perPage);

        $items = $paginated->getCollection()->map(function (Undangan $u) use ($id) {
            $pameran = $u->ruangan?->pameran;
            $isKreator = $pameran && hash_equals((string) $pameran->id_pengguna, $id);
            $pihakLain = $isKreator ? $u->pengguna : $pameran?->pengguna;

            return [
                'id_undangan'    => $u->id_undangan,
                'id_ruangan'     => $u->id_ruangan,
                'id_pameran'     => $pameran?->id_pameran,
                'judul_pameran'  => $pameran?->judul ?? 'Pameran VEN',
                'banner_pameran' => $pameran?->banner ? URL::to($pameran->banner) : null,
                'peran_saya'     => $isKreator ? 'kreator' : 'pengunjung',
                'pihak_lain'     => [
                    'id_pengguna'    => $pihakLain?->id_pengguna,
                    'nama'           => $pihakLain?->nama_panggilan ?: ($pihakLain?->nama ?? 'Pengguna'),
                    'foto_profil'    => $pihakLain?->foto_profil,
                ],
                'status'         => $u->status,
                'waktu'          => $u->waktu?->toIso8601String(),
                'waktu_wib'      => $u->waktu?->copy()->setTimezone('Asia/Jakarta')->format('d M Y, H:i') . ' WIB',
                'durasi_menit'   => (int) ($u->durasi_menit ?? 30),
                'catatan'        => $u->catatan,
                'alasan'         => $u->alasan,
                'bisa_masuk'     => $u->bisaDimasukiSekarang(),
            ];
        })->values();

        return $this->ok([
            'data'         => $items,
            'current_page' => $paginated->currentPage(),
            'last_page'    => $paginated->lastPage(),
            'total'        => $paginated->total(),
        ], 'Riwayat pengajuan ruang privat berhasil dimuat.');
    }

    /**
     * Daftar sesi privat disetujui yang sedang berlangsung atau akan segera dimulai
     * (untuk kartu pintasan "Ruang Privat" di slider Pameran & tab Jadwal).
     */
    public function sesiAktif(Request $request)
    {
        $user = $request->user();
        $id = (string) $user->id_pengguna;

        $sesi = Undangan::with([
            'ruangan.pameran:id_pameran,judul,id_pengguna,banner,warna',
            'ruangan.pameran.pengguna:id_pengguna,nama,nama_panggilan,foto_profil',
            'pengguna:id_pengguna,nama,nama_panggilan,foto_profil',
        ])
            ->where('status', StatusUndangan::Disetujui->value)
            ->where(function ($q) use ($id) {
                $q->where('id_pengguna', $id)
                    ->orWhereHas('ruangan.pameran', fn ($p) => $p->where('id_pengguna', $id));
            })
            ->where(function ($q) {
                $q->whereNull('kadaluarsa_pada')
                    ->orWhere('kadaluarsa_pada', '>', now());
            })
            ->orderBy('waktu')
            ->get()
            ->filter(function (Undangan $u) {
                $akhir = $u->jendelaMasukBerakhir();

                return $u->ruangan && $u->ruangan->pameran && $akhir && $akhir->greaterThanOrEqualTo(now());
            })
            ->values()
            ->map(function (Undangan $u) use ($id) {
                $pameran = $u->ruangan->pameran;
                $isCreator = hash_equals((string) $pameran->id_pengguna, $id);
                $bisaMasuk = $u->bisaDimasukiSekarang();

                if ($bisaMasuk && $u->pengingat_dikirim_pada === null) {
                    $u->forceFill(['pengingat_dikirim_pada' => now()])->save();
                    if ($u->pengguna) {
                        NotifikasiUndanganPrivat::kirimSekali(
                            $u->pengguna,
                            NotifikasiUndanganPrivat::EVENT_PENGINGAT_SESI,
                            $u,
                        );
                    }
                    if ($pameran->pengguna) {
                        NotifikasiUndanganPrivat::kirimSekali(
                            $pameran->pengguna,
                            NotifikasiUndanganPrivat::EVENT_PENGINGAT_SESI,
                            $u,
                        );
                    }
                }

                return [
                    'id_undangan'      => $u->id_undangan,
                    'id_ruangan'       => $u->id_ruangan,
                    'id_pameran'       => $pameran->id_pameran,
                    'judul_pameran'    => $pameran->judul,
                    'banner_pameran'   => $pameran->banner,
                    'waktu'            => $u->waktu?->toIso8601String(),
                    'waktu_wib'        => $u->waktu?->copy()->timezone('Asia/Jakarta')->format('d M Y, H:i').' WIB',
                    'durasi_menit'     => $u->durasi_menit ?? 30,
                    'jendela_mulai'    => $u->jendelaMasukMulai()?->toIso8601String(),
                    'jendela_berakhir' => $u->jendelaMasukBerakhir()?->toIso8601String(),
                    'bisa_masuk'       => $bisaMasuk,
                    'peran'            => $isCreator ? 'creator' : 'visitor',
                    'status'           => $u->status,
                    'catatan'          => $u->catatan,
                ];
            });

        return $this->ok($sesi);
    }

    public function store(Request $request)
    {
        $validated = $request->validate([
            'id_ruangan'   => ['nullable', 'integer', Rule::exists('ruangan', 'id_ruangan')->where('jenis', 'privat')],
            'id_pameran'   => ['nullable', 'string', 'exists:pameran,id_pameran'],
            'id_karya'     => ['nullable', 'string', 'exists:karya,id_karya'],
            'waktu'        => ['required', 'date', 'after:now'],
            'durasi_menit' => ['nullable', 'integer', Rule::in([30, 45, 60])],
            'catatan'      => ['required', 'string', 'min:5', 'max:255'],
        ]);

        if (empty($validated['id_ruangan']) && empty($validated['id_pameran']) && empty($validated['id_karya'])) {
            return $this->error('Target pameran atau ruangan harus disertakan.', 422);
        }

        $user = $request->user();

        if (! empty($validated['id_ruangan'])) {
            $ruangan = Ruangan::with('pameran.pengguna')->findOrFail($validated['id_ruangan']);
        } elseif (! empty($validated['id_pameran'])) {
            $pameran = Pameran::with('pengguna')->findOrFail($validated['id_pameran']);
            $ruangan = Ruangan::firstOrCreate(
                ['id_pameran' => $pameran->id_pameran, 'jenis' => 'privat']
            );
            $ruangan->setRelation('pameran', $pameran);
        } else {
            $karya = Karya::with('pameran.pengguna')->findOrFail($validated['id_karya']);

            if (hash_equals((string) $karya->id_pengguna, (string) $user->id_pengguna)) {
                return $this->error('Anda tidak perlu mengundang diri sendiri pada karya Anda.', 422);
            }

            $pameranKarya = $karya->pameran;
            if ($pameranKarya && hash_equals((string) $pameranKarya->id_pengguna, (string) $user->id_pengguna)) {
                $pameranKarya = null;
            }

            $pameran = $pameranKarya
                ?: Pameran::with('pengguna')->where('id_pengguna', $karya->id_pengguna)->latest('id_pameran')->first();

            if (! $pameran) {
                return $this->notFound('Pemilik karya belum memiliki ruang pameran untuk diskusi privat.');
            }

            $ruangan = Ruangan::firstOrCreate(
                ['id_pameran' => $pameran->id_pameran, 'jenis' => 'privat']
            );
            $ruangan->setRelation('pameran', $pameran);
        }

        if (! $ruangan->pameran) {
            return $this->notFound('Pameran tidak tersedia.');
        }

        if (hash_equals((string) $ruangan->pameran->id_pengguna, (string) $user->id_pengguna)) {
            return $this->error('Anda tidak perlu mengundang diri sendiri ke pameran Anda.', 422);
        }

        $sudahAda = Undangan::where('id_pengguna', $user->id_pengguna)
            ->where('id_ruangan', $ruangan->id_ruangan)
            ->whereIn('status', [StatusUndangan::Diproses->value, StatusUndangan::Disetujui->value])
            ->where(function ($q) {
                $q->whereNull('kadaluarsa_pada')
                    ->orWhere('kadaluarsa_pada', '>', now());
            })
            ->exists();

        if ($sudahAda) {
            return $this->error('Anda sudah memiliki undangan aktif untuk ruangan ini.', 409);
        }

        $undangan = Undangan::forceCreate([
            'id_pengguna'  => $user->id_pengguna,
            'id_ruangan'   => $ruangan->id_ruangan,
            'waktu'        => $validated['waktu'],
            'durasi_menit' => (int) ($validated['durasi_menit'] ?? 30),
            'catatan'      => trim($validated['catatan']),
            'status'       => StatusUndangan::Diproses->value,
        ]);

        $undangan->load([
            'ruangan.pameran:id_pameran,judul,id_pengguna,banner',
            'ruangan.pameran.pengguna:id_pengguna,nama,nama_panggilan,email,foto_profil',
            'pengguna:id_pengguna,nama,nama_panggilan,email,foto_profil',
        ]);

        $this->kirimEmailUndanganMasuk($undangan);

        if ($pemilik = $undangan->ruangan?->pameran?->pengguna) {
            NotifikasiUndanganPrivat::kirimSekali(
                $pemilik,
                NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBUAT,
                $undangan,
            );
        }

        return $this->created($undangan, 'Undangan diskusi diajukan.');
    }

    public function show(Request $request, Undangan $undangan)
    {
        $undangan->loadMissing('ruangan.pameran');
        abort_unless(Gate::forUser($request->user())->allows('view', $undangan), 403, 'Anda tidak berhak melihat undangan ini.');

        return $this->ok($undangan->load(['ruangan.pameran:id_pameran,judul,id_pengguna', 'pengguna:id_pengguna,nama,nama_panggilan,foto_profil']));
    }

    public function status(Request $request, Undangan $undangan)
    {
        $undangan->loadMissing('ruangan.pameran');
        abort_unless(Gate::forUser($request->user())->allows('view', $undangan), 403, 'Anda tidak berhak melihat undangan ini.');

        return $this->ok([
            'id_undangan'      => $undangan->id_undangan,
            'status'           => $undangan->status,
            'waktu'            => $undangan->waktu,
            'durasi_menit'     => $undangan->durasi_menit ?? 30,
            'tautan'           => $undangan->status === StatusUndangan::Disetujui->value ? $undangan->tautan : null,
            'deep_link'        => $undangan->status === StatusUndangan::Disetujui->value && $undangan->tautan ? 'ven://diskusi/'.$undangan->tautan : null,
            'jendela_mulai'    => $undangan->jendelaMasukMulai()?->toIso8601String(),
            'jendela_berakhir' => $undangan->jendelaMasukBerakhir()?->toIso8601String(),
            'bisa_masuk'       => $undangan->bisaDimasukiSekarang(),
            'kadaluarsa_pada'  => $undangan->batasKadaluarsa(),
            'sudah_kadaluarsa' => $undangan->sudahKadaluarsa(),
        ]);
    }

    public function tanggapi(TanggapiUndanganRequest $request, Undangan $undangan)
    {
        $undangan->loadMissing('ruangan.pameran');
        abort_unless(Gate::forUser($request->user())->allows('respond', $undangan), 403, 'Hanya pemilik pameran yang dapat menanggapi undangan ini.');

        $validated = $request->validated();
        $targetStatus = StatusUndangan::from($validated['status']);

        $hasil = DB::transaction(function () use ($undangan, $validated, $targetStatus) {
            $locked = Undangan::with(['ruangan.pameran', 'pengguna'])
                ->whereKey($undangan->id_undangan)
                ->lockForUpdate()
                ->firstOrFail();

            if (! $locked->statusEnum()->bisaTransisiKe($targetStatus)) {
                return ['error' => 'Undangan ini sudah ditanggapi atau tidak dapat diubah statusnya.', 'code' => 409];
            }

            if ($locked->waktu && $locked->waktu->lte(now())) {
                return ['error' => 'Jadwal undangan sudah lewat.', 'code' => 409];
            }

            if ($targetStatus === StatusUndangan::Disetujui) {
                $locked->forceFill([
                    'status'          => StatusUndangan::Disetujui->value,
                    'tautan'          => Str::random(32),
                    'kadaluarsa_pada' => $locked->waktu?->copy()->endOfDay() ?? now()->endOfDay(),
                ])->save();

                return ['undangan' => $locked->fresh(['ruangan.pameran', 'pengguna']), 'message' => 'Undangan disetujui.'];
            }

            $locked->forceFill([
                'status' => StatusUndangan::Ditolak->value,
                'alasan' => $validated['alasan'] ?? $validated['catatan'] ?? null,
            ])->save();

            return ['undangan' => $locked->fresh(['ruangan.pameran', 'pengguna']), 'message' => 'Undangan ditolak.'];
        });

        if (isset($hasil['error'])) {
            return $this->error($hasil['error'], $hasil['code']);
        }

        $this->kirimEmailHasilTanggapan($hasil['undangan']);

        $undanganFinal = $hasil['undangan'];
        $undanganFinal->loadMissing('ruangan.pameran.pengguna', 'pengguna');
        if ($targetStatus === StatusUndangan::Disetujui) {
            if ($pengaju = $undanganFinal->pengguna) {
                NotifikasiUndanganPrivat::kirimSekali(
                    $pengaju,
                    NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DISETUJUI,
                    $undanganFinal,
                );
            }
            if ($pemilik = $undanganFinal->ruangan?->pameran?->pengguna) {
                NotifikasiUndanganPrivat::kirimSekali(
                    $pemilik,
                    NotifikasiUndanganPrivat::EVENT_UNDANGAN_DITERIMA,
                    $undanganFinal,
                );
            }
        } else {
            if ($pengaju = $undanganFinal->pengguna) {
                NotifikasiUndanganPrivat::kirimSekali(
                    $pengaju,
                    NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DITOLAK,
                    $undanganFinal,
                    $undanganFinal->alasan,
                );
            }
        }

        return $this->ok($hasil['undangan'], $hasil['message']);
    }

    /**
     * Membatalkan pengajuan/sesi ruang privat (pengaju atau pemilik pameran)
     * serta langsung mencabut seluruh token sesi aktif agar tidak bisa dipakai lagi.
     */
    public function batal(BatalUndanganRequest $request, Undangan $undangan)
    {
        $undangan->loadMissing('ruangan.pameran');
        abort_unless(Gate::forUser($request->user())->allows('cancel', $undangan), 403, 'Anda tidak berhak membatalkan undangan ini.');

        $validated = $request->validated();
        $user = $request->user();

        $hasil = DB::transaction(function () use ($undangan, $validated, $user) {
            $locked = Undangan::with(['ruangan.pameran', 'pengguna'])
                ->whereKey($undangan->id_undangan)
                ->lockForUpdate()
                ->firstOrFail();

            if (! $locked->statusEnum()->bisaTransisiKe(StatusUndangan::Dibatalkan)) {
                return ['error' => 'Undangan dengan status saat ini tidak dapat dibatalkan.', 'code' => 409];
            }

            $locked->forceFill([
                'status'          => StatusUndangan::Dibatalkan->value,
                'alasan'          => $validated['alasan'] ?? $locked->alasan,
                'dibatalkan_pada' => now(),
                'dibatalkan_oleh' => $user->id_pengguna,
            ])->save();

            SesiRuanganToken::cabutUntukUndangan($locked->id_undangan);

            return ['undangan' => $locked->fresh(['ruangan.pameran', 'pengguna'])];
        });

        if (isset($hasil['error'])) {
            return $this->error($hasil['error'], $hasil['code']);
        }

        $undanganBatal = $hasil['undangan'];
        $undanganBatal->loadMissing('ruangan.pameran.pengguna', 'pengguna');
        $pemilik = $undanganBatal->ruangan?->pameran?->pengguna;
        $pengaju = $undanganBatal->pengguna;
        $penerimaBatal = ($pemilik && ! hash_equals((string) $pemilik->id_pengguna, (string) $user->id_pengguna))
            ? $pemilik
            : (($pengaju && ! hash_equals((string) $pengaju->id_pengguna, (string) $user->id_pengguna)) ? $pengaju : null);

        if ($penerimaBatal) {
            NotifikasiUndanganPrivat::kirimSekali(
                $penerimaBatal,
                NotifikasiUndanganPrivat::EVENT_PENGAJUAN_DIBATALKAN,
                $undanganBatal,
                $undanganBatal->alasan,
            );
        }

        return $this->ok($hasil['undangan'], 'Undangan ruang privat dibatalkan.');
    }

    /**
     * Masuk langsung ke ruang privat tanpa lobby/waiting-approval:
     * Server memvalidasi status disetujui + dalam jendela waktu (H-15 menit s/d jadwal+durasi)
     * + pengguna terdaftar di sesi (host atau pengaju), lalu menerbitkan token sesi jangka pendek.
     */
    public function masuk(Request $request, Undangan $undangan, PenyusunRoomDto $penyusun)
    {
        $undangan->loadMissing('ruangan.pameran');
        abort_unless(Gate::forUser($request->user())->allows('enter', $undangan), 403, 'Anda tidak terdaftar pada sesi ruang privat ini.');

        $user = $request->user();

        $hasil = DB::transaction(function () use ($undangan, $user) {
            $locked = Undangan::with(['ruangan.pameran', 'pengguna'])
                ->whereKey($undangan->id_undangan)
                ->lockForUpdate()
                ->firstOrFail();

            if (! $locked->ruangan || ! $locked->ruangan->pameran) {
                return ['error' => 'Ruangan pameran tidak ditemukan.', 'code' => 404];
            }

            if ($locked->status === StatusUndangan::Dibatalkan->value) {
                return ['error' => 'Sesi ruang privat telah dibatalkan.', 'code' => 410];
            }

            if ($locked->status === StatusUndangan::Ditolak->value) {
                return ['error' => 'Pengajuan ruang privat ini ditolak.', 'code' => 403];
            }

            if ($locked->status !== StatusUndangan::Disetujui->value) {
                return ['error' => 'Pengajuan belum disetujui oleh pemilik pameran.', 'code' => 403];
            }

            if ($locked->sudahKadaluarsa()) {
                return ['error' => 'Sesi ruang privat telah berakhir.', 'code' => 410];
            }

            $mulai = $locked->jendelaMasukMulai();
            $berakhir = $locked->jendelaMasukBerakhir();
            $sekarang = now();

            if ($mulai && $sekarang->lt($mulai)) {
                $bukaWib = $mulai->copy()->timezone('Asia/Jakarta')->format('d M Y, H:i').' WIB';

                return ['error' => "Sesi belum dimulai. Pintu masuk dibuka mulai {$bukaWib}.", 'code' => 403];
            }

            if ($berakhir && $sekarang->gt($berakhir)) {
                return ['error' => 'Waktu sesi ruang privat telah berakhir.', 'code' => 410];
            }

            $issued = SesiRuanganToken::terbitkan($locked, $user);

            return [
                'undangan' => $locked,
                'token'    => $issued['token'],
                'record'   => $issued['record'],
            ];
        });

        if (isset($hasil['error'])) {
            return $this->error($hasil['error'], $hasil['code']);
        }

        /** @var Undangan $locked */
        $locked = $hasil['undangan'];
        $pameran = $locked->ruangan->pameran;
        $isCreator = hash_equals((string) $pameran->id_pengguna, (string) $user->id_pengguna);

        $dto = $penyusun->susun(
            $pameran,
            $user,
            isPublic: false,
            roomId: 'ruangan-'.$locked->id_ruangan,
        );

        return $this->ok([
            'session_token'    => $hasil['token'],
            'expires_at'       => $hasil['record']->berlaku_hingga->toIso8601String(),
            'id_undangan'      => $locked->id_undangan,
            'room_id'          => (string) $locked->id_ruangan,
            'exhibition_id'    => (string) $pameran->id_pameran,
            'exhibition_title' => $pameran->judul,
            'user_id'          => (string) $user->id_pengguna,
            'display_name'     => $user->nama_panggilan ?: $user->nama,
            'role'             => $isCreator ? 'creator' : 'visitor',
            'mode'             => 'private',
            'can_voice'        => true,
            'room_dto'         => $dto,
        ], 'Akses ruang privat terverifikasi.');
    }

    /**
     * Akses ruang privat via tautan (`ven://diskusi/{token}`) TANPA sistem lobby/waiting-approval.
     * Hanya pemilik pameran, pengaju yang sudah disetujui, atau admin yang diizinkan.
     */
    public function aksesTautan(Request $request, string $token)
    {
        $undangan = Undangan::with(['ruangan.pameran', 'pengguna'])
            ->where('tautan', $token)
            ->first();

        if (! $undangan || ! $undangan->ruangan || ! $undangan->ruangan->pameran) {
            return $this->notFound('Tautan diskusi privat tidak ditemukan.');
        }

        if ($undangan->status === StatusUndangan::Dibatalkan->value) {
            return $this->error('Sesi ruang privat telah dibatalkan.', 410);
        }

        if ($undangan->status !== StatusUndangan::Disetujui->value) {
            return $this->error('Pengajuan ruang privat belum disetujui.', 403);
        }

        if ($undangan->sudahKadaluarsa()) {
            return $this->error('Tautan sesi diskusi telah berakhir.', 410);
        }

        $user = $request->user();
        $pameran = $undangan->ruangan->pameran;
        $isHost = hash_equals((string) $pameran->id_pengguna, (string) $user->id_pengguna);
        $isPengajuAsli = hash_equals((string) $undangan->id_pengguna, (string) $user->id_pengguna);

        if (! $isHost && ! $isPengajuAsli && ! $user->isAdmin()) {
            return $this->error('Anda tidak terdaftar pada sesi ruang privat ini. Ajukan undangan terlebih dahulu.', 403);
        }

        return $this->ok([
            'id_undangan'      => $undangan->id_undangan,
            'id_ruangan'       => $undangan->id_ruangan,
            'id_pameran'       => $pameran->id_pameran,
            'judul_pameran'    => $pameran->judul,
            'waktu'            => $undangan->waktu,
            'durasi_menit'     => $undangan->durasi_menit ?? 30,
            'tautan'           => $undangan->tautan,
            'deep_link'        => 'ven://diskusi/'.$undangan->tautan,
            'jendela_mulai'    => $undangan->jendelaMasukMulai()?->toIso8601String(),
            'jendela_berakhir' => $undangan->jendelaMasukBerakhir()?->toIso8601String(),
            'bisa_masuk'       => $undangan->bisaDimasukiSekarang(),
            'kadaluarsa_pada'  => $undangan->batasKadaluarsa(),
            'is_host'          => $isHost,
            'status_akses'     => 'langsung',
        ]);
    }

    /**
     * Token Voice Chat — EKSKLUSIF hanya untuk ruang privat aktif & peserta terdaftar.
     */
    public function voiceToken(Request $request, Ruangan $ruangan, LayananTokenVoice $voice)
    {
        $ruangan->loadMissing('pameran');

        abort_unless($ruangan->pameran, 404);

        if ($ruangan->jenis !== 'privat') {
            return $this->error('Voice chat hanya tersedia di ruangan privat.', 403);
        }

        $cek = $this->verifikasiAksesRuanganPrivat($request, $ruangan, 'Anda tidak memiliki sesi diskusi aktif di ruangan ini.');
        if ($cek !== true) {
            return $cek;
        }

        if (! $voice->terkonfigurasi()) {
            return $this->error('Layanan voice chat belum dikonfigurasi.', 503);
        }

        $sesi = $voice->sesiDiskusi($ruangan, $request->user(), $request->integer('undangan') ?: null);
        if (! $sesi) {
            return $this->error('Anda tidak memiliki sesi diskusi aktif di ruangan ini.', 403);
        }

        return $this->ok($sesi);
    }

    public function roomDto(Request $request, Ruangan $ruangan, PenyusunRoomDto $penyusun)
    {
        $ruangan->loadMissing('pameran');

        abort_unless($ruangan->pameran, 404);

        $sessionToken = (string) ($request->header('X-Session-Token') ?? $request->query('session_token', ''));
        if ($sessionToken !== '') {
            $valid = SesiRuanganToken::validasi($sessionToken, (int) $ruangan->id_ruangan, (string) $request->user()->id_pengguna);
            if (! $valid) {
                return $this->error('Token sesi masuk tidak valid, kedaluwarsa, atau telah dicabut.', 401);
            }
        } else {
            $cek = $this->verifikasiAksesRuanganPrivat($request, $ruangan, 'Anda tidak berhak mengakses ruangan ini.');
            if ($cek !== true) {
                return $cek;
            }
        }

        $dto = $penyusun->susun(
            $ruangan->pameran,
            $request->user(),
            isPublic: false,
            roomId: 'ruangan-'.$ruangan->id_ruangan,
        );

        return response()->json($dto);
    }

    /**
     * Memastikan user berhak mengakses ruang privat (baik RoomDto maupun Voice Chat)
     * dan sesi masih aktif (disetujui & belum kadaluarsa).
     *
     * @return true|\Illuminate\Http\JsonResponse
     */
    private function verifikasiAksesRuanganPrivat(
        Request $request,
        Ruangan $ruangan,
        string $pesanDitolak = 'Anda tidak berhak mengakses ruangan ini.'
    ): mixed {
        $user = $request->user();
        $isHost = hash_equals((string) $ruangan->pameran->id_pengguna, (string) $user->id_pengguna);

        $undanganDisetujui = Undangan::query()
            ->where('id_ruangan', $ruangan->id_ruangan)
            ->where('status', StatusUndangan::Disetujui->value)
            ->latest('id_undangan')
            ->get();

        $adaYangAktif = $undanganDisetujui->contains(fn (Undangan $u) => ! $u->sudahKadaluarsa());

        if ($undanganDisetujui->isNotEmpty() && ! $adaYangAktif && ! $user->isAdmin()) {
            return $this->error('Sesi ruang privat telah berakhir.', 410);
        }

        if ($isHost || $user->isAdmin()) {
            return true;
        }

        $pesertaAsli = $undanganDisetujui->contains(
            fn (Undangan $u) => ! $u->sudahKadaluarsa() && hash_equals((string) $u->id_pengguna, (string) $user->id_pengguna)
        );

        if ($pesertaAsli) {
            return true;
        }

        return $this->error($pesanDitolak, 403);
    }

    private function kirimEmailUndanganMasuk(Undangan $undangan): void
    {
        $emailPemilik = $undangan->ruangan?->pameran?->pengguna?->email;
        if (! $emailPemilik) {
            return;
        }

        $batasLink = $undangan->waktu?->copy()->endOfDay() ?? now()->addDays(7);
        $urlSetujui = URL::temporarySignedRoute('undangan.web.tanggapi', $batasLink, [
            'undangan' => $undangan->id_undangan,
            'aksi'     => 'setujui',
        ]);
        $urlTolak = URL::temporarySignedRoute('undangan.web.tanggapi', $batasLink, [
            'undangan' => $undangan->id_undangan,
            'aksi'     => 'tolak',
        ]);

        try {
            Mail::to($emailPemilik)->send(new UndanganMasukMail($undangan, $urlSetujui, $urlTolak));
        } catch (\Throwable $e) {
            Log::warning('Gagal mengirim email UndanganMasukMail: '.$e->getMessage());
        }
    }

    private function kirimEmailHasilTanggapan(Undangan $undangan): void
    {
        $emailPengaju = $undangan->pengguna?->email;
        if (! $emailPengaju) {
            return;
        }

        $deepLink = $undangan->status === StatusUndangan::Disetujui->value && $undangan->tautan
            ? 'ven://diskusi/'.$undangan->tautan
            : null;

        try {
            Mail::to($emailPengaju)->send(new UndanganDitanggapiMail($undangan, $deepLink));
        } catch (\Throwable $e) {
            Log::warning('Gagal mengirim email UndanganDitanggapiMail: '.$e->getMessage());
        }
    }
}
