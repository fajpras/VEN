<?php

namespace App\Http\Controllers\Admin\Web;

use App\Http\Controllers\Controller;
use App\Models\Pengguna;
use App\Services\LogSistem;
use App\Services\MaintenanceMode;
use Illuminate\Http\RedirectResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;
use Illuminate\Validation\Rule;
use Illuminate\Validation\Rules\Password;
use Illuminate\View\View;

class AdminSettingsController extends Controller
{
    /**
     * Mengubah bahasa panel admin pada sesi (hanya 'id' atau 'en', default 'en') lalu kembali ke halaman sebelumnya.
     */
    public function switchLocale(Request $request, string $locale): RedirectResponse
    {
        $normalized = in_array(strtolower($locale), ['id', 'en'], true) ? strtolower($locale) : 'en';
        $request->session()->put('admin_locale', $normalized);

        return redirect()->back(fallback: route('admin.accounts'));
    }

    public function index(Request $request): View
    {
        /** @var Pengguna $admin */
        $admin = $request->user('web');
        $maintenance = MaintenanceMode::get();

        return view('admin.settings.index', compact('admin', 'maintenance'));
    }

    /**
     * Memperbarui alamat email admin setelah verifikasi kata sandi saat ini dan keunikan email,
     * lalu mencatat perubahan ke log aktivitas.
     */
    public function updateEmail(Request $request): RedirectResponse
    {
        /** @var Pengguna $admin */
        $admin = $request->user('web');

        $validated = $request->validateWithBag('emailUpdate', [
            'email' => [
                'required',
                'string',
                'email',
                'max:254',
                Rule::unique('pengguna', 'email')->ignore($admin->id_pengguna, 'id_pengguna'),
            ],
            'kata_sandi_saat_ini' => ['required', 'string', 'max:72'],
        ]);

        if (! Hash::check($validated['kata_sandi_saat_ini'], (string) $admin->kata_sandi)) {
            return redirect()
                ->route('admin.settings')
                ->withErrors(['kata_sandi_saat_ini' => __('admin.settings.wrong_password')], 'emailUpdate')
                ->withInput($request->only('email'));
        }

        $emailLama = $admin->email;
        $admin->forceFill(['email' => Str::lower(trim($validated['email']))])->save();

        LogSistem::aktivitas(
            entitas: $admin->nama,
            jenis: 'profil',
            pesan: "Admin mengubah email dari {$emailLama} ke {$admin->email}",
            status: 'berhasil',
            idPengguna: $admin->id_pengguna,
            aksi: 'ubah',
        );

        return redirect()
            ->route('admin.settings')
            ->with('success', __('admin.settings.email_updated'));
    }

    /**
     * Memperbarui kata sandi admin setelah memverifikasi kata sandi lama dan aturan kompleksitas,
     * mencabut seluruh token API Sanctum milik admin, lalu mencatat log aktivitas dan keamanan.
     */
    public function updatePassword(Request $request): RedirectResponse
    {
        /** @var Pengguna $admin */
        $admin = $request->user('web');

        $validated = $request->validateWithBag('passwordUpdate', [
            'kata_sandi_saat_ini' => ['required', 'string', 'max:72'],
            'kata_sandi' => [
                'required',
                'string',
                'max:72',
                'different:kata_sandi_saat_ini',
                'confirmed',
                Password::min(8)->mixedCase()->numbers()->symbols(),
            ],
        ]);

        if (! Hash::check($validated['kata_sandi_saat_ini'], (string) $admin->kata_sandi)) {
            return redirect()
                ->route('admin.settings')
                ->withErrors(['kata_sandi_saat_ini' => __('admin.settings.wrong_password')], 'passwordUpdate');
        }

        $admin->forceFill(['kata_sandi' => $validated['kata_sandi']])->saveQuietly();
        $admin->tokens()->delete();

        LogSistem::aktivitas(
            entitas: $admin->nama,
            jenis: 'profil',
            pesan: 'Admin memperbarui kata sandi akun panel web',
            status: 'berhasil',
            idPengguna: $admin->id_pengguna,
            aksi: 'ubah',
        );

        LogSistem::keamanan(
            event: 'reset_kata_sandi',
            pesan: 'Admin memperbarui kata sandi melalui panel pengaturan',
            statusKode: 200,
            idPengguna: $admin->id_pengguna,
        );

        return redirect()
            ->route('admin.settings')
            ->with('success', __('admin.settings.password_updated'));
    }

    /**
     * Mengaktifkan atau menonaktifkan Mode Maintenance aplikasi mobile beserta pesan pengumumannya.
     */
    public function updateMaintenance(Request $request): RedirectResponse
    {
        /** @var Pengguna $admin */
        $admin = $request->user('web');

        $validated = $request->validateWithBag('maintenanceUpdate', [
            'active' => ['nullable', 'boolean'],
            'message' => ['nullable', 'string', 'max:500'],
        ]);

        $active = $request->boolean('active');
        $state = MaintenanceMode::set($active, (string) ($validated['message'] ?? ''));

        LogSistem::aktivitas(
            entitas: $admin->nama,
            jenis: 'sistem',
            pesan: $active
                ? "Admin mengaktifkan Mode Maintenance aplikasi: {$state['message']}"
                : 'Admin menonaktifkan Mode Maintenance aplikasi',
            status: 'berhasil',
            idPengguna: $admin->id_pengguna,
            aksi: 'ubah',
        );

        return redirect()
            ->route('admin.settings')
            ->with('success', $active ? __('admin.settings.maintenance_enabled') : __('admin.settings.maintenance_disabled'));
    }
}
