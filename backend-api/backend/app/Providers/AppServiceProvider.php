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

        RateLimiter::for('auth-login', function (Request $request): Limit {
            $identitas = Str::lower(trim((string) $request->input('identitas', '')));
            $key = $identitas !== '' ? $identitas.'|'.$request->ip() : (string) $request->ip();

            return Limit::perMinute(30)->by($key);
        });

        RateLimiter::for('auth-register', function (Request $request): Limit {
            return Limit::perMinute(30)->by((string) $request->ip());
        });

        RateLimiter::for('auth-forgot', function (Request $request): Limit {
            return Limit::perMinute(10)->by((string) $request->ip());
        });
    }
}
