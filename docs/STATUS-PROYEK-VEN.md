# Status Proyek VEN — Daftar Modul, Verifikasi, dan Kendala

> **Tanggal verifikasi:** 1 Desember 2026
>
> **Branch aktif:** `main`
>
> **Commit terakhir:** commit ini (penyelarasan `AGENTS.md`, `.agents/rules/`, dan pembaruan status pra-merge Fase A–D serta perbaikan Unity/UI/CI); baseline kode `9487578` (lanjutan `164abf4`, `226c830`, `fa775cb`, `d5730db`, `93245ad`).
>
> **Perubahan 30 November – 1 Desember 2026 (Fase A–D Ruang Privat, Katalog 3D, Notifikasi, Riwayat, Perbaikan Unity/UI/CI & Penyelarasan Aturan):**
> - **Backend (`backend-api/backend`, `164abf4..9487578`):** Hapus lobby *waiting-approval* (`PermintaanGabungRuangan`), tambah status `StatusUndangan::Dibatalkan`, `UndanganPolicy`, tabel `sesi_ruangan_tokens`, endpoint `POST /api/undangan/{undangan}/batal`, `POST /api/undangan/{undangan}/masuk`, `GET /api/undangan/sesi-aktif`, `GET /api/undangan/riwayat`, dan `GET /api/pameran/{pameran}/karya` (`KaryaKatalogResource`, anti-N+1); sistem notifikasi ruang privat (`NotifikasiController`, `NotifikasiUndanganPrivat` `ShouldQueue` 6 event idempoten, `FcmChannel`, `FcmToken`, pembersihan token saat logout); sinkronisasi grant `SetupDatabase::grantUser()` (`sesi_ruangan_tokens`, `notifications`, `fcm_tokens`, `jobs`), command `ven:seed-privat-aktif`, serta perbaikan fixture `Model3D::create` (`kapasitas`, `gambar`) di `NotifikasiPrivatTest` untuk strict mode fresh DB CI.
> - **Android & Unity (`ven-mobile` & `D:\UNITY\VEN`, `164abf4..9487578`):** Hapus `PrivateRoomWaitingScreen` & `UnityScheduleSheet`; tambah `PrivateRoomEntryCoordinator`, kontrak JSON v1 `UnityBridge` (`pendingMessages` queue sampai `ready`), `ExhibitionCatalogSheet`, `VenStatusIconMapper` (single source of truth dark/light), non-blocking `ApiUndangan.getSesiAktif()` di `HomeViewModel` + carousel Ruang Privat di `HomeScreen`, `NotificationListScreen` + `FcmTokenManager` + badge di `ScheduleScreen`, `PrivateHistoryScreen` (`Screen.SettingsHistory`), serta pembersihan pill hijau/voice card redundant di `EventListItem` & `EventDetailSheet`. Sinkronisasi `unityLibrary` (`InfoButton/Icon` child Button Spotlight Tour, `voice.Join` khusus ruang privat & pemilik pameran, `micIcons` khusus `MicButton`, hapus `idlePulse`) dengan proteksi `HapticFeedback.java` & 0-warning `AppUIGameActivity.java`.
> - **Tata Kelola (`AGENTS.md` & `.agents/rules/`):** Perbarui `AGENTS.md` (layer `Unity 3D Library`, poin 7–10 dari proposal pembelajaran dengan kejelasan suffix `/api/` untuk `BASE_URL` Android, skill `code-comments`) dan selaraskan `.agents/rules/clean-code.md` & `.agents/rules/status-proyek.md` (`no-git-push.md` dipertahankan utuh).
> - **Verifikasi:** PHPUnit backend **164/164 PASS (801 assertions)** (`123` route terdaftar); Android `:app:testDebugUnitTest` **117/117 PASS**; Unity export & `:app:assembleDebug` **BUILD SUCCESSFUL (0 warning baru)** dengan artefak `app-debug.apk` `91.789.784` byte (`~87,5 MB`, `arm64-v8a`).
>
> **Perubahan 28 November 2026 (Discovery Explore di Luar Minat + Filter Kategori):**
> - **Backend (`backend-api/backend`):** `PencarianController` memvalidasi `kategori[]`, `exclude`, dan `refresh`; Discovery karya/pameran mendukung konten di luar kategori minat pengguna (fallback semua kategori bila kosong); tanpa filter keyword tetap lintas kategori, dengan filter hasil keyword dibatasi ke kategori terpilih; filter eksplisit mengalahkan aturan luar-minat; `tipe=pameran` mendukung filter kategori melalui karya. Respons pameran kini menyertakan `kategori` perwakilan dari karya pertama (bukan `tipe`).
> - **Android (`ven-mobile`):** `ExploreViewModel` memuat kategori dari API (fallback 14 kategori), mengirim filter saat sheet ditutup, memuat karya Discovery, menyimpan riwayat query nyata (`ExploreHistoryPreferences`, maks 10), menghapus fallback hasil kosong ke Discovery, serta menampilkan state loading/error/empty. Discovery kembali berupa grid karya 3 kolom tanpa seksi pameran; badge kategori di kartu dihapus sehingga kartu hanya menampilkan gambar/judul; `ExploreScreen` menambahkan submit keyboard SearchBar dan tombol filter tetap tampil saat pencarian aktif. `selectedCategories` kini dikirim sebagai `kategori[]` (key ber-bracket agar diparse Laravel sebagai array) pada `searchSemua`, `searchKarya`, dan `searchPameran`; menutup sheet saat hasil aktif mengulang pencarian dengan filter terbaru.
> - **Verifikasi:** PHPUnit `PencarianTest` + `PencarianDiscoveryTest` **19/19 lulus (83 assertions)**; suite penuh backend **146 test (136 lulus, 10 gagal non-Explore)**. Android `:app:testDebugUnitTest --offline` **115/115 lulus**; `:app:compileDebugKotlin` dan `:app:assembleDebug` sukses. Smoke emulator: Discovery/Home/Profil tanpa badge kategori (gambar/judul saja); filter `3D` + keyword `robot` berhasil menampilkan hasil tanpa error.
>
> **Perubahan 27 November 2026 (Perbaikan Fitur Penjadwalan, Undangan Diskusi, Jendela Sesi 15 Menit & Proteksi Ruangan Privat):**
> - **Backend (`backend-api/backend`):**
>   - Timezone & Database: Normalisasi penyimpanan `waktu` undangan ke UTC (`CarbonImmutable::parse()->utc()`) untuk mengatasi pergeseran jam lokal, penambahan kolom `alasan` via migrasi pada `undangan`, validasi `AjukanUndanganRequest` & `TanggapiUndanganRequest` dengan guard jadwal lampau (HTTP 409) dan penolakan bentrok sesi < 60 menit (HTTP 409).
>   - Jendela Sesi & Otorisasi: Implementasi `JendelaSesi` (-15m s.d. +15m) dan `PenjagaAksesRuangan` untuk `room-dto` dan Edgegap server (`/api/room-server/{roomKey}` & `/api/ruangan/{id}/server`); `LayananTokenVoice` mendukung query `?undangan=` untuk pemilihan sesi spesifik; `PameranController::storeRuangan` idempoten via `firstOrCreate`.
>   - Scheduled Command: `ven:kedaluwarsakan-undangan` (`KedaluwarsakanUndangan.php`) dijadwalkan tiap 5 menit untuk menandai undangan `diproses` yang terlewat > 15 menit menjadi `ditolak` dengan alasan terstruktur.
> - **Android (`ven-mobile`):**
>   - Formatting & Waktu: `DateFormatter` mendukung parsing offset ISO 8601 (`+07:00` / `Z`), utilitas `isPastWithGrace` dan `isWithinSessionWindow`; `RequestMeetingViewModel` mengirim waktu dengan `ISO_OFFSET_DATE_TIME` dan menginjeksi clock; kalender menonaktifkan (`isEnabled = false`) tanggal lampau.
>   - Schedule State & UI: Paginasi `loadMore()`, sorting berbasis waktu (approved/waiting urut naik, riwayat urut turun), toleransi 15 menit ke tab riwayat, auto-refresh 60 detik & tick 30 detik; Join Room dipagari `isJoinable` (hanya aktif dalam jendela sesi); `EventDetailSheet` menampilkan hint jendela sesi, alasan penolakan/kedaluwarsa, dan tombol salin kode sesi (tautan).
>   - Integrasi Unity & Voice: `UnityLauncher` me-reset `UnityBridge.currentRoomJson = null` dan menghapus pre-populasi mock; `UnityBridge` mengirim `OnRoomError` jika ruangan privat ditolak (mencegah bypass fallback publik); `VoiceChatViewModel` dan `ApiUndangan` meneruskan `idUndangan` ke endpoint voice token.
> - **Verifikasi:** PHPUnit backend (`DiskusiUndanganTest`, `DiskusiVoiceTest`, `DiskusiRuanganRoomDtoTest`, `EdgegapServerTest`, `KedaluwarsakanUndanganTest`, `PameranRuanganTest`) **36/36 lulus (104 assertions)**; Android unit tests (`:app:testDebugUnitTest --offline`) **99/99 lulus (0 failure, 0 error)**.
>
> **Lingkungan:** Windows + Laragon, PHP 8.3.33, Laravel 13.44.1, MySQL, Android Gradle 9.6.0, Unity 6 (`D:\UNITY\VEN`)

Dokumen ini merangkum hasil audit langsung terhadap repositori: modul apa yang sudah selesai, apakah benar-benar bisa dijalankan, bagian mana yang masih berupa mock, serta kendala yang ditemukan beserta rekomendasi perbaikannya.

> ⚠️ **Dokumen hidup:** setiap penambahan/perubahan fitur wajib memperbarui file ini pada commit yang sama. Lihat aturan di [`.agents/rules/status-proyek.md`](../.agents/rules/status-proyek.md).

---

## 1. Ringkasan Hasil Verifikasi

| Pemeriksaan | Perintah | Hasil |
|---|---|---|
| Konfigurasi backend | `php artisan about` | ✅ Laravel 13.44.1, PHP 8.3.33, DB MySQL, storage link aktif |
| Daftar route backend | `php artisan route:list --json` | ✅ 123 route terdaftar |
| Test backend | `vendor\phpunit\phpunit\phpunit --testdox` | ✅ **164 test — 164 lulus (801 assertions)** (seluruh suite lulus di strict mode fresh DB `ven_testing`, termasuk `DiskusiPrivatFlowTest`, `KatalogPameranTest`, `NotifikasiPrivatTest`, `RiwayatPengajuanPrivatTest`, dan `SetupDatabaseGrantsTest`) |
| Setup & grants DB | `php artisan ven:setup-db` | ✅ **0 warning** (grant `sesi_ruangan_tokens`, `notifications`, `fcm_tokens`, `jobs` selaras di `SetupDatabase::grantUser()`, tanpa `permintaan_gabung_ruangan`) |
| Fallback galat API | `php artisan test --filter=PenanganKesalahanApiTest` | ✅ **9 test lulus** — 401, 403, 404, 405, 422, 500 tanpa kebocoran detail internal + redirect browser & JSON untuk klien API |
| Halaman galat web | `GET /halaman-tidak-ada` | ✅ Blade 404 minimalis (tanpa kartu/dekorasi), mandiri (tanpa aset Vite), merek "Value Exhibition Network", respons `text/html`, tanpa tautan ke beranda |
| Akar situs | `GET /` | ✅ HTTP **404** — panel admin tidak terekspos, tidak redirect ke login/beranda |
| API dibuka dari browser | `GET /api/pameran/25` + `Accept: text/html` | ✅ `302` → `/404`, halaman 404 kustom ditampilkan; klien API (`application/json`, wildcard, tanpa Accept) tetap menerima JSON |
| Smoke test API live | `artisan serve` + login `fajri@ven.test` | ✅ Login, `/api/pameran`, `/api/karya/rekomendasi`, `/api/profil`, `/api/pencarian`, `/api/ai/tanya`, `/api/undangan` merespons normal |
| Admin Web Panel | `GET /admin/login` | ✅ HTTP 200 |
| Audit Lighthouse (desktop & mobile) | `npx lighthouse https://VEN.test/ven/backend-api/backend/public/admin/login --preset=desktop` / `--form-factor=mobile` | ✅ **100/100/100/100** (Performance, Accessibility, Best Practices, SEO) pada kedua profil; FCP/LCP 0,23–0,87 s, TBT 0–61 ms, CLS 0; verifikasi 24 November 2026 |
| Build Android & Unity | `.\gradlew.bat :app:assembleDebug --no-daemon` | ✅ **BUILD SUCCESSFUL (0 warning baru)** setelah export Unity 6 (`D:\UNITY\VEN`); `AppUIGameActivity.java` & `HapticFeedback.java` terjaga; `ndkVersion` `27.2.12479018` |
| Artefak APK | `app/build/outputs/apk/debug/app-debug.apk` | ✅ Ada, 91.789.784 byte (~87,5 MB; filter ABI `arm64-v8a`) |
| Test Android | `.\gradlew.bat :app:testDebugUnitTest --no-daemon` | ✅ **117 test — 117 lulus** (0 failure, 0 error; termasuk `VenStatusIconMapperTest` & non-blocking `HomeViewModel`) |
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
| 1 | Autentikasi & OTP | `auth/daftar/kirim-otp`, `auth/daftar`, `auth/masuk`, Google OAuth, `auth/lupa-kata-sandi`, `auth/reset-kata-sandi`, `auth/keluar`, throttle | ✅ |
| 2 | Keamanan data | AES-256-GCM + Blind Index (`google_id`), Bcrypt, view `v_pengguna_publik`, log keamanan | ✅ |
| 3 | Profil & minat | `profil` (GET/PUT), foto, ganti email via OTP, ganti kata sandi, status akun, kategori & minat | ✅ |
| 4 | Pameran | CRUD `pameran`, template `model-3d`, rekomendasi, upload banner, ruangan, `room-dto`, `exhibitions` (dari Unity), serta katalog karya `GET /api/pameran/{pameran}/karya` (`KaryaKatalogResource`, anti-N+1 via `KatalogPameranTest`) | ✅ |
| 5 | Karya | CRUD `karya`, upload media, penyajian file bertanda tangan, rekomendasi, update posisi objek | ✅ |
| 6 | Diskusi & Undangan | `undangan` (`index`/`store`/`show`/`status`/`tanggapi`/`batal`/`masuk`/`sesi-aktif`/`riwayat`), `StatusUndangan` (`diproses, disetujui, ditolak, dibatalkan`), `UndanganPolicy`, token sesi pendek `sesi_ruangan_tokens`, normalisasi UTC, pembatasan jendela sesi 15 menit (`JendelaSesi`), otorisasi `PenjagaAksesRuangan` untuk `room-dto` & Edgegap server, auto-expire via `ven:kedaluwarsakan-undangan` tiap 5 menit, pencegahan bentrok slot < 60 menit, kolom `alasan` terstruktur, voice token privat (`?undangan=`), otomatisasi ruangan privat idempoten (tanpa waiting-approval) | ✅ kode + test; ⚠️ voice live menunggu kredensial LiveKit jika belum diisi |
| 7 | Pencarian terpadu | `pencarian` (akun, karya, pameran) | ✅ |
| 8 | AI Chat | `ai/tanya` → Google Gemini (`gemini-2.5-flash-lite`), grounding konteks pameran & karya, penolakan out-of-scope | ✅ |
| 9 | Admin API | pengguna, sanksi (`lockForUpdate`), moderasi karya/pameran, log aktivitas & keamanan | ✅ |
| 10 | Admin Web Panel | Login, akun, posts, exhibitions, activity-log (Blade + Tailwind) | ✅ |
| 11 | 7 Pilar Audit DB | View, hashing, enkripsi, transaksi ACID, locking, backup otomatis, restore verification | ✅ |
| 12 | Command & Scheduler | `ven:setup-db` (`SetupDatabase::grantUser()` dengan grant `sesi_ruangan_tokens`, `notifications`, `fcm_tokens`, `jobs`, tanpa `permintaan_gabung_ruangan`), `ven:initialize-db`, `ven:backup-db`, `ven:restore-db`, `ven:enkripsi-google-id`, `ven:kedaluwarsakan-undangan`, `ven:seed-privat-aktif` (`SeedSesiPrivatAktif.php`) | ✅ |
| 13 | Penanganan galat API terpusat | `app/Exceptions/PenanganKesalahanApi.php` + `bootstrap/app.php`: semua `/api/*` selalu JSON `{data, message}` untuk 401/403/404/405/413/419/422/429/5xx, tanpa redirect `route('login')` dan tanpa stack trace. Bila endpoint dibuka langsung dari browser (`Sec-Fetch-Mode: navigate`, atau Accept `text/html` + User-Agent Mozilla), browser dialihkan ke `/404` agar tidak melihat JSON mentah | ✅ |
| 14 | Halaman galat web | `resources/views/errors/404.blade.php`: halaman 404 minimalis (logo kecil, angka 404 gradien, satu tombol, tanpa kartu/dekorasi), mendukung mode gelap, mandiri tanpa aset Vite, dan memakai nama aplikasi **Value Exhibition Network** | ✅ |
| 15 | Notifikasi Ruang Privat & FCM | `NotifikasiController` (`/api/notifikasi`, `/api/notifikasi/{id}/baca`, `/api/notifikasi/baca-semua`, `/api/fcm-token`), `NotifikasiUndanganPrivat` (`ShouldQueue`, 6 event idempoten), `FcmChannel`, `FcmToken`, pembersihan token di `AuthController::logout()`, `NotifikasiPrivatTest` | ✅ (database + queue terverifikasi; FCM siap aktif saat server key diisi) |

Dokumentasi teknis: `backend-api/backend/docs/`.

### 2.2 Aplikasi Android (`ven-mobile`)

| No | Modul | Bukti Implementasi | Status |
|:--:|---|---|:--:|
| 1 | Splash, Login, Register, OTP, Forgot/Reset Password | `ui/screens/auth/*`, `ApiLogin`, `ApiRegister` | ✅ |
| 2 | Onboarding minat | `InterestViewModel` → `ApiProfil.kategori()` / `minat()` | ✅ |
| 3 | Home feed & rekomendasi | `HomeViewModel` → `ApiHome` (`karya/rekomendasi`, `pameran/rekomendasi`), pull-to-refresh, double-tap tab, pemanggilan non-blocking `ApiUndangan.getSesiAktif()` (`HomeViewModel.kt:59-62`) + kartu pintasan Ruang Privat di `CarouselExhibitions` (`HomeScreen.kt:126-148`) via `PrivateRoomEntryCoordinator` | ✅ |
| 4 | Explore & pencarian | `ExploreViewModel` → `ApiPencarian`; Discovery hanya karya di luar minat (fallback semua), filter kategori, riwayat query persisten, grid 3 kolom | ✅ |
| 5 | Profil & User Profile | `ProfileUiState` → `ApiProfil` (profil, jumlah karya/pameran, karya milik) | ✅ |
| 6 | Settings akun | Ganti email, ganti kata sandi, status akun, tema gelap/terang | ✅ |
| 7 | Buat pameran (template & info) | `CreateExhibitViewModel`, upload banner via `ApiPameran` | ✅ |
| 8 | Viewer 3D Unity | `VenUnityActivity.kt` + `UnityLoadingScreen` + `UnityLauncher` + endpoint `room-dto` (fallback publik anti black screen), kontrak JSON v1 `UnityBridge.kt` (`pendingMessages` queue sampai `ready`), `ExhibitionCatalogSheet.kt` (grid/detail/teleport), compact `RequestMeetingScreen.kt`, sync `unityLibrary` (`InfoButton/Icon` child Button Spotlight Tour, `voice.Join` khusus ruang privat & pemilik pameran, `micIcons` khusus `MicButton`, hapus `idlePulse`), serta proteksi `HapticFeedback.java` & 0-warning `AppUIGameActivity.java`; editor 3D lewat `Screen.CreateExhibitEditor` → `UnityLoadingScreen` | ✅ |
| 9 | AI Chat | `AiChatViewModel` → `ApiAiChat` + `AiChatHistoryPreferences`/`AiChatHistoryStore` + drawer riwayat chat persisten + hapus percakapan per item (menu ⋮, dialog konfirmasi), live Gemini | ✅ |
| 10 | Theme engine | `ThemePreferences`, Material 3 | ✅ |
| 11 | Multi-bahasa | `AppLanguage`, `VenApplication`, `locales_config.xml`, `AppCompatDelegate`, 321 keys (English default & Indonesian) | ✅ |
| 12 | Schedule (Jadwal Undangan) | `ScheduleViewModel` → `ApiUndangan` (`PrivateRoomWaitingScreen` & `UnityScheduleSheet` dihapus), `PrivateRoomEntryCoordinator.kt`, `VenStatusIconMapper` (tab Approved, Waiting, Request, History; aksi Terima/Tolak/Batal, paginasi `loadMore()`, sorting berbasis jadwal, toleransi 15 menit, refresh 60s & tick 30s, gating `isJoinable`, salin kode sesi, Join Room 3D Viewer), tombol + badge notifikasi ke `Screen.Notifications`, serta pembersihan pill hijau `Aktif Sekarang` (`EventListItem.kt`) dan kartu `Private voice chat`/pill hijau (`EventDetailSheet.kt`) | ✅ |
| 13 | Request Meeting (UC-17) | `RequestMeetingViewModel` → `ApiUndangan.createUndangan`, format ISO_OFFSET_DATE_TIME, pembatasan kalender hari lampau (`isEnabled = false`), validasi waktu lampau berbasis clock, input jam/menit/AM-PM, catatan | ✅ |
| 14 | Riwayat Undangan di Settings | `PrivateHistoryScreen.kt` (`Screen.SettingsHistory` di `AppNavigation.kt:816-820`) tersambung ke `GET /api/undangan/riwayat` (`ApiUndangan.getRiwayat()`) dengan filter peran (`Kreator`/`Pengunjung`) & status via `VenStatusIconMapper` | ✅ |
| 15 | Penguatan keamanan mobile | `util/SecurePrefs` (AES-256-GCM AndroidKeyStore) + `SessionManager` terenkripsi; `ApiClient` logging BODY hanya debug & `setBaseUrl` menolak non-HTTPS di release; `network_security_config.xml` (release HTTPS-only), `backup_rules`/`data_extraction_rules` mengecualikan `ven_auth_pref` & `ven_ai_chat_pref`, activity Unity `exported=false`, `proguard-rules.pro` siap (minify off), cooldown OTP registrasi | ✅ |
| 16 | Polish UI & konsistensi design token | `VenStatusIconMapper.kt` (`ui/icons/VenStatusIconMapper.kt`) sebagai single source of truth dark/light mode, pembersihan badge/kartu redundant (`9487578`), tombol `VexButton.Outline` adaptif tema, `themes.xml` light/night, `RequestMeetingScreen` memakai `VexTextArea` + spacing/typography token, token `accentWarning`, pill kategori `VexSkillChip` adaptif tema, kartu feed bergaya Instagram, halaman profil & form edit profil tertata | ✅ |
| 17 | Buat Post / unggah karya | `CreatePostRoute.kt` (picker foto/video nyata, validasi MIME & ukuran 50 MB, cache `File`, pratinjau bitmap/thumbnail video), `CreatePostViewModel.kt` (state/eventUDF), `CreatePostScreen.kt` stateless 2 langkah, kategori dari `ApiProfil.kategori()`, unggah multipart via `ApiKarya.kt` ke `POST /api/karya`; deskripsi wajib. Tanpa kolom `tautan`/Product Link | ✅ |
| 18 | Perubahan UI login (Daffa) | Field Boxed + label di Login/Register, `VexButtonShape.Boxed` pada tombol login/register/lupa sandi (default `Pill` untuk layar lain) lewat `VexButton.kt` | ✅ |
| 19 | Voice chat ruangan privat (LiveKit) | `VoiceChatService` (foreground, proses utama, notifikasi CallStyle Bisu/Tutup), `VoiceChatViewModel` (UDF, `PenyediaTokenVoice` injectable), `KlienVoice`/`KlienVoiceLivekit` (audio-only), `ApiUndangan.voiceToken`, panel pre-join `VoiceChatPanel` di `EventDetailSheet`, izin RECORD_AUDIO/FOREGROUND_SERVICE_MICROPHONE/POST_NOTIFICATIONS, ikon `ic_voice_*`, strings `voice_*` EN+ID | ⚠️ kode + test selesai; smoke 2 perangkat menunggu kredensial LiveKit |
| 20 | Routing ruangan privat (Join Room → Unity) | `PrivateRoomEntryCoordinator.enterPrivateRoom()` (`ScheduleScreen` & `HomeScreen` `activePrivateSessions`) memanggil `POST /api/undangan/{id}/masuk` (`sesi_ruangan_tokens`), mengantrekan `session_init` JSON v1 ke `UnityBridge`, dan membuka `UnityLauncher.createPrivateRoomIntent`; `UnityBridge` mengirim `OnRoomError` jika ditolak (anti bypass fallback publik) | ⚠️ kode + test selesai; smoke menyusul setelah kredensial LiveKit |
| 21 | Splash native + Intro pra-login | `core-splashscreen` + `Theme.VEN.Splash` + `ic_splash_logo.xml` + `installSplashScreen()`; `SplashScreen.kt` (logo, tagline, progress); `ui/screens/onboarding/Intro*` (`IntroScreen`/`IntroRoute`/`IntroViewModel`/`IntroUiState`/`IntroSlide`, `HorizontalPager`, Skip/Next); `OnboardingPreferences` + `StartDestinationResolver`; aset `intro_3d_exhibit.png` & `intro_meet_connect.png` (1024px transparan); string EN+ID | ✅ kode + test + `assembleDebug` |
| 22 | Notifikasi Ruang Privat & FCM | `ApiNotifikasi.kt`, `FcmTokenManager.kt` (simpan/refresh/hapus saat logout + notifikasi lokal deep-link), `NotificationListScreen.kt` (`Screen.Notifications`), tombol & badge belum dibaca di `ScheduleScreen.kt` | ✅ |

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
| Privacy Policy / Help | `ven-mobile/.../settings/SettingsPlaceholderScreen.kt` (`AppNavigation.kt:822-834`) | Masih placeholder |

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
| 2 | APK debug berukuran ~87,5 MB (`91.789.784` byte, `abiFilters` `arm64-v8a`) karena Unity binary | Pertimbangkan Android App Bundle (AAB) atau ABI split saat rilis produksi |
| 3 | `php` tidak ada di PATH sistem Windows | Gunakan path Laragon (`C:\laragon\bin\php\php-8.3.33-Win32-vs16-x64\php.exe`) atau tambahkan ke environment variable |
| 4 | `GOOGLE_SERVER_CLIENT_ID` di `.env` berformat non-standar (`glowing-icon-510605-m1.apps.googleusercontent.com`) | Client ID Google OAuth umumnya berawalan angka; verifikasi nilai Web Client ID di Google Cloud Console agar login Google tidak gagal di produksi |

---

## 5. Kesimpulan

- **Backend:** Modul inti (auth, profil, pameran + katalog 3D `KaryaKatalogResource`, karya, undangan Fase A & D tanpa waiting-approval dengan `StatusUndangan`, `UndanganPolicy`, `sesi_ruangan_tokens`, jendela sesi 15 menit, auto-expire, **notifikasi database + queue + FCM-ready**, voice privat-only + room-dto ruangan privat, pencarian Discovery luar-minat, admin, audit keamanan, backup/restore, AI live Gemini) merespons normal dengan **123 route terdaftar**. Seluruh suite PHPUnit **164/164 lulus (801 assertions)** di strict mode fresh DB `ven_testing`, serta `php artisan ven:setup-db` selaras (**0 warning**).
- **Android & Unity:** Seluruh alur Fase A–D selesai dan terverifikasi (`:app:testDebugUnitTest` **117/117 lulus**; Unity 6 export `D:\UNITY\VEN\` + `:app:assembleDebug --no-daemon` **BUILD SUCCESSFUL, 0 warning baru**, `app-debug.apk` `91.789.784` byte / `~87,5 MB`). Fitur mencakup autentikasi, home (dengan pemanggilan non-blocking `getSesiAktif()` + kartu pintasan Ruang Privat), explore, profil, settings, create exhibit, Create Post, Schedule (`PrivateRoomEntryCoordinator`, `VenStatusIconMapper`, badge notifikasi, pembersihan UI redundant), `PrivateHistoryScreen` (`Screen.SettingsHistory`), `NotificationListScreen` + `FcmTokenManager`, Request Meeting (UC-17), AI Chat live, Multi-bahasa (EN/ID), viewer Unity kontrak JSON v1 (`UnityBridge`, `ExhibitionCatalogSheet`, Spotlight Tour `InfoButton`, `voice.Join` khusus ruang privat & pemilik pameran, `micIcons` khusus `MicButton`), serta proteksi `HapticFeedback.java` & `AppUIGameActivity.java`.
- **Keamanan mobile:** token & data sesi terenkripsi AES-256-GCM (AndroidKeyStore), logging HTTP hanya di debug, release HTTPS-only dengan pengecualian emulator pada debug, prefs sensitif dikecualikan dari backup, activity Unity non-exported, service voice `exported=false` + `foregroundServiceType="microphone"`, `proguard-rules.pro` siap (minify menunggu smoke test perangkat).
- **Dummy data dihapus total** dari controller web admin (`AdminAccountController`, `AdminPostController`, `AdminExhibitionController`, `AdminLogController`) serta jalur production mobile — seluruh daftar menampilkan empty state asli saat data kosong.
- **Belum selesai:** kredensial LiveKit (voice belum bisa diuji live), smoke test 2 perangkat untuk voice + ruangan privat, publish pameran dari editor Compose (`ExhibitEditorViewModel.kt:156`, alur mock `delay(800)` sesuai keputusan pengguna), dan halaman Privacy Policy / Help (`SettingsPlaceholderScreen.kt`) yang masih placeholder. **Multiplayer realtime pameran utama** akan memanfaatkan proyek sumber Unity 6 di `D:\UNITY\VEN\` dan kontrak `UnityBridge` JSON v1 yang sudah siap.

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
& $php vendor\phpunit\phpunit\phpunit tests/Feature/DiskusiPrivatFlowTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/KatalogPameranTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/NotifikasiPrivatTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/RiwayatPengajuanPrivatTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Unit/SetupDatabaseGrantsTest.php
& $php vendor\phpunit\phpunit\phpunit tests/Feature/PenanganKesalahanApiTest.php

# Android — build & unit test (--no-daemon saat Android Studio terbuka)
cd ..\..\ven-mobile
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest --no-daemon --stacktrace
.\gradlew.bat :app:assembleDebug --no-daemon

# Restore file Java Unity yang dilindungi setelah sync robocopy /MIR dari D:\UNITY\VEN (dari root repo)
cd ..
git checkout -- ven-mobile/unityLibrary/src/main/java/com/unity3d/player/appui/HapticFeedback.java ven-mobile/unityLibrary/src/main/java/com/unity3d/player/appui/AppUIGameActivity.java

# Smoke test API live (terminal terpisah)
cd backend-api/backend
& $php artisan serve --host=127.0.0.1 --port=8000
# Login: POST http://127.0.0.1:8000/api/auth/masuk
# Body: {"identitas":"fajri@ven.test","kata_sandi":"password123"}
# Undangan & Riwayat: GET /api/undangan, GET /api/undangan/sesi-aktif, GET /api/undangan/riwayat (Bearer token)
# Notifikasi: GET /api/notifikasi, POST /api/notifikasi/baca-semua, POST /api/fcm-token (Bearer token)
# Voice privat: GET http://127.0.0.1:8000/api/ruangan/{id_ruangan}/voice (Bearer token; 503 tanpa kredensial LiveKit)
# Room-dto privat: GET http://127.0.0.1:8000/api/ruangan/{id_ruangan}/room-dto (Bearer token)
# AI Tanya: POST http://127.0.0.1:8000/api/ai/tanya (Bearer token)
# Halaman 404 web: GET http://127.0.0.1:8000/halaman-tidak-ada
# Browser membuka API: GET http://127.0.0.1:8000/api/pameran/25 + Accept text/html → 302 /404
# Klien API: GET http://127.0.0.1:8000/api/pameran/25 (+ Accept application/json) → 401 JSON
```

**Database:** test wajib memakai `ven_testing`; database aplikasi adalah `ven` (migrasi lokal wajib `--database=mysql_dba`). Jangan arahkan test ke `ven`.
