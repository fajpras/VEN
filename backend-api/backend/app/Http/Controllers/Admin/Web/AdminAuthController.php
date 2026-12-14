<?php

namespace App\Http\Controllers\Admin\Web;

use App\Http\Controllers\Controller;
use App\Models\Pengguna;
use App\Services\LogSistem;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Illuminate\View\View;

class AdminAuthController extends Controller
{
    /**
     * Menampilkan formulir login panel admin web atau mengalihkan langsung jika sudah login sebagai admin.
     */
    public function showLoginForm(): View|RedirectResponse
    {
        if (Auth::guard('web')->check() && Auth::guard('web')->user()?->isAdmin()) {
            return redirect()->route('admin.accounts');
        }

        return view('admin.auth.login');
    }

    /**
     * Memvalidasi kredensial, peran admin, serta status aktif/bebas sanksi sebelum masuk ke guard web,
     * meregenerasi sesi, dan mencatat setiap percobaan (berhasil/gagal/ditolak) ke log keamanan.
     */
    public function login(Request $request): RedirectResponse
    {
        $request->validate([
            'email' => ['required', 'string', 'email'],
            'password' => ['required', 'string'],
        ]);

        $email = Str::lower(trim((string) $request->input('email')));
        $user = Pengguna::where('email', $email)->first();

        if (! $user || ! $user->kata_sandi || ! Hash::check($request->input('password'), $user->kata_sandi)) {
            LogSistem::keamanan(
                event: 'login_gagal',
                pesan: "Percobaan login panel admin gagal untuk {$email}",
                statusKode: 401,
                idPengguna: $user?->id_pengguna,
            );

            return back()->withInput($request->only('email'))->withErrors([
                'email' => 'Invalid email or password provided.',
            ]);
        }

        if (! $user->isAdmin()) {
            LogSistem::keamanan(
                event: 'login_ditolak',
                pesan: "Akun non-admin mencoba masuk ke panel admin ({$email})",
                statusKode: 403,
                idPengguna: $user->id_pengguna,
            );

            return back()->withInput($request->only('email'))->withErrors([
                'email' => 'Invalid email or password provided.',
            ]);
        }

        if ($user->status !== 'aktif' || $user->sanksiAktif() !== null) {
            LogSistem::keamanan(
                event: 'login_ditolak',
                pesan: "Login panel admin ditolak karena akun tidak aktif atau sedang disanksi ({$email})",
                statusKode: 403,
                idPengguna: $user->id_pengguna,
            );

            return back()->withInput($request->only('email'))->withErrors([
                'email' => 'Account is inactive or suspended. Contact another administrator.',
            ]);
        }

        Auth::guard('web')->login($user);
        $request->session()->regenerate();

        LogSistem::keamanan(
            event: 'login_berhasil',
            pesan: 'Login panel admin web berhasil',
            statusKode: 200,
            idPengguna: $user->id_pengguna,
        );

        return redirect()->intended(route('admin.accounts'));
    }

    /**
     * Mengeluarkan sesi admin dari guard web, menginvalidasi sesi, dan meregenerasi token CSRF.
     */
    public function logout(Request $request): RedirectResponse
    {
        Auth::guard('web')->logout();
        $request->session()->invalidate();
        $request->session()->regenerateToken();

        return redirect()->route('admin.login');
    }
}
