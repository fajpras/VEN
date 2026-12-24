<?php

namespace App\Http\Controllers\Pengguna;

use App\Http\Controllers\Controller;
use App\Mail\AkunDinonaktifkanMail;
use App\Models\FcmToken;
use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\PenggunaPublik;
use App\Enums\TujuanOtp;
use App\Http\Requests\Profil\GantiEmailRequest;
use App\Http\Requests\Profil\KirimOtpGantiEmailRequest;
use App\Services\LogSistem;
use App\Services\Otp\LayananOtp;
use App\Services\ProfanityFilter;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Mail;
use Illuminate\Support\Facades\Storage;
use Illuminate\Validation\Rule;
use Illuminate\Validation\Rules\Password;

class ProfilController extends Controller
{
    public function __construct(private readonly LayananOtp $layananOtp) {}

    /**
     * Mengembalikan profil publik pengguna terautentikasi dari view/model PenggunaPublik.
     */
    public function show(Request $request)
    {
        $user = $request->user();
        $publik = PenggunaPublik::find($user->id_pengguna);

        LogSistem::lihat(
            'profil',
            $user->nama_panggilan ? "@{$user->nama_panggilan}" : $user->nama,
            'akses /api/profil'
        );

        return $this->ok($publik ?? $user);
    }

    /**
     * Memperbarui nama, nama_panggilan unik, deskripsi, atau URL foto_profil HTTPS pengguna terautentikasi.
     */
    public function update(Request $request)
    {
        $pengguna = $request->user();

        $validated = $request->validate([
            'nama' => ['sometimes', 'required', 'string', 'max:30'],
            'nama_panggilan' => [
                'sometimes',
                'required',
                'string',
                'min:3',
                'max:30',
                'regex:/^[A-Za-z0-9._]+$/',
                Rule::unique('pengguna', 'nama_panggilan')->ignore($pengguna->id_pengguna, 'id_pengguna'),
            ],
            'deskripsi' => ['nullable', 'string', 'max:150'],
            'foto_profil' => ['nullable', 'url:https', 'max:255'],
        ], [
            'nama.required' => 'Nama wajib diisi.',
            'nama.max' => 'Nama maksimal 30 karakter.',
            'nama_panggilan.required' => 'Username wajib diisi.',
            'nama_panggilan.min' => 'Username minimal 3 karakter.',
            'nama_panggilan.max' => 'Username maksimal 30 karakter.',
            'nama_panggilan.regex' => 'Username hanya boleh berisi huruf, angka, titik, dan garis bawah.',
            'nama_panggilan.unique' => 'Username sudah digunakan.',
            'deskripsi.max' => 'Deskripsi maksimal 150 karakter.',
        ]);

        ProfanityFilter::ensureClean([
            'nama' => $validated['nama'] ?? null,
            'nama_panggilan' => $validated['nama_panggilan'] ?? null,
            'deskripsi' => $validated['deskripsi'] ?? null,
        ]);

        $pengguna->forceFill($validated)->save();

        return $this->ok($pengguna, 'Profil diperbarui.');
    }

    /**
     * Mengunggah foto profil baru ke disk public, memperbarui URL lengkap pada pengguna,
     * dan menghapus berkas foto profil lama jika tersimpan lokal.
     */
    public function updateFoto(Request $request): JsonResponse
    {
        $pengguna = $request->user();

        $request->validate([
            'foto' => ['required', 'file', 'max:5120', 'mimes:jpg,jpeg,png,webp'],
        ]);

        $urlLama = $pengguna->getRawOriginal('foto_profil');
        $pathBaru = $request->file('foto')->store('foto-profil', 'public');

        $pengguna->forceFill([
            'foto_profil' => $request->getSchemeAndHttpHost() . '/storage/' . $pathBaru,
        ])->save();

        $pathLama = $this->pathDariUrl($urlLama);
        if ($pathLama && Storage::disk('public')->exists($pathLama)) {
            Storage::disk('public')->delete($pathLama);
        }

        return $this->ok($pengguna->fresh(), 'Foto profil diperbarui.');
    }

    /**
     * Mengekstrak path relatif di bawah `/storage/` dari URL foto profil tersimpan.
     */
    private function pathDariUrl(?string $url): ?string
    {
        if (! $url) {
            return null;
        }

        $penanda = '/storage/';
        $posisi = strpos($url, $penanda);

        return $posisi === false ? null : substr($url, $posisi + strlen($penanda));
    }

    /**
     * Memverifikasi kata sandi saat ini (jika ada), menerbitkan OTP ganti email ke alamat baru,
     * dan mencatat log aktivitas pengguna.
     */
    public function kirimOtpGantiEmail(KirimOtpGantiEmailRequest $request): JsonResponse
    {
        $pengguna = $request->user();

        if ($pengguna->kata_sandi && ! Hash::check((string) $request->validated('kata_sandi'), $pengguna->kata_sandi)) {
            return $this->error(__('api.profile.wrong_password'), 422);
        }

        $this->layananOtp->terbitkan(TujuanOtp::GantiEmail, $request->validated('email_baru'), $pengguna->id_pengguna);

        LogSistem::aktivitas(
            entitas: $pengguna->nama,
            jenis: 'profil',
            pesan: 'Kode verifikasi OTP untuk pengiriman email baru telah dikirim',
            status: 'berhasil',
            idPengguna: $pengguna->id_pengguna,
            aksi: 'ubah',
        );

        return $this->ok(null, __('api.profile.otp_sent_new_email'));
    }

    /**
     * Memverifikasi OTP ganti email lalu memperbarui alamat email akun (409 jika sudah terpakai).
     */
    public function gantiEmail(GantiEmailRequest $request): JsonResponse
    {
        $pengguna = $request->user();
        $data = $request->validated();

        $this->layananOtp->verifikasi(TujuanOtp::GantiEmail, $data['email_baru'], $data['otp'], $pengguna->id_pengguna);

        try {
            $pengguna->forceFill(['email' => $data['email_baru']])->save();
        } catch (UniqueConstraintViolationException) {
            return $this->error(__('api.profile.email_taken'), 409);
        }

        return $this->ok($pengguna->fresh(), __('api.profile.email_updated'));
    }

    /**
     * Memperbarui kata sandi pengguna setelah memverifikasi kata sandi saat ini (jika ada),
     * mencabut token Sanctum perangkat lain selain sesi aktif, dan mencatat log aktivitas.
     */
    public function updatePassword(Request $request)
    {
        $pengguna = $request->user();

        $validated = $request->validate([

            'kata_sandi_saat_ini' => [Rule::requiredIf((bool) $pengguna->kata_sandi), 'nullable', 'string'],
            'kata_sandi' => ['required', 'string', 'max:72', 'different:kata_sandi_saat_ini', Password::min(8)->letters()->numbers()],
        ]);

        if ($pengguna->kata_sandi && ! Hash::check($validated['kata_sandi_saat_ini'], $pengguna->kata_sandi)) {
            return $this->error(__('api.profile.wrong_current_password'), 422);
        }

        $pengguna->forceFill(['kata_sandi' => $validated['kata_sandi']])->saveQuietly();
        $pengguna->tokens()->where('id', '!=', $pengguna->currentAccessToken()?->id)->delete();

        LogSistem::aktivitas(
            entitas: $pengguna->nama,
            jenis: 'profil',
            pesan: 'Kata sandi berhasil diubah',
            status: 'berhasil',
            idPengguna: $pengguna->id_pengguna,
            aksi: 'ubah',
        );

        return $this->ok(null, __('api.profile.password_updated'));
    }

    /**
     * Menonaktifkan sementara (mencabut seluruh token Sanctum dan FCM lalu mengirim email pemberitahuan)
     * atau mengaktifkan kembali status akun setelah memverifikasi kata sandi saat ini.
     */
    public function updateStatus(Request $request)
    {
        $pengguna = $request->user();

        $validated = $request->validate([
            'status' => ['required', 'in:aktif,nonaktifkan'],
            'kata_sandi' => [Rule::requiredIf((bool) $pengguna->kata_sandi), 'nullable', 'string', 'max:72'],
        ]);

        if ($pengguna->kata_sandi && ! Hash::check((string) ($validated['kata_sandi'] ?? ''), $pengguna->kata_sandi)) {
            LogSistem::aktivitas(
                entitas: $pengguna->nama,
                jenis: 'profil',
                pesan: 'Gagal menonaktifkan akun: kata sandi salah',
                status: 'gagal',
                idPengguna: $pengguna->id_pengguna,
                aksi: 'ubah',
            );

            return $this->error('Kata sandi yang Anda masukkan salah.', 422);
        }

        if ($validated['status'] === 'nonaktifkan') {
            $pengguna->forceFill(['status' => 'nonaktifkan'])->saveQuietly();
            $pengguna->tokens()->delete();
            FcmToken::where('id_pengguna', $pengguna->id_pengguna)->delete();

            LogSistem::aktivitas(
                entitas: $pengguna->nama,
                jenis: 'profil',
                pesan: 'Akun dinonaktifkan sementara oleh pemilik akun',
                status: 'berhasil',
                idPengguna: $pengguna->id_pengguna,
                aksi: 'ubah',
            );

            $this->kirimEmailNonaktif($pengguna);

            return $this->ok(null, 'Akun Anda telah dinonaktifkan. Masuk kembali kapan saja untuk mengaktifkan.');
        }

        if ($pengguna->status !== 'aktif') {
            $pengguna->forceFill(['status' => 'aktif'])->saveQuietly();

            LogSistem::aktivitas(
                entitas: $pengguna->nama,
                jenis: 'profil',
                pesan: 'Status akun diubah menjadi aktif',
                status: 'berhasil',
                idPengguna: $pengguna->id_pengguna,
                aksi: 'ubah',
            );
        }

        return $this->ok($pengguna->fresh(), 'Akun sudah aktif.');
    }

    /**
     * Mengirim email pemberitahuan penonaktifan akun secara aman tanpa menggagalkan respons utama jika gagal.
     */
    private function kirimEmailNonaktif(Pengguna $pengguna): void
    {
        try {
            Mail::to($pengguna->email)->send(new AkunDinonaktifkanMail($pengguna->nama));
        } catch (\Throwable $kesalahan) {
            report($kesalahan);
        }
    }

    /**
     * Mengambil daftar kategori minat pengguna yang diurutkan berdasarkan bobot pivot tertinggi.
     */
    public function minat(Request $request)
    {
        return $this->ok($request->user()->kategori()->orderByPivot('bobot', 'desc')->get());
    }

    /**
     * Daftar seluruh kategori yang dapat dipilih pengguna.
     */
    public function kategoriTersedia(): JsonResponse
    {
        return $this->ok(
            Kategori::query()
                ->orderBy('id_kategori')
                ->get(['id_kategori', 'kategori'])
        );
    }

    /**
     * Ganti seluruh minat pengguna. Array kosong dipakai tombol "Maybe later"
     * dan tetap menandai onboarding selesai agar tidak ditampilkan berulang.
     */
    public function updateMinat(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'kategori' => ['present', 'array', 'max:50'],
            'kategori.*.id_kategori' => ['required', 'integer', 'distinct', 'exists:kategori,id_kategori'],
            'kategori.*.bobot' => ['required', 'numeric', 'min:0', 'max:1'],
        ]);

        $pengguna = $request->user();

        $sync = collect($validated['kategori'])
            ->keyBy('id_kategori')
            ->map(fn (array $item): array => ['bobot' => $item['bobot']])
            ->all();

        DB::transaction(function () use ($pengguna, $sync): void {
            $pengguna->kategori()->sync($sync);
            $pengguna->forceFill(['onboarding_selesai' => true])->save();
        });

        $jumlah = count($validated['kategori']);
        $pesan = $jumlah > 0
            ? "Memperbarui minat kategori ({$jumlah} kategori dipilih)"
            : 'Melewati pemilihan minat kategori (onboarding selesai)';

        LogSistem::aktivitas(
            entitas: $pengguna->nama,
            jenis: 'kategori',
            pesan: $pesan,
            status: 'berhasil',
            idPengguna: $pengguna->id_pengguna,
            aksi: 'ubah',
        );

        return $this->ok(
            $pengguna->kategori()->orderByPivot('bobot', 'desc')->get(),
            'Minat kategori disimpan.'
        );
    }

    /**
     * Menghapus satu kategori minat dari akun pengguna dan mencatat perubahan ke log aktivitas.
     */
    public function destroyMinat(Request $request, Kategori $kategori): JsonResponse
    {
        $pengguna = $request->user();
        $pengguna->kategori()->detach($kategori->id_kategori);

        LogSistem::aktivitas(
            entitas: $pengguna->nama,
            jenis: 'kategori',
            pesan: "Menghapus minat kategori #{$kategori->id_kategori} \"{$kategori->kategori}\"",
            status: 'berhasil',
            idPengguna: $pengguna->id_pengguna,
            aksi: 'hapus',
        );

        return $this->ok(null, 'Minat kategori dihapus.');
    }

    /**
     * Mengambil detail profil publik pengguna lain beserta karya dan pamerannya.
     * Data sensitif (email, google_id, role) tidak pernah diekspos.
     */
    public function detailPengguna(Pengguna $pengguna): JsonResponse
    {
        if ($pengguna->status !== 'aktif') {
            return $this->notFound('Pengguna tidak ditemukan.');
        }

        LogSistem::lihat(
            'profil',
            $pengguna->nama_panggilan ? "@{$pengguna->nama_panggilan}" : $pengguna->nama,
            'detail profil publik'
        );

        $karya = Karya::where('id_pengguna', $pengguna->id_pengguna)
            ->with(['kategori'])
            ->latest('created_at')
            ->get();

        $pameran = Pameran::where('id_pengguna', $pengguna->id_pengguna)
            ->with(['model3d'])
            ->latest('created_at')
            ->orderByDesc('id_pameran')
            ->get();

        return $this->ok([
            'pengguna' => [
                'id_pengguna' => $pengguna->id_pengguna,
                'nama' => $pengguna->nama,
                'nama_panggilan' => $pengguna->nama_panggilan,
                'foto_profil' => $pengguna->foto_profil,
                'deskripsi' => $pengguna->deskripsi,
                'post_count' => $karya->count(),
                'exhibit_count' => $pameran->count(),
                'kategori' => $pengguna->kategori()->get(['kategori.id_kategori', 'kategori.kategori']),
            ],
            'karya' => $karya,
            'pameran' => $pameran,
        ]);
    }
}
