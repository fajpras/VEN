# Status Proyek VEN — Daftar Modul, Verifikasi, dan Kendala

> **Tanggal verifikasi:** 11 Desember 2026
>
> **Branch aktif:** `main`
>
> **Commit terakhir:** merge `fix/mobile-create-flow-and-launcher-icon` (`382b222`), hardening keamanan backend/DB, fallback error spesifik per-field + `VexFeedbackBanner` (token resmi `DESIGN.md`), serta penegakan 5 aturan penolakan validasi (registrasi manual/Google duplikat, login Google belum terdaftar, lupa kata sandi email tidak terdaftar, logout saat offline, dan suspen ulang akun di dashboard & API admin).
>
> **Perubahan 23 Desember 2026 (Rate Limiter Bernama, Route Hardening, & Fail-Fast Service Kripto):**
> - **Rate limiter (`AppServiceProvider`):** Mengganti seluruh `throttle:<angka>,<menit>` numerik di `routes/api.php` dengan named limiter (`auth-login`, `auth-register`, `auth-otp-send`, `auth-otp-verify`, `auth-reset`, `auth-google`, `auth-refresh`, `auth-logout`, `app-status`, `api-umum`, `api-sensitif`, `api-upload`, `api-voice`, `api-ai`, `berkas-karya`) sehingga bucket tidak lagi bertabrakan antar route; input dibaca lewat `teksInput()` yang memeriksa `is_string()` sebelum cast (mencegah 500 "Array to string conversion" dari payload `identitas[]=x`). Limiter berbasis IP berdampingan dengan limiter per-identitas/per-pengguna agar pengguna sah di balik satu IP publik (Wi-Fi kampus/CGNAT) tidak saling memblokir.
> - **Routing (`routes/api.php`):** Closure `GET app-status` dipindah ke `AppStatusController` (invokable, struktur JSON identik) agar `route:cache` berhasil; `throttle:berkas-karya` diletakkan sebelum `signed`/`user.db` pada `karya/{karya}/berkas`; constraint `whereNumber`/`whereUuid` ditambahkan pada `admin/sanksi/{sanksi}`, `admin/log/{aktivitas,keamanan}/{log}`, `model-3d/{model3d}`, dan `profil/minat/{kategori}`; regex `roomKey` diperketat menjadi `[A-Za-z0-9_-]{1,64}` sesuai generator `ruangan-{id}`/UUID.
> - **Service (`LayananOtp`, `LayananTokenVoice`):** Keduanya kini melempar `RuntimeException` saat konstruksi bila `APP_KEY` kosong atau kredensial LiveKit setengah jadi/berisi spasi; `.env.testing` diberi dummy LiveKit valid. Verifikasi: PHPUnit **211/211 PASS (1190 assertions)**, termasuk `BerkasKaryaThrottleTest` baru (signature palsu → 403 lalu 429), `route:cache` sukses, dan tidak ada lagi `throttle` numerik di `route:list`.
> - **Dependensi CI:** `composer update league/commonmark phpseclib/phpseclib --with-dependencies` (commonmark 2.11.1, phpseclib 4.0.5) → `composer audit` bersih, memperbaiki kegagalan job Backend CI dan Security & Data Audit.
>
> **Perubahan 11 Desember 2026 (Halaman Kebijakan Privasi & Bantuan):**
> - **Android (`ven-mobile/app/src/main/java/com/ven/app/ui/screens/settings/`):** Mengganti placeholder `SettingsPlaceholderScreen` pada rute `settings/privacy` & `settings/help` dengan `SettingsPrivacyScreen.kt` (10 seksi kebijakan: data yang dikumpulkan, penggunaan, dasar pemrosesan UU PDP No. 27/2022, pihak ketiga, keamanan AES-256-GCM/least privilege, retensi, hak pengguna, privasi anak, perubahan, kontak) dan `SettingsHelpScreen.kt` (8 FAQ akordeon, pintasan Ubah kata sandi/Ubah email/Status akun, kartu kontak surel); alamat dukungan dipusatkan di `SettingsSupport.kt` (`halo@ven.app`).
> - **i18n (`res/values` & `res/values-in`):** Menambah **69 key** baru per bahasa sehingga paritas menjadi **655/655 key** EN/ID, termasuk tanggal kebijakan, string berformat versi aplikasi, dan subjek surel.
> - **Verifikasi:** `:app:compileDebugKotlin --no-daemon --offline` **BUILD SUCCESSFUL**; `:app:testDebugUnitTest --no-daemon` **157/157 lulus (28 suites)**.
>
> **Perubahan 10 Desember 2026 (Hardening Keamanan, Penolakan Validasi Auth/Logout/Admin, & UI Feedback `DESIGN.md`):**
> - **Hardening Keamanan Backend & MySQL (`backend-api/backend` & `my.ini`):** Menghapus kolom PII `email` & `nomor_hp` dari view `v_pengguna_publik` (`2026_10_08_000018_create_v_pengguna_publik_view.php`, live DB `ven` & `ven_testing`), menambahkan `id_request` (indexed) pada `log_aktivitas` & `log_keamanan` + `endpoint` pada `log_aktivitas` (`HeaderKeamanan`, `LogSistem`, `LogController`, `AdminLogController`), menambahkan `debug_blacklist` di `config/app.php`, serta mengunci `bind-address=127.0.0.1` pada MySQL 8.4.
> - **Penegakan 5 Penolakan Validasi (`AuthController`, `RegistrasiRequest`, `AdminAccountController`, `Admin/PenggunaController`, `ven-mobile`):**
>   1) Registrasi manual (`daftar/kirim-otp` & `daftar`) menolak email terdaftar (`422 errors.email`) dan registrasi Google langsung memanggil `registerGoogle` (`409`, tanpa login diam-diam);
>   2) Login Google (`LoginViewModel`) menolak akun belum terdaftar (`404`, tanpa auto-register) dengan tombol aksi Daftar;
>   3) Lupa kata sandi (`lupa-kata-sandi` & `kirim-ulang`) menolak email tidak terdaftar (`422 errors.email` → inline error di `ForgotPasswordScreen`);
>   4) Logout mobile (`NetworkMonitor` + `SettingsScreen` + `AppNavigation`) menolak keluar saat offline/gagal jaringan tanpa menghapus sesi lokal;
>   5) Dashboard Admin (`accounts/index.blade.php` + `AdminAccountController::suspend`) & API (`PenggunaController::sanksiStore`) menampilkan badge status & menolak suspen ulang akun yang sudah disuspen (`session('error')` / `409`).
> - **UI Feedback & Parser Error EN/ID (`ven-mobile`):** Menambahkan `ApiValidationException` + `VexFeedbackBanner`/`VexFeedbackBannerSlot` berbasis token resmi `DESIGN.md` (`Color.kt`, `Dimens.kt`, `Type.kt`), menyinkronkan **586/586 key** EN/ID, serta merge `origin/fix/mobile-create-flow-and-launcher-icon` (`382b222`). Verifikasi: PHPUnit **196/196 PASS (1134 assertions)**; Android `:app:testDebugUnitTest --no-daemon` **157/157 PASS (28 suites)**.
>
> **Perubahan 7 Desember 2026 (Konfirmasi Hapus Panel 3D Berisi Karya & Sinkronisasi Soft-Delete):**
> - **Unity 6 (`D:\UNITY\VEN\Assets\Scripts`):** Menambahkan `PlaceableObject.HasArtworkContent` (cek `contentUrl`, `artworkTitle`, `artworkDescription`, `karyaId`) dan mencegat `GridPlacer.DeleteSelected()` (tombol Hapus Portrait, drag ke `trashZone`, tombol Hapus HUD Landscape) agar memunculkan konfirmasi native Android ketika panel sudah terisi karya; panel kosong/furnitur tetap dihapus langsung. Callback `OnNativeDeletePanelConfirmed` / `OnNativeDeletePanelCancelled` memulihkan posisi & seleksi panel jika dibatalkan.
> - **Android Kotlin (`ven-mobile`):** Menambahkan `UnityDeletePanelConfirmDialog.kt` (Material 3, sinkron `VexTheme` Light/Dark & bahasa ID/EN, peringatan bahwa karya yang diunggah ikut terhapus bersama panel), menghubungkan `VenUnityActivity.openDeletePanelConfirm` + tombol Back, mengekspor ulang `unityLibrary` (`ExportAndroid.DoExport`, `TotalErrors: 0`) dengan pemulihan `HapticFeedback.java` & `AppUIGameActivity.java`, serta menambah `UnityDeletePanelConfirmStateTest`.
> - **Backend Laravel (`backend-api/backend`):** Memperbarui `PameranController::updateFromUnity()` agar melakukan *soft delete* pada `Karya` yang panelnya telah dihapus saat menyimpan perubahan pameran di editor 3D, serta menambah pengujian pada `ExhibitionPublishFlowTest`.
> - **Verifikasi:** PHPUnit **189/189 PASS (1101 assertions)**; Android `:app:testDebugUnitTest --no-daemon` **148/148 PASS (26 suites)**; `:app:assembleDebug --no-daemon` **BUILD SUCCESSFUL** (`app-debug.apk` `92.028.036` byte).
>
> **Lingkungan:** Windows + Laragon, PHP 8.3.33, Laravel 13.44.1, MySQL, Android Gradle 9.6.0, Unity 6 (`D:\UNITY\VEN`, `6000.3.25f1`)

Dokumen ini merangkum hasil audit langsung terhadap repositori: modul apa yang sudah selesai, apakah benar-benar bisa dijalankan, bagian mana yang masih berupa mock, serta kendala yang ditemukan beserta rekomendasi perbaikannya.

> ⚠️ **Dokumen hidup:** setiap penambahan/perubahan fitur wajib memperbarui file ini pada commit yang sama. Lihat aturan di [`.agents/rules/status-proyek.md`](../.agents/rules/status-proyek.md).

---

## 1. Ringkasan Hasil Verifikasi

| Pemeriksaan | Perintah | Hasil |
|---|---|---|
| Konfigurasi backend | `php artisan about` | ✅ Laravel 13.44.1, PHP 8.3.33, DB MySQL, storage link aktif |
| Daftar route backend | `php artisan route:list --json` | ✅ 123 route terdaftar |
| Test backend | `vendor\phpunit\phpunit\phpunit --testdox` | ✅ **196 test — 196 lulus (1134 assertions)** (seluruh suite lulus di strict mode fresh DB `ven_testing`, termasuk `AuthRejectionValidationTest`, `AuditKeamananDanViewTest`, `LogSistemTest`, `ForgotPasswordOtpResendTest`, `Gate2StabilizationRegressionTest`, `DiskusiVoiceTest`, `StabilizationAcceptanceTest`, `AuthRefreshAndThrottleTest`, `DeactivatedAccountHidingTest`, `TimezoneIsoUtcTest`, `FcmHttpV1ChannelTest`, `ExhibitionPublishFlowTest`, `SingleSessionLoginTest`, `RekomendasiBerandaTest`, `AiChatAssistantTest`, `DiskusiPrivatFlowTest`, `KatalogPameranTest`, `NotifikasiPrivatTest`, `RiwayatPengajuanPrivatTest`, dan `SetupDatabaseGrantsTest`) |
| Setup & grants DB | `php artisan ven:setup-db` | ✅ **0 warning** (grant `sesi_ruangan_tokens`, `notifications`, `fcm_tokens`, `jobs` selaras di `SetupDatabase::grantUser()`, tanpa `permintaan_gabung_ruangan`) |
| Fallback galat API | `php artisan test --filter=PenanganKesalahanApiTest` | ✅ **9 test lulus** — 401, 403, 404, 405, 422, 500 tanpa kebocoran detail internal + redirect browser & JSON untuk klien API |
| Halaman galat web | `GET /halaman-tidak-ada` | ✅ Blade 404 minimalis (tanpa kartu/dekorasi), mandiri (tanpa aset Vite), merek "Value Exchange Network", respons `text/html`, tanpa tautan ke beranda |
| Akar situs | `GET /` | ✅ HTTP **404** — panel admin tidak terekspos, tidak redirect ke login/beranda |
| API dibuka dari browser | `GET /api/pameran/25` + `Accept: text/html` | ✅ `302` → `/404`, halaman 404 kustom ditampilkan; klien API (`application/json`, wildcard, tanpa Accept) tetap menerima JSON |
| Smoke test API live | `artisan serve` + login `fajri@ven.test` | ✅ Login, `/api/pameran`, `/api/karya/rekomendasi`, `/api/profil`, `/api/pencarian`, `/api/ai/tanya`, `/api/undangan` merespons normal |
| Admin Web Panel | `GET /admin/login` | ✅ HTTP 200 |
| Audit Lighthouse (desktop & mobile) | `npx lighthouse https://VEN.test/ven/backend-api/backend/public/admin/login --preset=desktop` / `--form-factor=mobile` | ✅ **100/100/100/100** (Performance, Accessibility, Best Practices, SEO) pada kedua profil; FCP/LCP 0,23–0,87 s, TBT 0–61 ms, CLS 0; verifikasi 24 November 2026 |
| Export Unity 6 | `Unity.exe -batchmode -quit -projectPath "D:\UNITY\VEN" -executeMethod ExportAndroid.DoExport` | ✅ **Succeeded (`TotalErrors: 0`)** — kapasitas prefab `Template01..04` (`9/9, 14/14, 21/21, 60/60`), `IsPanelItem` (panel lantai vs objek), `SpotlightCutout.shader` + `SpotlightDimOverlay`, tutorial Portrait kamera, & voice bridge `PlayBridge` (LiveKit Android; `VivoxVoiceService` nonaktif di ruang privat Android) + animasi meter suara |
| Build Android & Unity | `.\gradlew.bat :app:assembleDebug --no-daemon` | ✅ **BUILD SUCCESSFUL** setelah sinkronisasi `unityLibrary` dari Unity 6 (`D:\UNITY\VEN`); `AppUIGameActivity.java` & `HapticFeedback.java` terjaga; `ndkVersion` `27.2.12479018` |
| Artefak APK | `app/build/outputs/apk/debug/app-debug.apk` | ✅ Ada (~87,8 MB / `92.028.036` byte; filter ABI `arm64-v8a`) |
| Test Android | `.\gradlew.bat :app:testDebugUnitTest --no-daemon` | ✅ **157 test — 157 lulus (28 suites)** (0 failure, 0 error; termasuk `CreateContentSwitchViewModelTest`, `ApiErrorParserTest`, `UnityDeletePanelConfirmStateTest`, `ForgotPasswordViewModelTest`, `SessionManagerTest`, `ProfileViewModelTest`, `ExploreViewModelTest`, `RequestMeetingViewModelTest`, `ScheduleAndInvitationTest`, `DateFormatterTest`, `AiChatHistoryPruningTest`, `VenStatusIconMapperTest`, `ProfileUiStateTest`) |
| Audit & perapian koding bersih | `git diff --check` + build/test | ✅ Tidak ada `dd/dump`, `!!`, `TODO/FIXME`, import tak terpakai, atau logging debug di rilis; struktur `Route`/`Screen` dipisah sesuai konvensi |

**Catatan lingkungan:** perintah `php` tidak tersedia di PATH. Gunakan path Laragon (`php-8.3.33`), dan tambahkan `--no-daemon` pada Gradle CLI saat Android Studio terbuka untuk mencegah race condition `R.jar`:

```powershell
C:\laragon\bin\php\php-8.3.33-Win32-vs16-x64\php.exe vendor\phpunit\phpunit\phpunit --testdox
```

---

## 2. Modul yang Sudah Selesai dan Berjalan

### 2.1 Backend API (`backend-api/backend`)

| No | Modul | Implementasi / Endpoint | Status |
|:--:|---|---|:--:|
| 1 | Autentikasi, Refresh & OTP | `auth/daftar/kirim-otp`, `auth/daftar`, `auth/masuk`, `auth/refresh` (perpanjang `expires_at` token aktif tanpa race), Google OAuth, `auth/lupa-kata-sandi`, `auth/lupa-kata-sandi/kirim-ulang`, `auth/lupa-kata-sandi/verifikasi-otp` (`periksaTanpaKonsumsi`, `sisa_detik` saat `429`, `ForgotPasswordOtpResendTest`), `auth/reset-kata-sandi`, `auth/keluar`, named rate limiter (`auth-login` 30/mnt, `auth-register` 30/mnt, `auth-forgot` 10/mnt), serta proteksi single-session per akun (`SingleSessionLoginTest`) | ✅ |
| 2 | Keamanan data | AES-256-GCM + Blind Index (`google_id`), Bcrypt, view `v_pengguna_publik`, log keamanan | ✅ |
| 3 | Profil & minat | `profil` (GET/PUT), foto, ganti email via OTP, ganti kata sandi, status akun (`nonaktifkan` menghapus token Sanctum + `FcmToken`; `scopeAktifPemilik` menyembunyikan seluruh karya/pameran/profil hingga login kembali via `DeactivatedAccountHidingTest`), kategori & minat | ✅ |
| 4 | Pameran | CRUD `pameran`, template `model-3d`, rekomendasi & pencarian urut `created_at` (bukan UUID), upload banner, ruangan, `room-dto`, `exhibitions` (dari Unity; menerima `1` panel dinding + `max_objects` sesuai matriks `9/9, 14/14, 21/21, 60/60` dan pesan `422` spesifik via `ExhibitionPublishFlowTest`), serta katalog karya `GET /api/pameran/{pameran}/karya` (`KaryaKatalogResource`, anti-N+1 via `KatalogPameranTest`) | ✅ |
| 5 | Karya | CRUD `karya`, upload media, penyajian file bertanda tangan, rekomendasi (`RekomendasiBerandaTest` terjaga, tanpa penalti karya sendiri terbaru), `scopeAktifPemilik`, update posisi objek | ✅ |
| 6 | Diskusi & Undangan | `undangan` (`index`/`store`/`show`/`status`/`tanggapi`/`batal`/`masuk`/`sesi-aktif`/`riwayat`), `StatusUndangan` (`diproses, disetujui, ditolak, dibatalkan`), `UndanganPolicy`, token sesi pendek `sesi_ruangan_tokens`, normalisasi UTC ISO-8601 (`toIso8601String()`, `TimezoneIsoUtcTest`), pengecekan jendela `durasi_menit` (`bisaDimasukiSekarang()`), otorisasi `PenjagaAksesRuangan` eksklusif host & terundang (tanpa bypass `isAdmin()` dan tanpa `tautan`/`deep_link`), auto-expire via `ven:kedaluwarsakan-undangan` tiap 5 menit, pencegahan bentrok slot < 60 menit, kolom `alasan` terstruktur, voice token privat (`?undangan=`), otomatisasi ruangan privat idempoten (tanpa waiting-approval & tanpa kirim email undangan/pengingat) | ✅ kode + test; ⚠️ voice live menunggu kredensial LiveKit jika belum diisi |
| 7 | Pencarian terpadu | `pencarian` (akun, karya, pameran; filter `scopeAktifPemilik` & urut `created_at`) | ✅ |
| 8 | AI Chat | `ai/tanya` → Google Gemini (`gemini-2.5-flash-lite`), grounding konteks pameran & karya pemilik aktif, penolakan out-of-scope | ✅ |
| 9 | Admin API | pengguna, sanksi (`lockForUpdate`), moderasi karya/pameran, log aktivitas & keamanan | ✅ |
| 10 | Admin Web Panel | Login, akun, posts, exhibitions, activity-log (Blade + Tailwind) | ✅ |
| 11 | 7 Pilar Audit DB | View, hashing, enkripsi, transaksi ACID, locking, backup otomatis, restore verification | ✅ |
| 12 | Command & Scheduler | `ven:setup-db` (`SetupDatabase::grantUser()` dengan grant `sesi_ruangan_tokens`, `notifications`, `fcm_tokens`, `jobs`, tanpa `permintaan_gabung_ruangan`), `ven:initialize-db`, `ven:backup-db`, `ven:restore-db`, `ven:enkripsi-google-id`, `ven:kedaluwarsakan-undangan` (notifikasi push/DB, tanpa email), `ven:seed-privat-aktif` (`SeedSesiPrivatAktif.php`) | ✅ |
| 13 | Penanganan galat API terpusat | `app/Exceptions/PenanganKesalahanApi.php` + `bootstrap/app.php`: semua `/api/*` selalu JSON `{data, message}` untuk 401/403/404/405/413/419/422/429/5xx, tanpa redirect `route('login')` dan tanpa stack trace. Bila endpoint dibuka langsung dari browser (`Sec-Fetch-Mode: navigate`, atau Accept `text/html` + User-Agent Mozilla), browser dialihkan ke `/404` agar tidak melihat JSON mentah | ✅ |
| 14 | Halaman galat web | `resources/views/errors/404.blade.php`: halaman 404 minimalis (logo kecil, angka 404 gradien, satu tombol, tanpa kartu/dekorasi), mendukung mode gelap, mandiri tanpa aset Vite, dan memakai nama aplikasi **Value Exchange Network** | ✅ |
| 15 | Notifikasi Ruang Privat & FCM HTTP v1 | `NotifikasiController` (`/api/notifikasi`, `/api/notifikasi/{id}/baca`, `/api/notifikasi/baca-semua`, `/api/fcm-token`), `NotifikasiUndanganPrivat` (`ShouldQueue`, teks netral tanpa `WIB` + `waktu_iso` UTC, tanpa `deep_link`/`tautan`), `FcmChannel` (**FCM HTTP v1** `messages:send` dengan pure-PHP `openssl_sign` RS256 OAuth2 JWT + cache token, terverifikasi `FcmHttpV1ChannelTest`), `FcmToken`, pembersihan token di `AuthController::logout()` & `ProfilController::updateStatus('nonaktifkan')`, `NotifikasiPrivatTest` | ✅ (database + queue + FCM HTTP v1 terverifikasi; push live aktif saat kredensial service account FCM diisi) |

Dokumentasi teknis: `backend-api/backend/docs/`.

### 2.2 Aplikasi Android (`ven-mobile`)

| No | Modul | Bukti Implementasi | Status |
|:--:|---|---|:--:|
| 1 | Splash, Login, Register, OTP, Sesi Persisten & Multi-Akun | `ui/screens/auth/*` (termasuk `ForgotPasswordViewModel`, `VerifyOtpScreen`, `ResetPasswordScreen`: kirim ulang OTP lupa kata sandi, timer sesi OTP 10 menit, sinkronisasi cooldown 429, pemulihan OTP habis dari layar reset kata sandi), `ApiLogin` (`auth/refresh`, `lupa-kata-sandi/kirim-ulang`, `lupa-kata-sandi/verifikasi-otp`), `ApiRegister`, `SessionManager` (`SavedAccount` + `clearActiveSession()` tanpa menghapus akun tersimpan lain), `AccountSwitcherBottomSheet`, serta `AppNavigation` reaktif terhadap `StateFlow` sesi | ✅ |
| 2 | Onboarding minat | `InterestViewModel` → `ApiProfil.kategori()` / `minat()` | ✅ |
| 3 | Home feed & rekomendasi | `HomeViewModel` (hoisted di `AppNavHost`, stale-while-revalidate) → `ApiHome` (`karya/rekomendasi`, `pameran/rekomendasi`), pull-to-refresh, double-tap tab, ikon lonceng notifikasi + badge di `VexTopBar.Home` (`HomeScreen.kt`), **tanpa** bagian `"Segera hadir"` maupun kartu pintasan Ruang Privat (akses ruang privat eksklusif di tab Schedule) | ✅ |
| 4 | Explore & pencarian | `ExploreViewModel` (hoisted di `AppNavHost`) → `ApiPencarian`; menjaga cache discovery saat mengetik/hapus query, state loading awal non-prematur (tidak menampilkan `"Connection Interrupted"` saat masih memuat), filter kategori, riwayat query per-akun, grid 3 kolom | ✅ |
| 5 | Profil & User Profile | `ProfileViewModel` (hoisted di `AppNavHost`, parallelisasi 6 panggilan via `coroutineScope`, `minat()` non-fatal, refresh otomatis pasca `CreatePost`/`EditPost`/`EditExhibit`/Unity), `ProfileScreen` & `UserProfileDetailScreen` (`ProfileHeader`, `ProfileSkillsBottomSheet`, Account Switcher), klik profil sendiri langsung ke tab `Profile` | ✅ |
| 6 | Settings akun | `SettingsScreen` + `AccountSwitcherBottomSheet` (pindah/tambah akun tanpa logout akun tersimpan lain), ganti email/kata sandi (`VexPopup`), status akun, tema gelap/terang, serta halaman **Privacy Policy** (`SettingsPrivacyScreen`) dan **Help** (`SettingsHelpScreen`: FAQ akordeon, pintasan akun, kontak surel) | ✅ |
| 7 | Buat pameran (template & info) | `CreateExhibitViewModel`, upload banner via `ApiPameran` | ✅ |
| 8 | Viewer 3D & Editor Unity | `VenApplication` + `VenUnityActivity` (inisialisasi `ApiClient` & sync token/baseUrl di proses `:unity` via intent extras), `UnityLoadingScreen`, `UnityLauncher`, `room-dto`, `UnityBridge.kt` (JSON v1 + IPC voice `:main` ↔ `:unity`), `ExhibitionCatalogSheet.kt` (animasi scrim/sheet simetris, drag-to-dismiss header & `NestedScrollConnection` grid, tanpa tombol Tutup), sync `unityLibrary` (kapasitas `9/9, 14/14, 21/21, 60/60`, `IsPanelItem` panel lantai vs objek, validasi/pesan gagal publish di `ExhibitionEditorUI`/`EditorLandscapeHUD`/`ExhibitionPublisher`, `SpotlightCutout.shader` + `SpotlightDimOverlay` membulat selaras, tutorial Portrait `"Ganti Sudut Kamera"`, `PlayScreenUI`/`PlayBridge` voice ruang privat LiveKit Android & animasi `LevelFill`/`pulseScale`, `VivoxVoiceService` nonaktif di ruang privat Android) + proteksi `HapticFeedback.java` & `AppUIGameActivity.java` | ✅ |
| 9 | AI Chat | `AiChatViewModel` → `ApiAiChat`, `AiChatInput` adaptif tema (`DarkVexColors.fieldPill` `#2E2E34`, border & tombol kirim kontras tinggi di Light & Dark mode), `AiChatEmptyState` & `ChatMessageAi` kontras ditingkatkan, riwayat chat terisolasi per akun | ✅ |
| 10 | Theme engine | `ThemePreferences`, Material 3, `LocalTextSelectionColors` selaras `colors.primary` | ✅ |
| 11 | Multi-bahasa | `AppLanguage`, `VenApplication`, `locales_config.xml`, `AppCompatDelegate`, EN default & ID | ✅ |
| 12 | Schedule (Jadwal Undangan) | `ScheduleViewModel` → `ApiUndangan`, **satu-satunya** akses ke ruang privat (`PrivateRoomEntryCoordinator.kt`), tanpa tombol/ikon notifikasi di TopBar Schedule, tanpa `tautan`/`deep_link`/`Salin Link`, waktu **24 jam lokal** (tanpa AM/PM & `WIB`), durasi rapat netral (`Estimasi durasi: %1$d menit`), `VenStatusIconMapper`, tab Approved/Waiting/Request/History, refresh/gating `isJoinable` | ✅ |
| 13 | Request Meeting (UC-17) | `RequestMeetingViewModel` → `ApiUndangan.createUndangan`, format ISO-8601 dengan offset zona waktu lokal (`OffsetDateTime`), input **24 jam lokal** (tanpa `PeriodToggleBox` AM/PM), durasi netral sebagai estimasi, validasi tanggal/waktu lampau, catatan | ✅ |
| 14 | Riwayat Undangan di Settings | `PrivateHistoryScreen.kt` (`Screen.SettingsHistory`) tersambung ke `GET /api/undangan/riwayat` dengan waktu **24 jam lokal** (tanpa `WIB`), durasi netral, filter peran & status via `VenStatusIconMapper` | ✅ |
| 15 | Penguatan keamanan mobile | `util/SecurePrefs` (AES-256-GCM AndroidKeyStore) + `SessionManager` terenkripsi; `ApiClient` logging BODY hanya debug & `setBaseUrl` menolak non-HTTPS di release; `network_security_config.xml`, `backup_rules`/`data_extraction_rules`, activity Unity `exported=false`, `proguard-rules.pro` siap (minify off), cooldown OTP registrasi | ✅ |
| 16 | Polish UI & konsistensi design token | `VenStatusIconMapper.kt`, `android:autofilledHighlight` `@android:color/transparent` (`values/themes.xml` & `values-night/themes.xml`) + `LocalTextSelectionColors` sehingga field error tidak berkotak kuning, konsistensi `colors.danger` di `VexTextField`/`VexTextArea`, `VexButton.Outline` adaptif tema, `ProfileHeader` selaras | ✅ |
| 17 | Buat Post / unggah karya | `CreatePostRoute.kt`, `CreatePostViewModel.kt`, `CreatePostScreen.kt`, `ApiKarya.kt` → `POST /api/karya` (langsung refresh Home/Explore/Profile) | ✅ |
| 18 | Perubahan UI login (Daffa) | Field Boxed + label di Login/Register, `VexButtonShape.Boxed` pada tombol login/register/lupa sandi via `VexButton.kt` | ✅ |
| 19 | Voice chat ruangan privat (LiveKit) & IPC `:unity` | `PrivateRoomEntryCoordinator.enterPrivateRoom()` (dengan izin `RECORD_AUDIO` di `ScheduleScreen`) memanggil `ApiUndangan.getVoiceToken(...)` & menjalankan `VoiceChatService.mulai(...)` (graceful fallback bila 503); `KlienVoiceLivekit` menghitung `inputLevel` (`0f..1f`); IPC package-scoped `SET_MIC`/`TOGGLE_MIC`/`LEAVE`/`REQUEST_STATE` ↔ `STATE` menghubungkan `VoiceChatService` (`:main`) ke `VenUnityActivity`/`UnityBridge` (`:unity`) → `PlayBridge.OnBridgeMessage` (`LevelFill` & `pulseScale` di `PlayScreenUI.cs`); ruang publik tetap `PillNonVoice` (`canSpeak = false`) | ✅ kode + test + `assembleDebug`; ⚠️ uji audio live 2 perangkat menunggu kredensial LiveKit |
| 20 | Routing ruangan privat (Join Room → Unity) | `PrivateRoomEntryCoordinator.enterPrivateRoom()` (eksklusif via `ScheduleScreen`) memanggil `POST /api/undangan/{id}/masuk` (`sesi_ruangan_tokens`), memulai voice LiveKit, mengantrekan `session_init` JSON v1 ke `UnityBridge`, dan membuka `UnityLauncher.createPrivateRoomIntent` (tanpa bypass/tautan/fallback publik) | ✅ kode + test + `assembleDebug`; ⚠️ uji live 2 perangkat menyusul setelah kredensial LiveKit |
| 21 | Splash native + Intro pra-login | `core-splashscreen` + `Theme.VEN.Splash` + `ic_splash_logo.xml` + `installSplashScreen()`; `SplashScreen.kt`; `ui/screens/onboarding/Intro*`; `OnboardingPreferences` + `StartDestinationResolver` | ✅ kode + test + `assembleDebug` |
| 22 | Notifikasi Ruang Privat & Push Native | Entri notifikasi **hanya di Home** (`VexTopBar.Home` + ikon lonceng `ic_notification_bell`), redesain `NotificationListScreen.kt` minimalis (surface datar `0.dp`, border `1.dp`, waktu **24 jam lokal**), `FcmTokenManager.kt` (`seen_notif_ids` terikat, `ic_notification_bell`, buka `MainActivity` tanpa `ven://`), serta `NotificationPollJobService.kt` (`JobScheduler` API 25+ & polling foreground `MainActivity`) untuk notifikasi perangkat native | ✅ |

### 2.3 Artefak Pendukung

- **Postman:** `postman/` berisi koleksi *VEN API - Complete Routes Test*, *VEN Audit Keamanan & Database* (7 folder), *VEN API - Pengguna & Auth Tests*, beserta environment.
- **Dokumentasi:** `backend-api/backend/docs/` (7 pilar + panduan test) dan `ven-mobile/docs/DESIGN.md`.
- **APK debug:** `ven-mobile/app/build/outputs/apk/debug/app-debug.apk`.
- **Unity:** modul `unityLibrary` sudah di-include di `settings.gradle.kts` dan activity Unity terdaftar di `AndroidManifest.xml`.

---

## 3. Bagian yang Masih Mock / Belum Tersambung ke Backend

| Fitur | Lokasi | Kondisi |
|---|---|---|
| Publish pameran dari editor Compose | `ven-mobile/.../create/exhibit/editor/ExhibitEditorViewModel.kt:156` (`delay(800)`) | Simulasi; tidak menyimpan ke database. Jalur yang benar adalah Unity (`Screen.CreateExhibitEditor` → `UnityLoadingScreen`) |

> **Catatan 20 November 2026:** Create Post tidak lagi mock — sudah tersambung ke `POST /api/karya` lewat `ApiKarya.kt` (lihat modul 2.2 nomor 17). Editor pameran Compose dikembalikan sesuai keputusan pengguna; alur publish-nya tetap simulasi (sebelumnya memang demikian), sedangkan edit 3D produksi lewat Unity.

---

## 4. Kendala dan Rekomendasi Perbaikan

### Prioritas Tinggi

✅ **Tidak ada.** Kendala `objek.id_pameran` pada DB `ven` sudah terselesaikan (lihat "Kendala yang Sudah Diperbaiki", 20 Nov 2026).

### Prioritas Sedang

| No | Kendala | Dampak | Rekomendasi |
|:--:|---|---|---|
| 1 | Kredensial LiveKit kosong (`LIVEKIT_API_KEY`/`SECRET`; `LIVEKIT_URL` placeholder di `backend-api/backend/.env.example`) | Endpoint `/api/ruangan/{id}/voice` mengembalikan 503; voice chat belum bisa diuji live | Daftar LiveKit Cloud (tier gratis) atau self-host Docker, lalu isi `.env`; smoke test 2 emulator: A buat pameran → B request meeting → A approve → keduanya Join Room (voice tersambung, mute lewat notifikasi) |
| 2 | Proyek sumber Unity 6 berada di `D:\UNITY\VEN\` (di luar repo Git); hanya hasil export yang disinkronkan ke `ven-mobile/unityLibrary` (`robocopy /MIR`) | Perubahan scene/script Unity tidak ikut ter-track di repo VEN; sinkronisasi ulang berisiko menimpa `HapticFeedback.java` & `AppUIGameActivity.java` bila tidak di-restore (`ven-mobile/unityLibrary/src/main/java/com/unity3d/player/appui/`). Token Bearer juga masih diteruskan lewat intent extra ke proses `:unity` (`UnityLauncher` → `UnityBridge`, meski `exported="false"`) | Pertahankan prosedur sync `robocopy /MIR` + `git checkout --` untuk `HapticFeedback.java` & `AppUIGameActivity.java` sesuai `AGENTS.md` poin 7; jangka panjang: track `D:\UNITY\VEN\` pada repo/submodule terpisah dan kirim token via mekanisme IPC terbatas |
| 3 | R8/obfuskasi (`isMinifyEnabled = false` di `ven-mobile/app/build.gradle.kts:57`) masih nonaktif | APK release mudah dibedah; `proguard-rules.pro` sudah disiapkan (keep rules Gson/Retrofit/UnityBridge) | Aktifkan `isMinifyEnabled = true` lalu smoke test build release di perangkat fisik (Unity + Gson + LiveKit/WebRTC) sebelum rilis |

### Prioritas Rendah / Lingkungan

| No | Kendala | Rekomendasi |
|:--:|---|---|
| 1 | `BASE_URL` mobile default `http://10.0.2.2:8000/api/` (`ven-mobile/.env.example:2`) | Hanya untuk emulator langsung; untuk emulator/HP fisik via USB gunakan `http://127.0.0.1:8000/api/` + `adb reverse tcp:8000 tcp:8000`. Pastikan URL HTTPS dipakai saat rilis (release build menolak base URL non-HTTPS) |
| 2 | APK debug berukuran ~87,7 MB (`91.951.676` byte, `abiFilters` `arm64-v8a`) karena Unity binary | Pertimbangkan Android App Bundle (AAB) atau ABI split saat rilis produksi |
| 3 | `php` tidak ada di PATH sistem Windows | Gunakan path Laragon (`C:\laragon\bin\php\php-8.3.33-Win32-vs16-x64\php.exe`) atau tambahkan ke environment variable |
| 4 | `GOOGLE_SERVER_CLIENT_ID` di `.env` berformat non-standar (`glowing-icon-510605-m1.apps.googleusercontent.com`) | Client ID Google OAuth umumnya berawalan angka; verifikasi nilai Web Client ID di Google Cloud Console agar login Google tidak gagal di produksi |

---

## 5. Kesimpulan

- **Backend:** Modul inti dan paket stabilisasi R1–R5 (auth + `POST /api/auth/refresh` + named rate limiters + kirim ulang & verifikasi sesi OTP lupa kata sandi, profil + `scopeAktifPemilik` + pembersihan `FcmToken` saat nonaktif, pameran + katalog 3D `KaryaKatalogResource` + validasi publish `1` panel dinding & `max_objects`, karya, undangan Fase A & D tanpa `tautan`/`deep_link`/bypass admin, normalisasi UTC ISO-8601 tanpa `WIB`, **notifikasi database + queue + FCM HTTP v1**, voice privat-only + room-dto ruangan privat, pencarian Discovery luar-minat urut `created_at`, admin, audit keamanan, backup/restore, AI live Gemini) merespons normal dengan **123 route terdaftar**. Seluruh suite PHPUnit **188/188 lulus (1095 assertions)** di strict mode fresh DB `ven_testing`, serta `php artisan ven:setup-db` selaras (**0 warning**).
- **Android & Unity:** Seluruh alur stabilisasi R1–R5 & pembaruan kirim ulang OTP lupa kata sandi selesai dan terverifikasi (`:app:testDebugUnitTest` **145/145 lulus** dalam **25 suites**; Unity 6 `ExportAndroid.DoExport` **Succeeded, `TotalErrors: 0`**; `:app:assembleDebug --no-daemon` **BUILD SUCCESSFUL**, `app-debug.apk` `93.126.195` byte / `~88,8 MB`). Fitur mencakup autentikasi persisten + Account Switcher (`SavedAccount`), kirim ulang OTP & timer sesi lupa kata sandi, hoisting `Home`/`Explore`/`Profile` ViewModel tanpa error prematur saat loading, penghapusan `"Segera hadir"` / pintasan ruang privat dari Home, entri notifikasi khusus di Home + `NotificationListScreen` minimalis + `NotificationPollJobService` (`JobScheduler`), Schedule sebagai akses eksklusif ruang privat (waktu **24 jam lokal** tanpa AM/PM/`WIB`, durasi netral, tanpa `tautan`), AI Chat adaptif tema gelap/terang, `android:autofilledHighlight` transparan, animasi & drag-to-dismiss `ExhibitionCatalogSheet` tanpa tombol Tutup, Unity editor kapasitas `9/9, 14/14, 21/21, 60/60` + `IsPanelItem` + `SpotlightCutout.shader` + tutorial Portrait kamera, serta **verifikasi voice chat (`Tambahan #9`)**: jalur `PrivateRoomEntryCoordinator` -> `VoiceChatService` (LiveKit) <-> IPC lintas proses `:main` ↔ `:unity` -> `PlayBridge`/`PlayScreenUI` (`LevelFill` & `pulseScale`) telah terpasang dan terkompilasi, `VivoxVoiceService` dinonaktifkan pada ruang privat Android agar `AudioRecord` tidak bentrok, ruang publik tetap `PillNonVoice`, serta `HapticFeedback.java` & `AppUIGameActivity.java` tetap terjaga.
- **Keamanan mobile:** token & data sesi terenkripsi AES-256-GCM (AndroidKeyStore), inisialisasi `ApiClient` aman lintas proses `:main` & `:unity`, logging HTTP hanya di debug, release HTTPS-only dengan pengecualian emulator pada debug, prefs sensitif dikecualikan dari backup, activity Unity non-exported, service voice `exported=false` + `foregroundServiceType="microphone"`, `proguard-rules.pro` siap (minify menunggu smoke test perangkat).
- **Dummy data dihapus total** dari controller web admin (`AdminAccountController`, `AdminPostController`, `AdminExhibitionController`, `AdminLogController`) serta jalur production mobile — seluruh daftar menampilkan empty state asli saat data kosong.
- **Belum selesai:** kredensial LiveKit (voice audio live 2 perangkat menunggu `LIVEKIT_URL`/`API_KEY`/`SECRET` di `.env`), smoke test 2 perangkat untuk voice + ruangan privat, publish pameran dari editor Compose (`ExhibitEditorViewModel.kt:156`, alur mock `delay(800)` sesuai keputusan pengguna).

---

## 6. Cara Verifikasi Ulang

```powershell
# Backend
cd backend-api/backend
$php = "C:\laragon\bin\php\php-8.3.33-Win32-vs16-x64\php.exe"
& $php artisan about
& $php artisan route:list
& $php artisan migrate --database=mysql_dba
& $php artisan ven:setup-db
& $php artisan ven:seed-privat-aktif
& $php vendor\phpunit\phpunit\phpunit --testdox
& $php vendor\phpunit\phpunit\phpunit tests/Feature/Gate2StabilizationRegressionTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/DiskusiVoiceTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/StabilizationAcceptanceTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/AuthRefreshAndThrottleTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/DeactivatedAccountHidingTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/TimezoneIsoUtcTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/FcmHttpV1ChannelTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/ExhibitionPublishFlowTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/DiskusiPrivatFlowTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/KatalogPameranTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/NotifikasiPrivatTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/RiwayatPengajuanPrivatTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Unit/SetupDatabaseGrantsTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/PenanganKesalahanApiTest.php

# Unity 6 — batch export Android (pastikan Unity Editor GUI tertutup)
& "C:\Program Files\Unity\Hub\Editor\6000.3.25f1\Editor\Unity.exe" -batchmode -quit -projectPath "D:\UNITY\VEN" -executeMethod ExportAndroid.DoExport -logFile "$env:TEMP\unity_export.log"
robocopy "D:\UNITY\export_output\unityLibrary" "ven-mobile\unityLibrary" /MIR

# Restore file Java Unity yang dilindungi setelah sync robocopy /MIR dari D:\UNITY\VEN (dari root repo)
git checkout -- ven-mobile/unityLibrary/src/main/java/com/unity3d/player/appui/HapticFeedback.java ven-mobile/unityLibrary/src/main/java/com/unity3d/player/appui/AppUIGameActivity.java

# Android — build & unit test (--no-daemon saat Android Studio terbuka)
cd ven-mobile
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest --no-daemon --stacktrace
.\gradlew.bat :app:assembleDebug --no-daemon

# Smoke test API live (terminal terpisah)
cd ..\backend-api\backend
& $php artisan serve --host=127.0.0.1 --port=8000
# Login & Refresh: POST /api/auth/masuk -> POST /api/auth/refresh (Bearer token)
# Body login: {"identitas":"fajri@ven.test","kata_sandi":"password123"}
# Undangan & Riwayat: GET /api/undangan, GET /api/undangan/sesi-aktif, GET /api/undangan/riwayat (Bearer token; tanpa tautan/deep_link)
# Notifikasi: GET /api/notifikasi, POST /api/notifikasi/baca-semua, POST /api/fcm-token (Bearer token)
# Voice privat: GET http://127.0.0.1:8000/api/ruangan/{id_ruangan}/voice (Bearer token; 503 tanpa kredensial LiveKit)
# Room-dto privat: GET http://127.0.0.1:8000/api/ruangan/{id_ruangan}/room-dto (Bearer token)
# AI Tanya: POST http://127.0.0.1:8000/api/ai/tanya (Bearer token)
# Halaman 404 web: GET http://127.0.0.1:8000/halaman-tidak-ada
# Browser membuka API: GET http://127.0.0.1:8000/api/pameran/25 + Accept text/html → 302 /404
# Klien API: GET http://127.0.0.1:8000/api/pameran/25 (+ Accept application/json) → 401 JSON
```

**Database:** test wajib memakai `ven_testing`; database aplikasi adalah `ven` (migrasi lokal wajib `--database=mysql_dba`). Jangan arahkan test ke `ven`.
