<?php

namespace App\Providers;

use App\Contracts\PembuatKodeOtp;
use App\Listeners\CatatEventAuth;
use App\Models\Karya;
use App\Models\Kategori;
use App\Models\Model3D;
use App\Models\Objek;
use App\Models\Pameran;
use App\Models\Pengguna;
use App\Models\Ruangan;
use App\Models\SanksiAkun;
use App\Models\Undangan;
use App\Observers\AktivitasObserver;
use App\Services\Crypto\LayananEnkripsi;
use App\Services\Livekit\LayananTokenVoice;
use App\Services\Otp\LayananOtp;
use App\Services\Otp\PembuatKodeAcak;
use Illuminate\Cache\RateLimiting\Limit;
use Illuminate\Contracts\Foundation\Application;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Event;
use Illuminate\Support\Facades\RateLimiter;
use Illuminate\Support\ServiceProvider;
use Illuminate\Support\Str;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        $this->app->bind(PembuatKodeOtp::class, PembuatKodeAcak::class);

        $this->app->singleton(LayananOtp::class, fn (Application $app): LayananOtp => new LayananOtp(
            $app->make(PembuatKodeOtp::class),
            (string) $app['config']->get('app.key'),
        ));

        $this->app->singleton(LayananEnkripsi::class, fn (Application $app): LayananEnkripsi => new LayananEnkripsi(
            (string) $app['config']->get('services.ven.encryption_key'),
        ));

        $this->app->singleton(LayananTokenVoice::class, fn (Application $app): LayananTokenVoice => new LayananTokenVoice(
            $app['config']->get('services.livekit.url'),
            $app['config']->get('services.livekit.key'),
            $app['config']->get('services.livekit.secret'),
        ));
    }

    public function boot(): void
    {
        foreach ([
            Pengguna::class,
            Pameran::class,
            Karya::class,
            Model3D::class,
            Objek::class,
            Ruangan::class,
            Undangan::class,
            SanksiAkun::class,
            Kategori::class,
        ] as $model) {
            $model::observe(AktivitasObserver::class);
        }

        Event::subscribe(CatatEventAuth::class);

        $this->daftarkanPembatasLaju();
    }

    /**
     * Named rate limiter untuk seluruh route API.
     *
     * Setiap limiter diberi prefix nama sendiri oleh Laravel, sehingga bucket tidak
     * bertabrakan seperti pada `throttle:<angka>,<menit>` numerik (yang membedakan
     * kunci hanya berdasarkan id pengguna/IP, tanpa prefix nama route).
     *
     * Keputusan desain: limiter berbasis IP BERDAMPINGAN dengan limiter berbasis
     * identitas/pengguna, bukan menggantikannya. Aplikasi diakses banyak pengguna
     * sah dari satu IP publik (Wi-Fi kampus / CGNAT seluler), jadi batas per-IP
     * dibuat longgar sebagai jaring pengaman, sedangkan batas per-identitas/
     * per-pengguna yang menjaga penyalahgunaan nyata.
     */
    private function daftarkanPembatasLaju(): void
    {
        RateLimiter::for('auth-login', function (Request $request): array {
            $identitas = self::teksInput($request, 'identitas');

            return [
                Limit::perMinute(8)->by('login:'.($identitas !== '' ? $identitas : 'anon').'|'.$request->ip()),
                Limit::perMinute(60)->by('ip:'.$request->ip()),
            ];
        });

        RateLimiter::for('auth-register', function (Request $request): array {
            $email = self::teksInput($request, 'email');
            $target = $email !== '' ? $email : 'ip:'.$request->ip();

            return [
                Limit::perMinutes(15, 10)->by('register:'.$target),
                Limit::perMinute(30)->by('ip:'.$request->ip()),
                Limit::perHour(100)->by('ip:'.$request->ip()),
            ];
        });

        RateLimiter::for('auth-otp-send', function (Request $request): array {
            $email = self::teksInput($request, 'email');
            $target = $email !== '' ? $email : 'ip:'.$request->ip();

            return [
                // Jeda kirim ulang OTP ditegakkan LayananOtp (beserta sisa_detik di respons
                // 429); limiter ini hanya menjaga banjir lintas tujuan & kuota per IP.
                Limit::perMinutes(15, 3)->by('otp-send:'.$target),
                Limit::perMinute(20)->by('ip:'.$request->ip()),
            ];
        });

        RateLimiter::for('auth-otp-verify', function (Request $request): array {
            $email = self::teksInput($request, 'email');
            $limits = [Limit::perMinute(10)->by('ip:'.$request->ip())];

            if ($email !== '') {
                $limits[] = Limit::perMinutes(15, 10)->by('otp-verify:'.$email);
            }

            return $limits;
        });

        RateLimiter::for('auth-reset', function (Request $request): array {
            $email = self::teksInput($request, 'email');
            $limits = [Limit::perMinute(15)->by('ip:'.$request->ip())];

            if ($email !== '') {
                array_unshift($limits, Limit::perMinutes(15, 5)->by('reset:'.$email));
            }

            return $limits;
        });

        RateLimiter::for('auth-google', fn (Request $request): Limit => Limit::perMinute(30)->by('ip:'.$request->ip()));

        RateLimiter::for('auth-refresh', fn (Request $request): Limit => Limit::perMinute(10)->by(self::kunciPengguna($request)));

        RateLimiter::for('auth-logout', fn (Request $request): Limit => Limit::perMinute(15)->by(self::kunciPengguna($request)));

        RateLimiter::for('app-status', fn (Request $request): Limit => Limit::perMinute(60)->by('ip:'.$request->ip()));

        RateLimiter::for('api-umum', fn (Request $request): Limit => Limit::perMinute(150)->by(self::kunciPengguna($request)));

        RateLimiter::for('api-sensitif', function (Request $request): array {
            $kunci = self::kunciPengguna($request);
            $limits = [Limit::perMinute(5)->by($kunci)];

            // Pengiriman OTP ganti email adalah aksi paling mahal (kirim email):
            // batasi tambahan per jam agar tidak bisa diulang terus-menerus.
            if ($request->is('api/profil/email/kirim-otp')) {
                $limits[] = Limit::perHour(10)->by($kunci);
            }

            return $limits;
        });

        RateLimiter::for('api-upload', fn (Request $request): Limit => Limit::perMinute(20)->by(self::kunciPengguna($request)));

        RateLimiter::for('api-voice', fn (Request $request): Limit => Limit::perMinute(30)->by(self::kunciPengguna($request)));

        RateLimiter::for('api-ai', fn (Request $request): array => [
            Limit::perMinute(10)->by(self::kunciPengguna($request)),
            Limit::perDay(100)->by(self::kunciPengguna($request)),
        ]);

        RateLimiter::for('berkas-karya', fn (Request $request): Limit => Limit::perMinute(600)->by('ip:'.$request->ip()));
    }

    /**
     * Membaca input sebagai string ternormalisasi (lowercase + trim).
     *
     * Client bisa mengirim array (mis. `identitas[]=x`); tanpa pemeriksaan
     * `is_string()` cast ke string memicu error 500 "Array to string conversion".
     */
    private static function teksInput(Request $request, string $field): string
    {
        $nilai = $request->input($field);

        return is_string($nilai) ? Str::lower(trim($nilai)) : '';
    }

    /** Kunci limiter berbasis id pengguna terautentikasi, fallback ke IP. */
    private static function kunciPengguna(Request $request): string
    {
        $id = $request->user()?->getAuthIdentifier();

        return $id !== null ? 'user:'.$id : 'ip:'.$request->ip();
    }
}
