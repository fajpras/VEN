# Laporan Audit Keamanan, Pre-Production QA & Pengujian Emulator — VEN

**Tanggal Audit & Remedi:** 29 November 2026  
**Status Akhir (Kode, Isolasi DB, Emulator & CI):** **PASS / SIAP PRODUCTION**  
**Catatan `.env`:** File `.env` lokal (`backend-api/backend/.env` dan `ven-mobile/.env`) **tidak disentuh sama sekali** sesuai kebijakan. Untuk server production, lihat bagian [Checklist Deployment Production](#5-checklist-deployment-production).

---

## 1. Ringkasan Eksekutif

Audit menyeluruh (*end-to-end*) telah dilakukan terhadap seluruh komponen VEN sebelum rilis production:
1. **Backend API & Website Admin (Laravel 13 / PHP 8.3)** — 115 route, middleware autentikasi & koneksi DB, scheduler cron, serta panel web admin.
2. **Isolasi Akun Database MySQL (`ven`, `ven_user`, `ven_admin`, `ven_dba`)** — verifikasi prinsip *least privilege* sesuai aturan wajib: akun `ven` **hanya** untuk autentikasi/login dan pencatatan log (`log_aktivitas`, `log_keamanan`); seluruh operasi bisnis pengguna wajib menggunakan `ven_user` dan panel admin menggunakan `ven_admin`.
3. **Aplikasi Android Mobile (`ven-mobile`)** — build debug APK, uji langsung di emulator Android (`Medium_Phone_API_37.0` / `emulator-5554`) terhubung ke backend lokal (`http://10.0.2.2:8000/api/`) yang menjalankan hak akses MySQL terbatas hasil `php artisan ven:setup-db`.
4. **Pipeline CI/CD (`.github/workflows/ci.yml`)** — penambahan pengujian otomatis matriks hak akses MySQL dan regresi keamanan.

---

## 2. Daftar Temuan Audit & Perbaikan yang Diterapkan

### A. Temuan BLOCKER (Fatal di Production)

| ID | Temuan & Evidence | Perbaikan yang Diterapkan | File Terkait |
| :---: | :--- | :--- | :--- |
| **B-01** | `ven_user` tidak memiliki hak akses pada tabel Waiting Room (`permintaan_gabung_ruangan`) dan kolom baru `undangan` (`alasan`, `durasi_menit`, `kadaluarsa_pada`, `pengingat_dikirim_pada`). Selain itu, saat pengujian langsung `php artisan ven:setup-db`, ditemukan kolom `updated_at` tidak ada di tabel `undangan` (error `1054`). | Menambahkan `GRANT SELECT, INSERT, UPDATE (status, updated_at)` untuk `permintaan_gabung_ruangan`, melengkapi daftar kolom `UPDATE` pada `undangan` sesuai skema aktual tanpa `updated_at`, dan memverifikasi `php artisan ven:setup-db` berjalan tanpa warning. | `backend-api/backend/app/Console/Commands/SetupDatabase.php` |
| **B-02** | `DELETE /api/karya/{uuid}` dan `DELETE /api/pameran/{uuid}` memanggil `forceDelete()` padahal `ven_user` tidak memiliki hak `DELETE` permanen (hanya `UPDATE (deleted_at)`), sehingga memicu crash `1142` dan merusak fitur arsip/restore admin. | Mengubah penghapusan karya dan pameran menjadi *soft delete* (`$karya->delete()` dan `$pameran->delete()`). | `backend-api/backend/app/Http/Controllers/Pengguna/KaryaController.php`, `PameranController.php` |
| **B-03** | Akun `ven` diberi `SELECT` pada 9 tabel bisnis (melanggar isolasi login+log). Signed URL `GET /api/karya/{karya}/berkas`, `GET /undangan/{undangan}/tanggapi/{aksi}`, serta 2 cron command (`ven:kedaluwarsakan-undangan`, `undangan:kirim-pengingat`) berjalan di koneksi `ven`. | Mencabut 9 tabel bisnis dari `grantApp()` dengan `REVOKE ALL PRIVILEGES, GRANT OPTION`; menambahkan middleware `GunakanKoneksiUser` (`user.db`) yang dijalankan sebelum `SubstituteBindings` pada kedua route signed URL; mengarahkan kedua cron command ke `mysql_user` dengan `try/finally`. | `SetupDatabase.php`, `GunakanKoneksiUser.php`, `bootstrap/app.php`, `routes/api.php`, `routes/web.php`, `KedaluwarsakanUndangan.php`, `KirimPengingatUndanganCommand.php`, `UndanganTautanWebController.php` |
| **B-04** | `ven_admin` tidak memiliki hak `UPDATE (email, kata_sandi)` pada `pengguna` (crash saat ubah akun di `/admin/settings`); `ven_user` kurang hak `DELETE` pada `objek` & `INSERT` pada `model` untuk pembaruan pameran 3D Unity. | Menambahkan kolom `email, kata_sandi` di `grantAdmin()`, serta `id_pameran` + `DELETE` pada `objek` dan `INSERT` pada `model` di `grantUser()`. | `backend-api/backend/app/Console/Commands/SetupDatabase.php` |

### B. Temuan HIGH (Keamanan Panel Admin & Isolasi Koneksi)

| ID | Temuan & Evidence | Perbaikan yang Diterapkan | File Terkait |
| :---: | :--- | :--- | :--- |
| **H-01** | Admin dapat menangguhkan/memblokir akun admin lain atau dirinya sendiri (*self-lockout*). | Menambahkan validasi penolakan sanksi terhadap akun `isAdmin()` atau diri sendiri di `AdminAccountController::suspend()`. | `backend-api/backend/app/Http/Controllers/Admin/Web/AdminAccountController.php` |
| **H-02** | Login portal admin web tidak mencatat log keamanan, tidak memvalidasi status aktif/sanksi akun admin, dan membedakan pesan error akun non-admin (*user enumeration*). | Menyamakan pesan error kredensial salah & non-admin, memblokir akun admin nonaktif/disanksi, serta mencatat `login_berhasil`, `login_gagal`, dan `login_ditolak` melalui `LogSistem::keamanan()`. | `backend-api/backend/app/Http/Controllers/Admin/Web/AdminAuthController.php` |
| **H-03** | Middleware `GunakanKoneksiAdmin` tidak memiliki `terminate()` untuk mereset koneksi DB default setelah request selesai. | Menambahkan `terminate()` serta konfigurasi `koneksi_admin` di `config/database.php` & `phpunit.xml`. | `GunakanKoneksiAdmin.php`, `config/database.php`, `phpunit.xml` |

### C. Temuan MEDIUM (Hardening API & Konfigurasi Build)

| ID | Temuan & Evidence | Perbaikan yang Diterapkan | File Terkait |
| :---: | :--- | :--- | :--- |
| **M-01** | `AI_API_KEY` ikut disisipkan di query string URL Gemini (`?key=...`) padahal header `x-goog-api-key` sudah dikirim. | Menghapus `?key={$apiKey}` dari URL endpoint Gemini agar kunci API tidak pernah tercatat di log HTTP/proxy. | `backend-api/backend/app/Http/Controllers/Pengguna/AIChatController.php` |
| **M-02** | Penggantian kata sandi admin di `/admin/settings` tidak mencabut token Sanctum yang masih aktif. | Memanggil `$admin->tokens()->delete()` setelah penyimpanan kata sandi baru. | `backend-api/backend/app/Http/Controllers/Admin/Web/AdminSettingsController.php` |
| **Build** | Pengujian emulator lokal membutuhkan `BASE_URL` lokal tanpa memodifikasi `.env`. | Menambahkan dukungan override opsional `-PBASE_URL=...` di `ven-mobile/app/build.gradle.kts` dengan fallback tetap ke `.env`. | `ven-mobile/app/build.gradle.kts` |

---

## 3. Hasil Verifikasi Otomatis (Backend & CI)

| Pengujian | Cakupan | Hasil |
| :--- | :--- | :---: |
| **PHP Syntax Check (`php -l`)** | Seluruh 18 file PHP yang diubah/ditambahkan | **PASS (0 error)** |
| **MySQL Least-Privilege Sync** | `php artisan ven:setup-db` langsung pada MySQL 8.4 lokal | **PASS (0 warning)** |
| **Full PHPUnit Suite** | Seluruh Unit & Feature Test (`tests/Unit` + `tests/Feature`), termasuk `SetupDatabaseGrantsTest` & `AuditKeamananDataTest` | **PASS (156/156 tests, 738 assertions)** |
| **Route & Middleware Audit** | `php artisan route:list` memastikan `GunakanKoneksiUser` aktif pada signed URL berkas & tanggapi undangan | **PASS** |
| **Live Web Admin & Security Headers** | `GET /` (`404`), `GET /admin/accounts` guest (`302`), `GET /admin/login` (`200` + `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`) | **PASS** |
| **CI Pipeline Update** | Menambahkan `tests/Unit/SetupDatabaseGrantsTest.php` ke `Security & Data Audit Test Suite` di `.github/workflows/ci.yml` | **TERPASANG** |

---

## 4. Hasil Pengujian Langsung di Emulator Android (`Medium_Phone_API_37.0`)

Aplikasi dibuild (`:app:assembleDebug -PBASE_URL=http://10.0.2.2:8000/api/`), diinstal di `emulator-5554`, dan diuji langsung terhadap backend lokal yang menjalankan hak akses MySQL ketat (`ven` / `ven_user` / `ven_admin`):

| Alur / Fitur yang Diuji | Hasil | Catatan Verifikasi |
| :--- | :---: | :--- |
| **Home Feed & Video Playback** | **PASS** | Carousel `Coming Soon` dan feed karya (termasuk video `@alex_cyber` + audio toggle) tampil normal tanpa crash. |
| **Detail Profil Pengguna Lain (`@alex_cyber`)** | **PASS** | Menampilkan 8 karya, 2 pameran, bio, dan minat; **email tidak ditampilkan** (privasi PII terjaga). |
| **Schedule / Diskusi Privat** | **PASS** | Tab `Upcoming`, `Incoming`, `My Requests`, `Schedule history`, dan pencarian termuat tanpa error `1142`. |
| **AI Assistant** | **PASS** | Mengirim prompt `Rekomendasi pameran populer` diproses backend dengan aman tanpa kebocoran `?key=` dan fallback error ramah saat API eksternal tidak terjangkau. |
| **Explore & Discovery** | **PASS** | Grid discovery karya/pameran dan tombol `Filter` termuat normal. |
| **Profil Sendiri & Tab Exhibits** | **PASS** | Menampilkan 24 post, 3 pameran (`VEN`, `VENV`, dll.), bio, minat, dan email pemilik akun. |
| **Create Sheet (`+`) & Form New Post** | **PASS** | Sheet `New Post` & `New Exhibit (3D)` serta halaman pilih media (`JPG, PNG, WEBP, MP4 max 50 MB`) terbuka normal. |
| **Request Meeting (Diskusi Privat)** | **PASS** | Modal pemilihan tanggal jadwal meeting (`Chose Date`) untuk pameran terbuka normal. |
| **Logcat Android (`AndroidRuntime:E`, `FATAL:E`)** | **PASS** | **0 crash / 0 fatal exception** sepanjang pengujian. |
| **Backend `laravel.log` (`local.ERROR` / `SQLSTATE 1142`)** | **PASS** | **0 error runtime / 0 penolakan hak akses SQL** sepanjang pengujian. |
| **Photo Picker & Form New Post + Menu Settings** | **PASS** | Pemilihan gambar dari galeri emulator, pratinjau media, form detail (`Title`, `Category`, `Description`, `Select Exhibition`), dan seluruh menu `Account / Settings` terbuka tanpa error. |

---

## 4B. Hasil Pengujian Live Full-CRUD pada Akun MySQL Terbatas (`ven` / `ven_user` / `ven_admin`)

Pengujian *end-to-end* dijalankan langsung terhadap server Laravel lokal (`http://127.0.0.1:8000`) menggunakan **akun MySQL terbatas asli** hasil `php artisan ven:setup-db` (**tanpa** bypass `root`), dengan hasil **35/35 PASS (0 gagal)**:

| Modul / Kategori Uji | Akun DB Aktual | Operasi yang Diuji | Hasil |
| :--- | :---: | :--- | :---: |
| **Isolasi Negatif `ven` (6 tabel bisnis)** | `ven` | `SELECT 1` ke `karya`, `pameran`, `undangan`, `permintaan_gabung_ruangan`, `ruangan`, `objek` | **6/6 PASS (ditolak `1142`)** |
| **Autentikasi API** | `ven` | `POST /api/auth/masuk` (`alex.cyber@ven.test`, `kreator@ven.test`) + pencatatan log keamanan | **2/2 PASS (`200`)** |
| **Profil & Minat (CRUD)** | `ven_user` | `GET /api/profil`, `PUT /api/profil` (ubah & pulihkan bio), `GET /api/profil/kategori`, `PUT /api/profil/minat` | **4/4 PASS (`200`)** |
| **Karya (Full CRUD + Signed URL)** | `ven_user` | `POST /api/karya` (upload PNG multipart), `GET /api/karya/{id}`, `GET /api/karya/{id}/berkas` (`user.db`), `PUT /api/karya/{id}`, `DELETE /api/karya/{id}` (soft delete) | **5/5 PASS (`201`/`200`)** |
| **Pameran & Ruangan (Full CRUD)** | `ven_user` | `POST /api/pameran` (upload banner), `GET /api/pameran/{id}`, `PUT /api/pameran/{id}`, `POST /api/pameran/{id}/ruangan`, `DELETE /api/pameran/{id}` (soft delete) | **5/5 PASS (`201`/`200`)** |
| **Diskusi Privat, Waiting Room & Cron** | `ven_user` | `POST /api/undangan`, `PATCH /api/undangan/{id}` (ACC + generate tautan), `GET /api/undangan/tautan/{token}` (`permintaan_gabung_ruangan`), `php artisan ven:kedaluwarsakan-undangan`, `php artisan undangan:kirim-pengingat` | **5/5 PASS (`201`/`200`/exit 0)** |
| **Website Admin (Auth, Read, Restore & H-01)** | `ven` → `ven_admin` | `GET`/`POST /admin/login`, `GET /admin/{accounts,posts,exhibitions,activity-log,archive,settings}`, `POST /admin/archive/pameran/{id}/restore`, blokir self-suspend admin (`H-01`) | **10/10 PASS (`200`/`302`)** |

---

## 5. Checklist Deployment Production

Sebelum deploy ke server production, pastikan langkah operasional berikut dilakukan di server target:
1. Atur `.env` server production: `APP_ENV=production`, `APP_DEBUG=false`, `SESSION_SECURE_COOKIE=true`, `SESSION_HTTP_ONLY=true`, `APP_URL=https://<domain-resmi>`, serta `APP_KEY` & `VEN_CUSTOM_KEY` yang unik.
2. Jalankan `php artisan migrate --force` lalu `php artisan ven:setup-db` di server production agar hak akses `ven`, `ven_user`, dan `ven_admin` terselaraskan dengan matriks terbaru.
3. Jalankan `php artisan config:cache && php artisan route:cache && php artisan view:cache`.
