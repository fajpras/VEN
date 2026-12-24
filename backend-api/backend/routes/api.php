<?php

use App\Http\Controllers\Admin;
use App\Http\Controllers\AppStatusController;
use App\Http\Controllers\AuthController;
use App\Http\Controllers\Pengguna;
use App\Http\Middleware\AkunAktif;
use App\Http\Middleware\CatatKeamanan;
use App\Http\Middleware\CekMaintenanceApi;
use App\Http\Middleware\CekVersiAplikasiApi;
use App\Http\Middleware\HanyaAdmin;
use App\Http\Middleware\PilihKoneksi;
use Illuminate\Support\Facades\Route;

Route::get('app-status', AppStatusController::class)->middleware('throttle:app-status');

Route::middleware([CekMaintenanceApi::class, CekVersiAplikasiApi::class, CatatKeamanan::class])->group(function () {

    Route::prefix('auth')->controller(AuthController::class)->group(function () {
        Route::post('daftar/kirim-otp', 'kirimOtpRegistrasi')->middleware('throttle:auth-otp-send');
        Route::post('daftar', 'register')->middleware('throttle:auth-register');
        Route::post('masuk', 'login')->middleware('throttle:auth-login');
        Route::post('google/daftar', 'registerGoogle')->middleware('throttle:auth-google');
        Route::post('google/masuk', 'loginGoogle')->middleware('throttle:auth-google');
        Route::post('lupa-kata-sandi', 'lupaKataSandi')->middleware('throttle:auth-otp-send');
        Route::post('lupa-kata-sandi/kirim-ulang', 'kirimUlangOtpLupaKataSandi')->middleware('throttle:auth-otp-send');
        Route::post('lupa-kata-sandi/verifikasi-otp', 'verifikasiOtpLupaKataSandi')->middleware('throttle:auth-otp-verify');
        Route::post('reset-kata-sandi', 'resetKataSandi')->middleware('throttle:auth-reset');
        Route::post('refresh', 'refresh')->middleware(['auth:sanctum', AkunAktif::class, 'throttle:auth-refresh']);
        // Tanpa AkunAktif: akun yang terkena sanksi tetap harus bisa mencabut tokennya.
        Route::post('keluar', 'logout')->middleware(['auth:sanctum', 'throttle:auth-logout']);
    });

    Route::get('karya/{karya}/berkas', [Pengguna\KaryaController::class, 'berkas'])
        ->whereUuid('karya')->middleware(['throttle:berkas-karya', 'signed', 'user.db'])->name('karya.berkas');

    Route::middleware(['auth:sanctum', AkunAktif::class, PilihKoneksi::class, 'throttle:api-umum'])->group(function () {
        Route::controller(Pengguna\ProfilController::class)->prefix('profil')->group(function () {
            Route::get('/', 'show');
            Route::put('/', 'update');
            Route::post('foto', 'updateFoto')->middleware('throttle:api-upload');
            Route::post('email/kirim-otp', 'kirimOtpGantiEmail')->middleware('throttle:api-sensitif');
            Route::put('email', 'gantiEmail')->middleware('throttle:api-sensitif');
            Route::put('kata-sandi', 'updatePassword')->middleware('throttle:api-sensitif');
            Route::put('status', 'updateStatus');
            Route::get('kategori', 'kategoriTersedia');
            Route::get('minat', 'minat');
            Route::put('minat', 'updateMinat');
            Route::delete('minat/{kategori}', 'destroyMinat')->whereNumber('kategori');
        });

        Route::controller(Pengguna\PameranController::class)->group(function () {
            Route::get('model-3d', 'templates');
            Route::get('model-3d/{model3d}', 'templateShow')->whereNumber('model3d');
            Route::get('exhibition_templates', 'templates');
            Route::get('pameran', 'index');
            Route::get('pameran/rekomendasi', 'rekomendasi');
            Route::post('pameran', 'store');
            Route::post('pameran/banner', 'uploadBanner')->middleware('throttle:api-upload');
            Route::post('exhibitions', 'storeFromUnity');
            Route::put('exhibitions/{pameran}', 'updateFromUnity')->whereUuid('pameran');
            Route::get('exhibitions/{pameran}/room-dto', 'roomDto')->whereUuid('pameran');
            Route::get('pameran/{pameran}', 'show')->whereUuid('pameran');
            Route::get('pameran/{pameran}/karya', 'katalogKarya')->whereUuid('pameran');
            Route::get('pameran/{pameran}/room-dto', 'roomDto')->whereUuid('pameran');
            Route::match(['put', 'patch', 'post'], 'pameran/{pameran}', 'update')->whereUuid('pameran');
            Route::delete('pameran/{pameran}', 'destroy')->whereUuid('pameran');
            Route::post('pameran/{pameran}/ruangan', 'storeRuangan')->whereUuid('pameran');
        });

        Route::controller(Pengguna\KaryaController::class)->group(function () {
            Route::get('karya', 'index');
            Route::get('karya/rekomendasi', 'rekomendasi');
            Route::post('karya', 'store');
            Route::post('karya/upload-media', 'uploadMedia')->middleware('throttle:api-upload');
            Route::get('karya/{karya}', 'show')->whereUuid('karya');

            Route::match(['put', 'patch', 'post'], 'karya/{karya}', 'update')->whereUuid('karya');
            Route::delete('karya/{karya}', 'destroy')->whereUuid('karya');
            Route::put('karya/{karya}/posisi', 'updatePosisiObjek')->whereUuid('karya');
        });

        Route::controller(Pengguna\DiskusiController::class)->group(function () {
            Route::get('undangan', 'index');
            Route::get('undangan/sesi-aktif', 'sesiAktif');
            Route::get('undangan/riwayat', 'riwayat');
            Route::post('undangan', 'store');
            Route::get('undangan/{undangan}', 'show')->whereNumber('undangan');
            Route::get('undangan/{undangan}/status', 'status')->whereNumber('undangan');
            Route::patch('undangan/{undangan}', 'tanggapi')->whereNumber('undangan');
            Route::post('undangan/{undangan}/batal', 'batal')->whereNumber('undangan');
            Route::post('undangan/{undangan}/masuk', 'masuk')->whereNumber('undangan')->middleware('throttle:api-voice');
            Route::get('ruangan/{ruangan}/voice', 'voiceToken')->whereNumber('ruangan')->middleware('throttle:api-voice');
            Route::get('ruangan/{ruangan}/room-dto', 'roomDto')->whereNumber('ruangan');
        });

        Route::controller(Pengguna\RoomServerController::class)->middleware('throttle:api-voice')->group(function () {
            // roomKey = "ruangan-<id>" atau UUID pameran (lihat RoomServerClient.cs di Unity).
            Route::post('room-server/{roomKey}', 'byRoomKey')->where('roomKey', '[A-Za-z0-9_-]{1,64}');
            Route::post('pameran/{pameran}/server', 'pameran')->whereUuid('pameran');
            Route::post('ruangan/{ruangan}/server', 'ruangan')->whereNumber('ruangan');
        });

        Route::post('ai/tanya', [Pengguna\AIChatController::class, 'ask'])->middleware('throttle:api-ai');
        Route::get('pencarian', [Pengguna\PencarianController::class, 'search']);
        Route::get('pengguna/{pengguna}', [Pengguna\ProfilController::class, 'detailPengguna'])->whereUuid('pengguna');

        Route::controller(Pengguna\NotifikasiController::class)->group(function () {
            Route::get('notifikasi', 'index');
            Route::post('notifikasi/baca-semua', 'tandaiSemuaTerbaca');
            Route::post('notifikasi/{id}/baca', 'tandaiTerbaca')->whereUuid('id');
            Route::post('fcm-token', 'simpanTokenFcm');
            Route::delete('fcm-token', 'hapusTokenFcm');
        });

        Route::prefix('admin')->middleware(HanyaAdmin::class)->group(function () {
            Route::controller(Admin\PenggunaController::class)->group(function () {
                Route::get('pengguna', 'index');
                Route::get('pengguna/{pengguna}', 'show')->whereUuid('pengguna');
                Route::post('pengguna/{pengguna}/sanksi', 'sanksiStore')->whereUuid('pengguna');
                Route::get('sanksi', 'sanksiIndex');
                Route::get('sanksi/{sanksi}', 'sanksiShow')->whereNumber('sanksi');
                Route::patch('sanksi/{sanksi}', 'sanksiUpdate')->whereNumber('sanksi');
                Route::delete('sanksi/{sanksi}', 'sanksiCabut')->whereNumber('sanksi');
            });

            Route::controller(Admin\ModerasiController::class)->group(function () {
                Route::get('karya', 'karyaIndex');
                Route::get('karya/{karya}', 'karyaShow')->whereUuid('karya')->withTrashed();
                Route::delete('karya/{karya}', 'karyaDestroy')->whereUuid('karya');
                Route::post('karya/{karya}/pulihkan', 'karyaRestore')->whereUuid('karya')->withTrashed();
                Route::get('pameran', 'pameranIndex');
                Route::get('pameran/{pameran}', 'pameranShow')->whereUuid('pameran')->withTrashed();
                Route::delete('pameran/{pameran}', 'pameranDestroy')->whereUuid('pameran');
                Route::post('pameran/{pameran}/pulihkan', 'pameranRestore')->whereUuid('pameran')->withTrashed();
            });

            Route::controller(Admin\LogController::class)->prefix('log')->group(function () {
                Route::get('aktivitas', 'aktivitasIndex');
                Route::get('aktivitas/{log}', 'aktivitasShow')->whereNumber('log');
                Route::get('keamanan', 'keamananIndex');
                Route::get('keamanan/{log}', 'keamananShow')->whereNumber('log');
            });
        });
    });
});
