# Aturan Koding Bersih (Clean Code) & Struktur Folder Profesional

Aturan ini wajib ditaati oleh AI Agent saat menulis, merefaktor, atau mengorganisasi kode pada proyek VEN.

---

## 1. Prinsip Utama Clean Code

1. **Single Responsibility Principle (SRP)**:
   - Satu file / kelas / fungsi hanya bertanggung jawab atas satu hal.
   - Controller tidak boleh berisi query SQL mentah atau kalkulasi bisnis yang rumit; delegasikan ke Service class.
   - Composable UI tidak boleh memanggil network request secara langsung; delegasikan ke ViewModel.

2. **Keterbacaan & Penamaan yang Jelas (Self-Documenting Code)**:
   - Nama variabel, metode, dan kelas harus langsung mendeskripsikan tujuan, bukan singkatan ambigu.
   - PHP/Laravel:
     - Kelas / Trait / Enum: `PascalCase` (contoh: `PenggunaKategori`, `LayananOtp`).
     - Metode & Variabel: `camelCase` (contoh: `kirimOtpGantiEmail`, `statusVerifikasi`).
     - Kolom Basis Data: `snake_case` (contoh: `id_pengguna`, `onboarding_selesai`).
   - Kotlin/Android:
     - Kelas / Interface: `PascalCase` (contoh: `InterestViewModel`, `InterestUiState`).
     - Composable Functions: `PascalCase` (contoh: `InterestCategoryChips`, `LoginScreen`).
     - Fungsi & Properti: `camelCase` (contoh: `fetchCategories`, `selectedCategoryIds`).
     - Konstanta: `UPPER_SNAKE_CASE` (contoh: `DEFAULT_TIMEOUT_SECONDS`).

3. **KISS (Keep It Simple, Stupid) & DRY (Don't Repeat Yourself)**:
   - Jangan membuat abstraksi atau antarmuka jika baru digunakan di satu tempat (*no premature optimization*).
   - Ekstrak komponen berulang ke folder `components/` (Android) atau `Support/` / `Services/` (Laravel).

4. **Ketik Kuat & Null Safety (Strict Types & Safety)**:
   - PHP: Selalu tuliskan *type hint* lengkap pada parameter fungsi dan *return type* (`: JsonResponse`, `: bool`, `: void`).
   - Kotlin: Utamakan `val` daripada `var`. Hindari operator `!!` (*force unwrapping*); gunakan safe call `?.`, elvis operator `?:`, atau `requireNotNull`.

5. **Kebersihan Kode (Zero Dead Code)**:
   - Hapus *unused imports* / namespace yang tidak terpakai.
   - Jangan tinggalkan kode mati (*commented-out blocks*), panggilan `dd()`, `dump()`, atau log debugging liar di file produksi.

---

## 2. Struktur Folder Profesional: Backend Laravel (`backend-api/backend`)

Organisasi folder menggunakan perpaduan **Layered** dan **Domain Grouping**:

```text
app/
├── Console/Commands/       # Artisan command DB & scheduler (SetupDatabase, SeedSesiPrivatAktif, KedaluwarsakanUndangan)
├── Contracts/              # Abstraksi antarmuka (contoh: PembuatKodeOtp)
├── Enums/                  # Nilai tetap berskala sistem (TujuanOtp, HasilVerifikasiOtp, StatusUndangan)
├── Exceptions/             # Custom exception & handler API (KesalahanOtp, KesalahanVoice, PenanganKesalahanApi)
├── Http/
│   ├── Controllers/        # Dikelompokkan per domain/peran:
│   │   ├── AuthController.php
│   │   ├── Pengguna/       # DiskusiController, KaryaController, NotifikasiController, PameranController, ProfilController
│   │   └── Admin/          # ModerasiController, LogController, PenggunaController, Web/
│   ├── Middleware/         # Filter & koneksi DB multi-role (PilihKoneksi, GunakanKoneksiUser/Admin, CatatKeamanan)
│   ├── Requests/           # Validasi FormRequest per domain (Auth/, Pengguna/, Profil/, BatalUndanganRequest)
│   └── Resources/          # API Resource formatter (contoh: KaryaKatalogResource)
├── Listeners/              # Event listener auth & sistem (CatatEventAuth)
├── Mail/                   # Mailable OTP, sanksi, & pengingat undangan
├── Models/                 # Eloquent entities (casts, relasi, scopes — termasuk FcmToken, SesiRuanganToken, Undangan)
├── Notifications/          # Notifikasi database + custom channel (NotifikasiUndanganPrivat, Channels/FcmChannel)
├── Observers/              # Lifecycle event handler ShouldHandleEventsAfterCommit (AktivitasObserver)
├── Policies/               # Otorisasi akses resource berbasis policy (UndanganPolicy)
├── Providers/              # Service provider aplikasi (AppServiceProvider)
├── Services/               # Logika bisnis terisolasi per domain:
│   ├── Crypto/             # LayananEnkripsi
│   ├── Diskusi/            # JendelaSesi, PenjagaAksesRuangan
│   ├── Edgegap/            # LayananEdgegapServer
│   ├── Livekit/            # LayananTokenVoice
│   ├── Otp/                # LayananOtp, PembuatKodeAcak
│   ├── Pameran/            # PenyusunRoomDto
│   └── LogSistem.php       # Fasade pencatatan log sistem
└── Support/                # Helper dan utility murni (AdminListOptions, AdminMedia, AturanKataSandi)
```

**Aturan Penempatan File Backend**:
- **Jangan menaruh logika bisnis di Controller**: Pindahkan ke `app/Services/`.
- **Jangan menaruh validasi array panjang di Controller**: Buat `app/Http/Requests/<Domain>/<NamaAction>Request.php`.
- **Gunakan Policy, Resource, dan Notification terpisah**: Otorisasi akses taruh di `app/Policies/`, transformasi payload di `app/Http/Resources/`, dan pengiriman notifikasi DB/FCM di `app/Notifications/`.
- **Gunakan Model Casts modern**: Gunakan method `casts(): array` alih-alih properti `$casts`.
- **Selaraskan skema, grants, & fixture CI**: Setiap perubahan tabel/kolom wajib diperbarui di `SetupDatabase.php` + `SetupDatabaseGrantsTest.php` (`php artisan ven:setup-db` 0 warning); seluruh fixture `Model3D::create(...)` pada Feature Test wajib mengisi `kapasitas` dan `gambar` agar lolos MySQL strict mode.

---

## 3. Struktur Folder Profesional: Mobile Client (`ven-mobile`)

Organisasi folder menggunakan pendekatan **Feature-First**:

```text
app/src/main/java/
├── com/ven/app/
│   ├── core/                   # Konfigurasi global & lokalisasi (config/AppConfig.kt, localization/AppStrings.kt)
│   ├── data/                   # Lapisan Data, Cache, & Jaringan
│   │   ├── api/                # Layanan Retrofit (ApiHome, ApiUndangan, ApiNotifikasi, ApiClient, SessionManager)
│   │   │   └── models/         # DTO serializable data classes (AuthModels, HomeModels, ProfilModels, SearchModels, UndanganModels)
│   │   ├── cache/              # Manajemen cache media/thumbnail (ImageCacheManager.kt)
│   │   └── preference/         # DataStore / SharedPreferences (ThemePreferences, OnboardingPreferences, AppLanguage)
│   ├── ui/                     # Lapisan Presentasi
│   │   ├── components/         # Reusable widgets antarmuka (feature/, layout/, ui/)
│   │   ├── icons/              # Vektor ikon kustom & mapper status (VexIcons.kt, VenStatusIconMapper.kt)
│   │   ├── navigation/         # NavHost, Screen, BottomNavTab, StartDestinationResolver
│   │   ├── screens/            # Layar fitur (Feature-First):
│   │   │   └── [feature]/      # ai/, auth/, create/, explore/, history/, home/, notifications/, onboarding/, profile/, requestmeeting/, schedule/, settings/, splash/, unity/, voice/
│   │   │       ├── [Feature]Screen.kt      # Stateless Composable (UI layout murni)
│   │   │       ├── [Feature]Route.kt       # Stateful Composable (koneksi ViewModel & Navigasi)
│   │   │       ├── [Feature]ViewModel.kt   # Pengelola State & Bisnis UI
│   │   │       └── [Feature]UiState.kt     # Immutable UI State data class
│   │   └── theme/              # Styling Material 3 (Color, Type, Theme, Shape, Dimens, CategoryColors, Motion)
│   └── util/                   # Utilitas & koordinator non-UI (DateFormatter, FcmTokenManager, PrivateRoomEntryCoordinator, SecurePrefs, UnityLauncher)
└── com/yourapp/exhibition/
    └── UnityBridge.kt          # Jembatan komunikasi Kotlin ↔ Unity (kontrak JSON v1 & antrean pesan sebelum event ready)

unityLibrary/src/main/java/com/unity3d/player/appui/
├── AppUIGameActivity.java      # Wrapper activity Unity (dilindungi dari overwrite robocopy /MIR)
└── HapticFeedback.java         # Wrapper haptic Unity (dilindungi dari overwrite robocopy /MIR)
```

**Aturan Penempatan File Mobile & Unity**:
- Setiap layar kompleks **wajib** memisahkan `Screen.kt` (stateless), `Route.kt` (stateful), `ViewModel.kt`, dan `UiState.kt`.
- Komponen visual kecil yang dipakai di lebih dari satu layar wajib ditaruh di `ui/components/`, sedangkan pemetaan ikon status terpusat di `VenStatusIconMapper.kt`.
- Semua data class jaringan (DTO) diletakkan di `data/api/models/`.
- Pemanggilan API sekunder di ViewModel (seperti `ApiUndangan.getSesiAktif()` di `HomeViewModel`) **wajib non-blocking** (coroutine terpisah) agar tidak memblokir render feed utama atau membuat unit test offline timeout.
- Integrasi Unity ↔ Kotlin wajib melalui `UnityBridge.kt` (kontrak JSON v1). Setelah sinkronisasi `robocopy /MIR` ke `ven-mobile/unityLibrary/src/main`, `HapticFeedback.java` dan `AppUIGameActivity.java` **wajib segera di-restore** via `git checkout --`.

