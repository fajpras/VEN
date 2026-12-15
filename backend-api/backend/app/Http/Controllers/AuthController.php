<?php

namespace App\Http\Controllers;

use App\Enums\TujuanOtp;
use App\Exceptions\KesalahanOtp;
use App\Http\Requests\Auth\KirimOtpRegistrasiRequest;
use App\Http\Requests\Auth\LupaKataSandiRequest;
use App\Http\Requests\Auth\RegistrasiRequest;
use App\Http\Requests\Auth\ResetKataSandiRequest;
use App\Http\Requests\Auth\VerifikasiOtpLupaKataSandiRequest;
use App\Models\Pengguna;
use App\Models\PenggunaPublik;
use App\Services\Crypto\LayananEnkripsi;
use App\Services\LogSistem;
use App\Services\Otp\LayananOtp;
use App\Services\ProfanityFilter;
use Illuminate\Auth\Events\Failed;
use Illuminate\Auth\Events\Login;
use Illuminate\Auth\Events\Logout;
use Illuminate\Auth\Events\PasswordReset;
use Illuminate\Database\UniqueConstraintViolationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Arr;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Facades\Http;
use Illuminate\Support\Str;
use Illuminate\Validation\ValidationException;
use Laravel\Sanctum\PersonalAccessToken;
use Laravel\Socialite\Facades\Socialite;
use Throwable;

class AuthController extends Controller
{
    public function __construct(
        private readonly LayananOtp $layananOtp,
        private readonly LayananEnkripsi $enkripsi,
    ) {}

    /**
     * Mengirim OTP pendaftaran ke email baru setelah memastikan email belum terdaftar.
     */
    public function kirimOtpRegistrasi(KirimOtpRegistrasiRequest $request): JsonResponse
    {
        $email = $request->validated('email');

        if (Pengguna::where('email', $email)->exists()) {
            throw ValidationException::withMessages([
                'email' => [__('api.auth.email_already_registered')],
            ]);
        }

        $this->layananOtp->terbitkan(TujuanOtp::Registrasi, $email);

        return $this->ok(null, __('api.auth.register_otp_sent'));
    }

    /**
     * Memverifikasi OTP registrasi, membuat akun pengguna baru (409 jika duplikat),
     * lalu mengembalikan payload pengguna beserta token akses Sanctum.
     */
    public function register(RegistrasiRequest $request): JsonResponse
    {
        $data = $request->validated();
        ProfanityFilter::ensureClean([
            'nama' => $data['nama'] ?? null,
            'nama_panggilan' => $data['nama_panggilan'] ?? null,
        ]);

        $this->layananOtp->verifikasi(TujuanOtp::Registrasi, $data['email'], $data['otp']);

        try {
            $pengguna = Pengguna::create(Arr::except($data, ['otp']));
        } catch (UniqueConstraintViolationException) {
            return $this->error(__('api.auth.email_or_username_taken'), 409);
        }

        return $this->created($this->withToken($pengguna), __('api.auth.register_success'));
    }

    /**
     * Mengautentikasi pengguna via email atau nama_panggilan dan kata sandi,
     * menyamakan waktu respons saat akun tidak ditemukan, lalu memproses sesi via masuk().
     */
    public function login(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'identitas' => ['required', 'string', 'max:254'],
            'kata_sandi' => ['required', 'string', 'max:72'],
        ]);

        $identitas = trim($validated['identitas']);
        $pengguna = str_contains($identitas, '@')
            ? Pengguna::where('email', Str::lower($identitas))->first()
            : Pengguna::where('nama_panggilan', $identitas)->first();

        if (! $pengguna || ! $pengguna->kata_sandi || ! Hash::check($validated['kata_sandi'], $pengguna->kata_sandi)) {
            if (! $pengguna) {
                // Samakan waktu respons dengan kasus pengguna ditemukan agar tidak membocorkan keberadaan akun.
                Hash::make($validated['kata_sandi']);
            }

            event(new Failed('sanctum', $pengguna, ['identitas' => '[disamarkan]']));

            return $this->error(__('api.auth.invalid_credentials'), 401);
        }

        return $this->masuk($pengguna, __('api.auth.login_success'));
    }

    /**
     * Menghapus token FCM pengguna (tanpa menggagalkan proses jika koneksi/tabel tak tersedia),
     * mencabut token Sanctum saat ini, dan memicu event Logout.
     */
    public function logout(Request $request): JsonResponse
    {
        $pengguna = $request->user();

        // Hapus token FCM milik pengguna agar tidak menerima notifikasi setelah logout
        try {
            $conn = config('database.connections.mysql_user') && ! app()->runningUnitTests()
                ? 'mysql_user'
                : config('database.default');
            \App\Models\FcmToken::on($conn)
                ->where('id_pengguna', $pengguna->id_pengguna)
                ->delete();
        } catch (\Throwable) {
            // Jangan gagalkan logout bila tabel/koneksi sekunder tidak tersedia
        }

        $pengguna->currentAccessToken()->delete();

        event(new Logout('sanctum', $pengguna));

        return $this->ok(null, __('api.auth.logout_success'));
    }

    /**
     * Memperpanjang masa berlaku token Sanctum aktif selama 30 hari pada koneksi mysql
     * dan mengembalikan data profil publik terbaru.
     */
    public function refresh(Request $request): JsonResponse
    {
        $pengguna = $request->user();
        $tokenModel = $pengguna->currentAccessToken();
        $expiresAt = now()->addDays(30);

        if ($tokenModel instanceof PersonalAccessToken) {
            $tokenModel->setConnection('mysql');
            $tokenModel->forceFill(['expires_at' => $expiresAt])->save();
        }

        $penggunaPublik = PenggunaPublik::find($pengguna->id_pengguna);

        return $this->ok([
            'token' => (string) ($request->bearerToken() ?? ''),
            'expires_at' => $expiresAt->copy()->utc()->toIso8601String(),
            'pengguna' => $penggunaPublik ?? $pengguna->fresh(),
        ], 'Sesi diperpanjang.');
    }

    /**
     * Mendaftarkan akun baru menggunakan token OAuth Google yang terverifikasi,
     * mengecek duplikasi google_id_bidx atau email (409), dan membuat username unik.
     */
    public function registerGoogle(Request $request): JsonResponse
    {
        $google = $this->profilGoogle($request);

        if ($google instanceof JsonResponse) {
            return $google;
        }

        $sudahAda = Pengguna::where('google_id_bidx', $this->enkripsi->blindIndex($google['sub']))
            ->orWhere('email', $google['email'])
            ->exists();

        if ($sudahAda) {
            return $this->error(__('api.auth.google_already_registered'), 409);
        }

        $pengguna = Pengguna::create([
            'nama' => mb_substr($google['name'] ?: 'Pengguna', 0, 30),
            'nama_panggilan' => $this->buatUsernameGoogle($google['email']),
            'email' => $google['email'],
            'google_id' => $google['sub'],
            'foto_profil' => $google['picture'],
        ]);

        event(new Login('sanctum', $pengguna, false));

        return $this->created($this->withToken($pengguna), 'Registrasi Google berhasil.');
    }

    /**
     * Masuk menggunakan akun Google berdasarkan google_id_bidx atau email terdaftar,
     * melengkapi google_id/foto_profil bila belum tersimpan, lalu menerbitkan sesi.
     */
    public function loginGoogle(Request $request): JsonResponse
    {
        $google = $this->profilGoogle($request);

        if ($google instanceof JsonResponse) {
            return $google;
        }

        $pengguna = Pengguna::where('google_id_bidx', $this->enkripsi->blindIndex($google['sub']))->first()
            ?? Pengguna::where('email', $google['email'])->first();

        if (! $pengguna) {
            return $this->notFound(__('api.auth.google_not_registered'));
        }

        if (! $pengguna->google_id) {
            $pengguna->forceFill([
                'google_id' => $google['sub'],
                'foto_profil' => $pengguna->foto_profil ?: $google['picture'],
            ])->save();
        }

        return $this->masuk($pengguna, 'Login Google berhasil.');
    }

    /**
     * Mengirim OTP reset kata sandi pertama kali ke email pengguna terdaftar.
     */
    public function lupaKataSandi(LupaKataSandiRequest $request): JsonResponse
    {
        return $this->terbitkanOtpLupaKataSandi($request->validated('email'), 'api.auth.forgot_otp_sent');
    }

    /**
     * Mengirim ulang OTP reset kata sandi ke email pengguna terdaftar.
     */
    public function kirimUlangOtpLupaKataSandi(LupaKataSandiRequest $request): JsonResponse
    {
        return $this->terbitkanOtpLupaKataSandi($request->validated('email'), 'api.auth.forgot_otp_resent');
    }

    /**
     * Memeriksa keabsahan OTP reset kata sandi tanpa mengonsumsinya dan mengembalikan sisa masa berlaku.
     */
    public function verifikasiOtpLupaKataSandi(VerifikasiOtpLupaKataSandiRequest $request): JsonResponse
    {
        $data = $request->validated();
        ProfanityFilter::ensureClean([
            'nama' => $data['nama'] ?? null,
            'nama_panggilan' => $data['nama_panggilan'] ?? null,
        ]);
        $pengguna = Pengguna::where('email', $data['email'])->first();

        if (! $pengguna) {
            throw KesalahanOtp::tidakValid();
        }

        $otp = $this->layananOtp->periksaTanpaKonsumsi(
            TujuanOtp::ResetKataSandi,
            $data['email'],
            $data['otp'],
            $pengguna->id_pengguna,
        );

        return $this->ok([
            'sisa_berlaku_detik' => max(0, $otp->expired_at->getTimestamp() - now()->getTimestamp()),
        ], __('api.auth.forgot_otp_valid'));
    }

    /**
     * Menerbitkan OTP reset kata sandi untuk email terdaftar beserta info cooldown dan masa berlaku.
     */
    private function terbitkanOtpLupaKataSandi(string $email, string $pesanKey): JsonResponse
    {
        $pengguna = Pengguna::where('email', $email)->first();

        if (! $pengguna) {
            throw ValidationException::withMessages([
                'email' => [__('api.auth.email_not_registered')],
            ]);
        }

        $this->layananOtp->terbitkan(TujuanOtp::ResetKataSandi, $email, $pengguna->id_pengguna);

        return $this->ok([
            'cooldown_detik' => TujuanOtp::ResetKataSandi->jedaKirimUlangDetik(),
            'berlaku_menit' => TujuanOtp::ResetKataSandi->masaBerlakuMenit(),
        ], __($pesanKey));
    }

    /**
     * Memverifikasi OTP, memperbarui kata sandi akun, mencabut seluruh token sesi aktif,
     * serta mencatat log aktivitas dan memicu event PasswordReset.
     */
    public function resetKataSandi(ResetKataSandiRequest $request): JsonResponse
    {
        $data = $request->validated();
        ProfanityFilter::ensureClean([
            'nama' => $data['nama'] ?? null,
            'nama_panggilan' => $data['nama_panggilan'] ?? null,
        ]);
        $pengguna = Pengguna::where('email', $data['email'])->first();

        if (! $pengguna) {
            throw KesalahanOtp::tidakValid();
        }

        $this->layananOtp->verifikasi(TujuanOtp::ResetKataSandi, $data['email'], $data['otp'], $pengguna->id_pengguna);

        $pengguna->forceFill(['kata_sandi' => $data['kata_sandi']])->saveQuietly();
        $pengguna->tokens()->delete();

        LogSistem::aktivitas(
            entitas: $pengguna->nama,
            jenis: 'profil',
            pesan: 'Kata sandi akun diatur ulang via lupa sandi',
            status: 'berhasil',
            idPengguna: $pengguna->id_pengguna,
            aksi: 'ubah',
        );

        event(new PasswordReset($pengguna));

        return $this->ok(null, 'Kata sandi berhasil diubah. Silakan login kembali.');
    }

    /**
     * Memeriksa sanksi/akses login (403 jika ditolak dan dicatat ke log keamanan),
     * mengaktifkan kembali akun nonaktif, mencabut sesi lama (single-session), lalu menerbitkan token baru.
     */
    private function masuk(Pengguna $pengguna, string $pesan): JsonResponse
    {
        $statusAwal = $pengguna->status;

        if ($alasan = $pengguna->cekAksesLogin()) {
            $detailSanksi = $pengguna->detailSanksiAktif();
            $jenisSanksi = $detailSanksi['jenis_sanksi'] ?? 'sanksi';
            $alasanSanksi = $detailSanksi['alasan'] ?? 'pelanggaran kebijakan';
            $pesanAudit = sprintf(
                'Otentikasi ditolak oleh kontrol akses akun: @%s memiliki sanksi aktif (%s; alasan: %s).',
                $pengguna->nama_panggilan ?: $pengguna->email,
                $jenisSanksi,
                $alasanSanksi,
            );

            LogSistem::keamanan('login_ditolak', $pesanAudit, 403, $pengguna->id_pengguna);

            return response()->json([
                'message' => $alasan,
                'sanksi' => $detailSanksi,
            ], 403);
        }

        if ($statusAwal === 'nonaktifkan' && $pengguna->status === 'aktif') {
            LogSistem::aktivitas(
                entitas: $pengguna->nama,
                jenis: 'profil',
                pesan: 'Status akun diubah menjadi aktif (login kembali)',
                status: 'berhasil',
                idPengguna: $pengguna->id_pengguna,
                aksi: 'ubah',
            );
        }

        // Single-session security: jika akun sedang aktif di perangkat lain,
        // cabut seluruh token lama agar perangkat sebelumnya otomatis logout.
        $sesiAktifSebelumnya = $pengguna->tokens()->count();
        if ($sesiAktifSebelumnya > 0) {
            $pengguna->tokens()->delete();

            LogSistem::keamanan(
                'sesi_digantikan',
                sprintf(
                    'Login baru untuk @%s mencabut %d sesi aktif sebelumnya (single-session enforcement).',
                    $pengguna->nama_panggilan ?: $pengguna->email,
                    $sesiAktifSebelumnya,
                ),
                200,
                $pengguna->id_pengguna,
            );
        }

        event(new Login('sanctum', $pengguna, false));

        return $this->ok($this->withToken($pengguna), $pesan);
    }

    /**
     * Menyusun payload respons autentikasi berisi profil publik dan token Sanctum berumur 30 hari.
     */
    private function withToken(Pengguna $pengguna): array
    {
        $penggunaPublik = PenggunaPublik::find($pengguna->id_pengguna);
        $expiresAt = now()->addDays(30);

        return [
            'pengguna' => $penggunaPublik ?? $pengguna->fresh(),
            'token' => $pengguna->createToken('mobile', ['*'], $expiresAt)->plainTextToken,
            'expires_at' => $expiresAt->copy()->utc()->toIso8601String(),
        ];
    }

    /**
     * Menghasilkan username unik (3-30 karakter) dari prefix email Google dengan akhiran angka jika bentrok.
     */
    private function buatUsernameGoogle(string $email): string
    {
        $dasar = Str::lower(Str::before($email, '@'));
        $dasar = trim(preg_replace('/[^a-z0-9._]/', '', $dasar) ?? '', '._');
        $dasar = mb_substr($dasar !== '' ? $dasar : 'pengguna', 0, 24);

        if (mb_strlen($dasar) < 3) {
            $dasar = str_pad($dasar, 3, '0');
        }

        $calon = $dasar;
        $urut = 1;

        while (Pengguna::where('nama_panggilan', $calon)->exists()) {
            $akhiran = (string) $urut++;
            $calon = mb_substr($dasar, 0, 30 - mb_strlen($akhiran)).$akhiran;
        }

        return $calon;
    }

    /**
     * Memvalidasi access_token atau id_token Google OAuth dan memastikan email terverifikasi (401 jika tidak valid).
     */
    private function profilGoogle(Request $request): array|JsonResponse
    {
        $validated = $request->validate([
            'access_token' => ['required_without:id_token', 'nullable', 'string', 'max:4096'],
            'id_token' => ['required_without:access_token', 'nullable', 'string', 'max:4096'],
        ]);

        $idKlienDiizinkan = array_filter(array_merge(
            (array) config('services.google.client_ids'),
            [config('services.google.client_id')]
        ));

        try {
            $profil = ! empty($validated['access_token'])
                ? $this->profilDariAccessToken($validated['access_token'], $idKlienDiizinkan)
                : $this->profilDariIdToken($validated['id_token'], $idKlienDiizinkan);
        } catch (Throwable) {
            $profil = null;
        }

        if (! $profil || ! $profil['verified'] || $profil['sub'] === '' || $profil['email'] === '') {
            LogSistem::keamanan('google_token_tidak_valid', 'Token Google OAuth tidak valid atau tidak terverifikasi', 401);

            return $this->unauthorized('Token Google tidak valid.');
        }

        $profil['email'] = Str::lower($profil['email']);

        return $profil;
    }

    /**
     * Memverifikasi audiens access_token via Google tokeninfo lalu mengambil profil pengguna via Socialite.
     */
    private function profilDariAccessToken(string $token, array $idKlienDiizinkan): ?array
    {
        $info = Http::timeout(10)->get('https://oauth2.googleapis.com/tokeninfo', ['access_token' => $token])->json() ?? [];

        $validAudience = empty($idKlienDiizinkan) || in_array($info['aud'] ?? null, $idKlienDiizinkan, true);
        if (! $validAudience) {
            return null;
        }

        $pengguna = Socialite::driver('google')->stateless()->userFromToken($token);

        return [
            'sub' => (string) $pengguna->getId(),
            'email' => (string) $pengguna->getEmail(),
            'name' => $pengguna->getName(),
            'picture' => $pengguna->getAvatar(),
            'verified' => filter_var($pengguna->user['email_verified'] ?? false, FILTER_VALIDATE_BOOLEAN),
        ];
    }

    /**
     * Memverifikasi id_token Google terhadap endpoint tokeninfo, audiens, dan issuer resmi Google.
     */
    private function profilDariIdToken(string $token, array $idKlienDiizinkan): ?array
    {
        $respons = Http::timeout(10)->get('https://oauth2.googleapis.com/tokeninfo', ['id_token' => $token]);
        $info = $respons->json() ?? [];

        $validAudience = empty($idKlienDiizinkan) || in_array($info['aud'] ?? null, $idKlienDiizinkan, true);
        $valid = $respons->successful()
            && $validAudience
            && in_array($info['iss'] ?? '', ['accounts.google.com', 'https://accounts.google.com'], true);

        return $valid ? [
            'sub' => (string) ($info['sub'] ?? ''),
            'email' => (string) ($info['email'] ?? ''),
            'name' => $info['name'] ?? null,
            'picture' => $info['picture'] ?? null,
            'verified' => filter_var($info['email_verified'] ?? false, FILTER_VALIDATE_BOOLEAN),
        ] : null;
    }
}
