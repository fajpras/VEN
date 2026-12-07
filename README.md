<div align="center">

# 🏛️ VEN — Value Exchange Network

### *The Next-Generation Digital Art & 3D Virtual Gallery Ecosystem*

<!-- Live GitHub Repository Stats Grid -->
<table>
  <tr>
    <td align="center"><a href="https://github.com/fajpras/VEN"><img src="https://img.shields.io/github/repo-size/fajpras/VEN?style=for-the-badge&logo=github&color=6366F1" alt="Repo Size" /></a></td>
    <td align="center"><a href="https://github.com/fajpras/VEN"><img src="https://img.shields.io/github/languages/code-size/fajpras/VEN?style=for-the-badge&logo=files&color=F59E0B" alt="Code Size" /></a></td>
    <td align="center"><a href="https://github.com/fajpras/VEN/graphs/contributors"><img src="https://img.shields.io/github/contributors/fajpras/VEN?style=for-the-badge&logo=github&color=10B981" alt="Contributors" /></a></td>
    <td align="center"><a href="https://github.com/fajpras/VEN/commits/main"><img src="https://img.shields.io/github/last-commit/fajpras/VEN?style=for-the-badge&logo=git&color=0EA5E9" alt="Last Commit" /></a></td>
    <td align="center"><a href="https://github.com/fajpras/VEN"><img src="https://img.shields.io/github/languages/top/fajpras/VEN?style=for-the-badge&color=8B5CF6" alt="Top Language" /></a></td>
  </tr>
</table>

<!-- Tech Stack & Quality Gates Grid -->
<table>
  <tr>
    <td align="center"><a href="ven-mobile/"><img src="https://img.shields.io/badge/Android-Kotlin%20%7C%20Compose-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" /></a></td>
    <td align="center"><a href="backend-api/backend/"><img src="https://img.shields.io/badge/Backend-Laravel%2013%20%7C%20PHP%208.3-FF2D20?style=for-the-badge&logo=laravel&logoColor=white" alt="Backend" /></a></td>
    <td align="center"><a href="backend-api/backend/"><img src="https://img.shields.io/badge/Database-MySQL%208.4%20Multi--Role-4479A1?style=for-the-badge&logo=mysql&logoColor=white" alt="Database" /></a></td>
  </tr>
  <tr>
    <td align="center"><a href="ven-mobile/unityLibrary/"><img src="https://img.shields.io/badge/3D%20%26%20Multiplayer-Unity%206%20%7C%20Edgegap-111827?style=for-the-badge&logo=unity&logoColor=white" alt="Unity 6 & Edgegap" /></a></td>
    <td align="center"><a href="backend-api/backend/"><img src="https://img.shields.io/badge/AI%20Assistant-Google%20Gemini-8E75C2?style=for-the-badge&logo=google&logoColor=white" alt="Google Gemini" /></a></td>
    <td align="center"><a href="#-pengujian-otomatis-automated-testing"><img src="https://img.shields.io/badge/Tests-333%20Passing%20(188%20BE%20%7C%20145%20App)-22C55E?style=for-the-badge&logo=checkmarx&logoColor=white" alt="Tests" /></a></td>
  </tr>
</table>

<br/>

<p align="center">
  <b>VEN (Value Exchange Network)</b> adalah ekosistem pameran seni dan galeri 3D digital interaktif yang menjembatani seniman, desainer, kurator, dan pengunjung dalam ruang pameran imersif. Memadukan aplikasi native <b>Android (Jetpack Compose)</b>, <b>Unity 6 3D Multiplayer (Edgegap + Vivox/LiveKit)</b>, backend RESTful API berkinerja tinggi berbasis <b>Laravel 13</b>, arsitektur basis data <i>Least Privilege</i>, audit keamanan berlapis (backend & mobile), serta integrasi kecerdasan buatan <b>Google Gemini</b>.
</p>

<p align="center">
  <a href="#-tentang-ven"><b>Tentang</b></a> •
  <a href="#️-arsitektur-sistem"><b>Arsitektur</b></a> •
  <a href="#-fitur-utama"><b>Fitur Utama</b></a> •
  <a href="#-panduan-memulai-cepat-getting-started"><b>Setup Cepat</b></a> •
  <a href="#-pengujian-otomatis-automated-testing"><b>Pengujian</b></a> •
  <a href="#-tim-pengembang--kontributor"><b>Tim & Kontributor</b></a>
</p>

---

| 🧪 Automated Tests | 🗄️ Basis Data & API | 🛡️ Standar Keamanan | 🎮 Pengalaman 3D Real-Time |
|:---:|:---:|:---:|:---:|
| **333 Tests Passing**<br/>`188` PHPUnit · `145` Android | **123 Routes · 20 Migrasi**<br/>MySQL 8.4 Multi-Role | **7 Pilar Audit DB**<br/>AES-256-GCM · Least Privilege | **Unity 6 + Edgegap**<br/>Multiplayer UDP · Vivox/LiveKit |

</div>

<details>
<summary><b>📑 Daftar Isi Lengkap (Klik untuk membuka)</b></summary>

- [🏛️ VEN — Value Exchange Network](#️-ven--value-exchange-network)
    - [*The Next-Generation Digital Art \& 3D Virtual Gallery Ecosystem*](#the-next-generation-digital-art--3d-virtual-gallery-ecosystem)
  - [💡 Tentang VEN](#-tentang-ven)
  - [🏛️ Arsitektur Sistem](#️-arsitektur-sistem)
  - [✨ Fitur Utama](#-fitur-utama)
    - [1. Mobile Client (Android Native)](#1-mobile-client-android-native)
    - [2. Backend API \& Admin Web Panel](#2-backend-api--admin-web-panel)
    - [3. Keamanan Berlapis: 7 Pilar Audit DB \& Hardening Mobile](#3-keamanan-berlapis-7-pilar-audit-db--hardening-mobile)
      - [🗄️ Backend — 7 Pilar Kepatuhan Audit Keamanan Basis Data](#️-backend--7-pilar-kepatuhan-audit-keamanan-basis-data)
      - [📱 Mobile Client — Hardening Keamanan Aplikasi](#-mobile-client--hardening-keamanan-aplikasi)
  - [📁 Struktur Repositori](#-struktur-repositori)
  - [🚀 Panduan Memulai Cepat (Getting Started)](#-panduan-memulai-cepat-getting-started)
    - [Prasyarat Sistem](#prasyarat-sistem)
    - [Langkah Setup Backend \& Database](#langkah-setup-backend--database)
    - [Setup Manual (setara, per langkah)](#setup-manual-setara-per-langkah)
    - [Verifikasi Setelah Setup](#verifikasi-setelah-setup)
    - [Troubleshooting Setup](#troubleshooting-setup)
    - [Langkah Menjalankan Mobile App](#langkah-menjalankan-mobile-app)
  - [🧰 Perintah Artisan VEN (Backend)](#-perintah-artisan-ven-backend)
  - [🧪 Pengujian Otomatis (Automated Testing)](#-pengujian-otomatis-automated-testing)
    - [1. Backend API \& Keamanan Database (PHPUnit)](#1-backend-api--keamanan-database-phpunit)
    - [2. Android Mobile Client (Gradle Unit Test)](#2-android-mobile-client-gradle-unit-test)
    - [3. Build \& Smoke Test](#3-build--smoke-test)
    - [4. Postman API Suite](#4-postman-api-suite)
    - [5. Validasi Live Multiplayer 2 Akun (Laravel + Edgegap + Unity Netcode)](#5-validasi-live-multiplayer-2-akun-laravel--edgegap--unity-netcode)
      - [Tangkapan Layar Menghadap Pengguna Lain (`rakapratama`)](#tangkapan-layar-menghadap-pengguna-lain-rakapratama)
      - [Ringkasan Teknis Pengujian](#ringkasan-teknis-pengujian)
  - [📊 Status Proyek \& Dokumentasi](#-status-proyek--dokumentasi)
  - [🛠️ Standar Pengembangan \& Git Workflow](#️-standar-pengembangan--git-workflow)
  - [👥 Tim Pengembang \& Kontributor](#-tim-pengembang--kontributor)
    - [✨ Kontributor GitHub](#-kontributor-github)
  - [📄 Lisensi \& Hak Cipta](#-lisensi--hak-cipta)

</details>

---

## 💡 Tentang VEN

Platform **VEN** dirancang untuk mendemokratisasi akses karya seni, desain grafis, poster, dan model 3D melalui ruang galeri digital. Melalui platform ini:

| Peran | Kemampuan |
|:---:|---|
| 🎨 **Kreator** | Mempublikasikan karya poster 2D maupun video, serta merancang ruang pameran 3D interaktif lengkap dengan penataan panel karya, furnitur, dan warna dinding. |
| 👥 **Pengunjung** | Menjelajahi galeri pameran secara virtual, melihat detail karya, mengajukan jadwal pertemuan (*Request Meeting*), dan berkonsultasi dengan asisten kurator AI cerdas. |
| 🛡️ **Administrator & Kurator** | Mengelola dasbor terpusat untuk memoderasi karya, memverifikasi kepatuhan konten pameran, mengaudit log aktivitas sistem, dan menjatuhkan sanksi akun secara *real-time*. |

---

## 🏛️ Arsitektur Sistem

Ekosistem VEN dibangun dengan memisahkan domain aplikasi secara bersih:

```mermaid
graph TD
    subgraph "Client Layer"
        MA["📱 Android Mobile App<br/>(Kotlin + Jetpack Compose)"]
        UA["🎮 Unity 3D Viewer<br/>(proses :unity ter-embed)"]
        WA["💻 Web Admin Panel<br/>(Blade + Vite + Tailwind v4)"]
    end

    subgraph "API Gateway & Application Layer"
        LB["🌐 RESTful API Server<br/>(Laravel 13, PHP 8.3)"]
        Sanctum["🔐 Sanctum Token & Session Auth"]
        Scheduler["⏱️ Artisan Scheduler & Daemon Workers"]
    end

    subgraph "AI, Realtime & External Services"
        Gemini["✨ Google AI Studio<br/>(Gemini API)"]
        Edgegap["🌐 Edgegap Dedicated Server<br/>(Unity Headless UDP Multiplayer)"]
        Voice["🎙️ Unity Vivox / LiveKit<br/>(Voice Chat Publik & Privat)"]
        FCM["🔔 Firebase Cloud Messaging<br/>(HTTP v1 Push Notification)"]
        Storage["📁 Storage Disk<br/>(Banners, 3D Models, Media)"]
    end

    subgraph "Security & Multi-Role Database Layer"
        DB_App[("🔑 mysql / ven (APP)<br/>(Auth, OTP, Token & Audit Log)")]
        DB_User[("👤 mysql_user<br/>(DML Bisnis Pengguna)")]
        DB_Admin[("🛡️ mysql_admin<br/>(Moderasi & Audit Log)")]
        DB_DBA[("⚙️ mysql_dba<br/>(DDL, Migrasi, Backup & Recovery)")]
    end

    MA -->|"JSON HTTP / Bearer Token<br/>(HTTPS-only pada release)"| LB
    MA -->|"RoomDto & JSON v1 via UnityBridge"| UA
    UA -->|"room-dto & room-server API"| LB
    UA <-->|"UDP Netcode"| Edgegap
    UA <-->|"Audio Stream"| Voice
    WA -->|"Session HTTP / CSRF"| LB
    LB --> Sanctum
    LB --> Scheduler
    LB -->|"Chat Curate & Recs"| Gemini
    LB -->|"Auto-Deploy On-Demand"| Edgegap
    LB -->|"Push Notif"| FCM
    LB -->|"Asset Management"| Storage
    LB -->|"Auth & Log"| DB_App
    LB -->|"Query Pengguna"| DB_User
    LB -->|"Moderasi & Log Sistem"| DB_Admin
    Scheduler -->|"Midnight Backup & Verifikasi"| DB_DBA
```

---

## ✨ Fitur Utama

### 1. Mobile Client (Android Native)
Dibangun menggunakan **Kotlin** dan **Jetpack Compose** dengan pendekatan *Unidirectional Data Flow (UDF)* — setiap fitur terpisah rapi menjadi `Screen.kt` (stateless), `Route.kt` (stateful), `ViewModel.kt`, dan `UiState.kt`:

* 🚀 **Smart Feed & Refresh System (Instagram Style)**:
  * **Pull-to-Refresh**: Usap layar ke bawah dari bagian atas untuk memicu pembaruan data secara dinamis dengan animasi spinner Material 3.
  * **Double-Tap Tab Bar**: Ketuk tab *Beranda* atau *Explore* dua kali untuk scroll instan ke paling atas dan menyaring karya yang sudah pernah dilihat (`seenMediaIds`), memastikan selalu tersaji hal-hal baru dan segar.
  * **State Hoisting**: Posisi scroll daftar karya tersimpan aman antar perpindahan tab navigasi.
* 🖼️ **Feed Beranda Imersif**:
  * Carousel pameran *Coming Soon* dengan banner visual tajam.
  * Kartu karya (*PostCard*) elegan dengan rasio media dinamis, tombol navigasi jadwal langsung, dan pemanggil 3D exhibit viewer.
* 🔍 **Explore & Unified Discovery**:
  * Grid eksplorasi 3 kolom dengan *Memory LRU Cache* (0ms) dan *Disk Cache* ter-downsample (360x480).
  * Pencarian terpadu dengan *debounce* instan: tab *For You, Accounts, Posts,* dan *Exhibits*.
  * Filter modal kategori dinamis berbasis *Bottom Sheet*.
* 🏛️ **3D Exhibition Editor, Viewer & Multiplayer (Unity 6 + Edgegap)**:
  * Pembuatan ruang pameran virtual interaktif (Small 9, Medium 14, Big 21, Event 60): modal detail native Kotlin (`Aa`), pemilihan template ruang, penempatan panel karya/furnitur, dan kontrol warna dinding.
  * Viewer pameran 3D berbasis **Unity 6** (proses `:unity` ter-embed) dengan data ruangan *real-time* (`room-dto`), *pinch-to-zoom* detail karya, katalog teleportasi, **Multiplayer real-time via Edgegap**, dan **Voice Chat** (presentasi host & ruang privat via Vivox/LiveKit).
* 📅 **Jadwal Pertemuan & Ruang Privat (Schedule & Request Meeting — UC-17)**:
  * Pengajuan, peninjauan, persetujuan/penolakan, dan pembatalan jadwal ruang privat dalam 4 tab: *Approved, Waiting, Requests,* dan *History* dengan **format waktu 24 jam lokal** (UTC ISO-8601).
  * Akses ruang privat terverifikasi melalui token sesi pendek (`sesi_ruangan_tokens`) dan notifikasi push **FCM HTTP v1**.
* 🤖 **Asisten Cerdas AI (Gemini Assistant)**:
  * Panel drawer interaktif dengan pengetahuan dasar ekosistem **VEN (Value Exchange Network)**, grounding data karya/pameran publik, kartu tautan rekomendasi klik-langsung, serta riwayat chat terisolasi per akun.
* 👥 **Multi-Akun (Account Switcher), Theme Engine & Multi-Bahasa (EN/ID)**:
  * Perpindahan antar akun tersimpan tanpa logout akun lain, palet kustom (`VexColors`) Dark & Light Mode dengan status bar adaptif, serta lokalisasi penuh **English (default) & Bahasa Indonesia**.

---

### 2. Backend API & Admin Web Panel
Dibangun di atas fondasi **Laravel 13** dengan performa tinggi dan struktur modular:

* **High-Performance RESTful API**: Endpoint JSON terstruktur rapi (`{data, message}`) untuk seluruh alur bisnis aplikasi mobile — autentikasi & OTP, profil, pameran, karya, undangan, pencarian, dan AI.
* **Web Admin Panel Terintegrasi**: Dasbor moderasi karya, verifikasi pameran, manajemen pengguna, inspeksi riwayat aktivitas (*LogAudit*), dan penjatuhan sanksi akun berbasis **Blade Views** dan **Tailwind CSS v4**.
* **Proteksi Mutasi Data**: Validasi ketat Form Request, *Policy-based authorization*, dan pencegahan injeksi payload.
* **Penanganan Galat Terpusat**: Semua endpoint `/api/*` selalu merespons JSON tanpa membocorkan detail internal; akses langsung dari browser dialihkan ke halaman 404 kustom.
* **Integrasi AI Gemini**: Endpoint analitik kurasi dan rekomendasi konten otomatis dengan grounding konteks pameran & karya.

---

### 3. Keamanan Berlapis: 7 Pilar Audit DB & Hardening Mobile

#### 🗄️ Backend — 7 Pilar Kepatuhan Audit Keamanan Basis Data

Backend VEN telah diaudit secara formal dan memenuhi 7 standar ketat arsitektur basis data:

| No | Standar Audit | Implementasi Teknis pada VEN |
|:--:|---|---|
| **1** | **Pembatasan Akses dengan View** | Filter data sensitif (`kata_sandi`, `google_id`, `role`) menggunakan view basis data `v_pengguna_publik` untuk konsumsi endpoint publik. |
| **2** | **Hashing & Salting** | Proteksi seluruh kata sandi menggunakan algoritma **Bcrypt** (`$2y$`) dengan *salt* unik dinamis. |
| **3** | **Enkripsi AES-256-GCM & Blind Index** | Enkripsi simetris data sensitif pihak ketiga (`google_id`) via AES-256-GCM dengan *Blind Index* (HMAC-SHA-256) untuk pencarian terenkripsi berkecepatan tinggi. |
| **4** | **Database Transactions (ACID)** | Eksekusi transaksi atomik (`DB::transaction`) yang menjamin sifat *Commit* pada alur sukses dan *Rollback* menyeluruh saat terjadi kendala. |
| **5** | **Concurrent Access & Locking** | Proteksi *race condition* saat moderasi sanksi akun dan klaim pameran dengan *Pessimistic Row Locking* (`lockForUpdate`). |
| **6** | **Backup Otomatis & Terjadwal** | Pencadangan basis data berkala setiap tengah malam (00:00) dengan retensi rotasi 30 hari serta perintah manual DBA `ven:backup-db`. |
| **7** | **Disaster Recovery Sandbox Verification** | Otomasi verifikasi pemulihan cadangan database ke sandbox terisolasi via perintah `ven:restore-db`. |

> 📖 *Dokumentasi teknis lengkap masing-masing kepatuhan dapat ditinjau di direktori [`backend-api/backend/docs/`](backend-api/backend/docs/).*

#### 📱 Mobile Client — Hardening Keamanan Aplikasi

| Lapisan | Implementasi pada `ven-mobile` |
|---|---|
| **Penyimpanan Sesi** | Token & data pengguna terenkripsi **AES-256-GCM** via **AndroidKeyStore** (`util/SecurePrefs`) dengan migrasi transparan dari data lama — kecil kemungkinan dibaca dari root/backup. |
| **Transport** | Build release **HTTPS-only** (`networkSecurityConfig`); cleartext hanya diizinkan untuk emulator/localhost pada build debug. |
| **Backup** | Preferensi sesi sensitif dikecualikan dari *cloud backup* & *device transfer* (`backup_rules` / `data_extraction_rules`). |
| **Logging** | Interceptor HTTP level `BODY` hanya aktif pada build debug — kata sandi, OTP, dan JWT tidak pernah tercetak di logcat release. |
| **Komponen** | Activity Unity tidak `exported` (tidak dapat dipanggil aplikasi lain); `proguard-rules.pro` disiapkan untuk obfuskasi release. |

---

## 📁 Struktur Repositori

```text
ven/
├── .agents/                   # Panduan AI rules, best practices, dan workflow skills
│   ├── rules/                 # Aturan koding bersih, arsitektur, dan kebijakan git
│   └── skills/                # Standar spesialisasi Laravel, Android Compose, dan TDD
├── backend-api/
│   └── backend/               # Core Laravel Backend & Admin Web Panel
│       ├── app/
│       │   ├── Http/Controllers/ # Controller API dan Controller Web Admin
│       │   ├── Models/           # Eloquent Models (Karya, Pameran, Pengguna, Objek, dsb.)
│       │   ├── Services/         # Layer Logika Bisnis & Layanan Gemini AI
│       │   └── Observers/        # Observer Aktivitas & Audit Database
│       ├── config/               # Konfigurasi database multi-role, backup, & AI
│       ├── database/             # Migrasi skema database, Seeder data, & Views
│       ├── docs/                 # Dokumentasi formal 7 pilar audit keamanan database
│       ├── resources/views/      # Template Blade untuk Admin Web Panel (Tailwind CSS v4)
│       └── tests/                # Automated PHPUnit Test Suites
├── ven-mobile/                # Aplikasi Klien Android Native
│   ├── app/src/main/
│   │   ├── java/com/ven/app/
│   │   │   ├── core/             # Konfigurasi global (AppConfig) & lokalisasi (AppStrings)
│   │   │   ├── data/             # API Service, SessionManager terenkripsi, & Data Models
│   │   │   ├── ui/
│   │   │   │   ├── components/   # Komponen UI bersama (VexButton, VexTextArea, PostCard, ...)
│   │   │   │   ├── navigation/   # Routing AppNavigation & BottomNav Bar
│   │   │   │   ├── screens/      # Feature Screens (Home, Explore, Schedule, AI, Create, ...)
│   │   │   │   └── theme/        # Token desain resmi VEN (Color, Space, Radius, Typography)
│   │   │   └── util/             # Utility (SecurePrefs, DateFormatter, GoogleAuth, ...)
│   │   └── res/                  # Vector drawables, strings lokalisasi, & resource visual
│   ├── unityLibrary/             # Modul Unity 3D Viewer (il2cpp)
│   └── docs/DESIGN.md            # Spesifikasi desain visual & alur interaksi Figma
├── docs/                      # STATUS-PROYEK-VEN.md — status modul, verifikasi, & kendala
└── postman/                   # Koleksi pengujian endpoint API & suite verifikasi audit
```

---

## 🚀 Panduan Memulai Cepat (Getting Started)

### Prasyarat Sistem

| Komponen | Kebutuhan |
|---|---|
| 🖥️ **Backend** | PHP >= 8.3 (`pdo_mysql`, `openssl`, `mbstring`, `fileinfo`, `curl`), Composer >= 2.6, MySQL >= 8.0/8.4 (Laragon sangat disarankan di Windows), Node.js >= 18 + npm |
| 📱 **Mobile** | Android Studio (Ladybug / Meerkat / terbaru), JDK 17, Android SDK Platform 34/35 |
| 🧩 **Opsional** | `mysqldump` di `PATH` (backup/restore), API key Google AI Studio (Gemini), kredensial Google OAuth |

> 💡 Di Windows, `php` dan `mysql` tidak otomatis ada di `PATH`. Pakai path lengkap bila perlu, mis. `C:\laragon\bin\php\php-8.3.33-Win32-vs16-x64\php.exe artisan ...`.

---

### Langkah Setup Backend & Database

> ⚡ **Jalur cepat:** satu perintah `php artisan ven:initialize-db` sudah menjalankan seluruh rantai yang benar — `ven:setup-db` (buat database + 4 akun MySQL + role) → `migrate --database=mysql_dba` → `ven:setup-db` lagi untuk menyelaraskan grants per tabel.

**1. Masuk ke folder backend & pasang dependensi PHP**
```bash
cd backend-api/backend
composer install
```

**2. Siapkan file `.env`**
```bash
cp .env.example .env
php artisan key:generate
```
Isi minimal variabel berikut; sisanya boleh kosong untuk pengembangan lokal:

| Variabel | Keterangan |
|---|---|
| `VEN_CUSTOM_KEY` | **Wajib**, >= 32 karakter acak — kunci AES-256-GCM + Blind Index untuk `google_id`. Buat dengan `openssl rand -base64 32` atau `php -r "echo bin2hex(random_bytes(32));"` |
| `DB_DATABASE` | Nama database, default `ven` |
| `DB_APP_PASSWORD` · `DB_USER_PASSWORD` · `DB_ADMIN_PASSWORD` · `DB_DBA_PASSWORD` | Password 4 akun MySQL yang dibuat pada langkah 4. **Ganti placeholder `secret` sebelum lanjut** — nilai inilah yang dipakai `ven:setup-db` untuk `CREATE USER` |
| `MYSQL_ROOT_USER` | Akun root MySQL untuk `ven:setup-db` (default `root`). Password-nya **ditanyakan interaktif**, tidak disimpan di `.env` |
| `VEN_DB_CLIENT_HOST` | Host asal koneksi keempat akun MySQL, default `localhost` |
| `GEMINI_API_KEY` | Opsional — tanpa ini hanya fitur AI yang galat, modul lain tetap berjalan |

**3. Pastikan MySQL hidup dan kredensial root benar**
```bash
# Windows/Laragon: cek port lalu uji login root
netstat -ano | findstr :3306
mysql -u root -p -e "SELECT VERSION();"
```

**4. Inisialisasi database multi-role (satu perintah)**
```bash
php artisan ven:initialize-db --no-backup
```
Perintah ini meminta **password MySQL root** (dua kali, karena `ven:setup-db` dipanggil di dua tahap). Di Laragon yang tanpa password root, cukup tekan Enter. `--no-backup` dipakai pada instalasi pertama: belum ada database maupun akun DBA untuk dicadangkan, sehingga backup justru gagal dan proses berhenti sebelum migrasi.

| Varian perintah | Kapan dipakai |
|---|---|
| `php artisan ven:initialize-db --no-backup` | Instalasi pertama / database masih kosong |
| `php artisan ven:initialize-db` | Database sudah berisi data — otomatis dicadangkan dulu ke `storage/app/backups/` |
| `php artisan ven:initialize-db --fresh` | ⚠️ **Merusak data**: `DROP DATABASE` lalu setup dari nol (backup dilewati) |

**5. (Opsional) Isi data awal**
```bash
php artisan db:seed
```
Seeder bersifat idempoten dan otomatis memakai koneksi `mysql_dba`: kategori, 13 akun uji (`admin@ven.test` + 12 akun demo), model 3D, serta 100 karya dan 12 pameran dummy beserta asetnya. Untuk hanya data karya/pameran: `php artisan db:seed --class=DummyKaryaPameranSeeder`.

**6. Hubungkan storage publik & build aset panel admin**
```bash
php artisan storage:link
npm install
npm run build          # sekali saja; pakai `npm run dev` saat mengembangkan tampilan
```

**7. Jalankan server**
```bash
php artisan serve
```
API aktif di `http://127.0.0.1:8000`, panel admin di `http://127.0.0.1:8000/admin`. Root `/` sengaja dijawab 404 agar panel tidak terekspos. Scheduler opsional: `php artisan schedule:work` (backup 00:00, retensi 03:00).

---

### Setup Manual (setara, per langkah)

```bash
php artisan ven:setup-db                      # 1. buat database, 4 akun MySQL, role admin_role/user_role
php artisan migrate --database=mysql_dba      # 2. buat tabel & view (WAJIB koneksi DBA)
php artisan ven:setup-db                      # 3. selaraskan grants per tabel/kolom SETELAH tabel ada
php artisan db:seed                           # 4. opsional
php artisan storage:link && npm run build     # 5. aset panel admin
```

Dua hal yang paling sering salah:

1. **Urutan grants** — `ven:setup-db` sebelum migrasi hanya membuat database + user (output: `Tabel belum ada`). Grants granular baru bisa diterapkan setelah tabel/view ada, jadi jalankan `ven:setup-db` sekali lagi sesudah `migrate`.
2. **Koneksi migrasi** — `php artisan migrate` tanpa `--database=mysql_dba` gagal karena akun aplikasi `ven` sengaja hanya memegang hak login & log (least privilege).

---

### Verifikasi Setelah Setup

| Perintah | Hasil yang diharapkan |
|---|---|
| `php artisan migrate:status --database=mysql_dba` | Seluruh migrasi berstatus `Ran` |
| `php artisan ven:setup-db` | `Hak akses granular per tabel/kolom berhasil diselaraskan.` tanpa warning |
| `curl -s -o /dev/null -w "%{http_code}" http://127.0.0.1:8000/admin` | `302` (redirect ke `/admin/login`) |
| `curl -s -o /dev/null -w "%{http_code}" -L http://127.0.0.1:8000/admin` | `200` (halaman sign-in admin) |
| `curl -s -o /dev/null -w "%{http_code}" http://127.0.0.1:8000/api/pameran` | `401` — normal, endpoint butuh Bearer token Sanctum |
| `php artisan tinker --execute="echo DB::connection('mysql_user')->table('karya')->count();"` | Angka > 0 setelah seeder — membuktikan grants `ven_user` benar |

---

### Troubleshooting Setup

| Gejala | Penyebab | Solusi |
|---|---|---|
| Berhenti di prompt `Password MySQL untuk ROOT` | Menunggu input interaktif | Ketik password root MySQL, atau Enter bila kosong |
| `Gagal terhubung ke MySQL sebagai root` | MySQL mati / port beda / password salah | Nyalakan MySQL (Laragon), cek `DB_HOST` & `DB_PORT`, ulangi |
| `Base table or view not found: ...pengguna` saat `ven:setup-db` | Tabel belum dimigrasi | Jalankan `migrate --database=mysql_dba`, lalu `ven:setup-db` lagi |
| `Access denied for user 'ven'@'...'` saat migrasi | Memakai akun aplikasi (least privilege) | Tambahkan `--database=mysql_dba` |
| `Backup gagal` pada `ven:initialize-db` pertama | Belum ada DB/akun DBA, atau `mysqldump` tak ditemukan | Pakai `--no-backup`, atau set `MYSQL_DUMP_PATH` |
| Panel admin tampil tanpa CSS/JS | `public/build` belum ada | `npm install && npm run build` |
| Semua `/api/*` membalas `401` | Belum ada token Sanctum | Login lewat API dulu — bukan kerusakan server |

---

### Langkah Menjalankan Mobile App

1. **Konfigurasi endpoint API**: salin/atur file `ven-mobile/.env`:
   ```env
   # Emulator Android memakai host loopback bawaan
   BASE_URL=http://10.0.2.2:8000/api/
   # Google Web Client ID untuk Sign-In
   GOOGLE_SERVER_CLIENT_ID=<client-id-anda>
   ```
   > 💡 *Untuk perangkat fisik, ganti `10.0.2.2` dengan IP LAN komputer Anda. Build release wajib memakai `https://` — aplikasi menolak base URL non-HTTPS pada mode release.*
2. Buka folder [`ven-mobile/`](ven-mobile/) di **Android Studio**.
3. Biarkan Gradle melakukan sinkronisasi dependensi proyek (*Gradle Sync*).
4. Pastikan backend API berjalan.
5. Pilih target perangkat (Emulator atau Perangkat Fisik via USB Debugging).
6. Klik **Run 'app'** (`Shift + F10`) atau jalankan perintah kompilasi:
   ```powershell
   cd ven-mobile
   .\gradlew.bat installDebug
   ```

---

## 🧰 Perintah Artisan VEN (Backend)

| Perintah | Fungsi |
|---|---|
| `php artisan ven:initialize-db [--no-backup\|--fresh] [--path=...]` | Inisialisasi penuh: backup opsional → buat database/user/role → migrasi → selaraskan grants |
| `php artisan ven:setup-db [--fresh]` | Buat database `ven`, 4 akun MySQL (`ven`, `ven_user`, `ven_admin`, `ven_dba`), role, dan grants granular per tabel. `--fresh` menghapus database lebih dulu |
| `php artisan migrate --database=mysql_dba` | Migrasi skema, view, dan hak akses — selalu lewat koneksi DBA |
| `php artisan ven:backup-db [--path=...]` | Dump `mysqldump` ke `storage/app/backups/` (default) memakai akun DBA |
| `php artisan ven:restore-db --path=<file.sql> [--db=ven_restore] [--fresh]` | Restore dump; `--db` untuk verifikasi ke sandbox terisolasi |
| `php artisan ven:enkripsi-google-id` | Enkripsi `google_id` plaintext lama ke AES-256-GCM + isi blind index |
| `php artisan ven:kedaluwarsakan-undangan` | Tandai undangan yang jadwalnya lewat sebagai ditolak |
| `php artisan ven:seed-privat-aktif [--email=...]` | Buat 2 sesi Ruang Privat aktif untuk pengujian manual (kreator & pengunjung) |
| `php artisan db:seed [--class=...]` | Isi/segarkan data awal (idempoten, otomatis via koneksi DBA) |
| `php artisan schedule:work` | Jalankan scheduler: backup 00:00, retensi & pembersihan 03:00 |

**Pembagian hak akses MySQL (least privilege):**

| Akun | Hak |
|---|---|
| `ven` (APP) | Hanya autentikasi & pencatatan log: `SELECT`/`INSERT`/`UPDATE` kolom terbatas pada `pengguna`, `reset_kata_sandi`, `personal_access_tokens` |
| `ven_user` (USER) | Seluruh operasi bisnis pengguna: karya, pameran, undangan, ruangan, notifikasi, dsb. |
| `ven_admin` (ADMIN) | Moderasi & audit: sanksi akun, soft delete karya/pameran, baca log |
| `ven_dba` (DBA) | DDL, migrasi, backup & restore (`GRANT ALL` pada database `ven` + `PROCESS`) |

---

## 🧪 Pengujian Otomatis (Automated Testing)

Integritas sistem VEN diuji secara berkala untuk memastikan reliabilitas tinggi — hasil verifikasi terakhir: **7 Desember 2026** (termasuk konsolidasi **20 file migrasi bersih** `000001`–`000018` & `ven:initialize-db --fresh`).

### 1. Backend API & Keamanan Database (PHPUnit)
```powershell
cd backend-api/backend
php artisan test
```
> ✅ **Status: 188 test — 188 lulus, 1095 assertion (100% lulus, 0 galat)** — termasuk 188 test method pada `ven_testing` (strict mode).

> ⚠️ Pengujian wajib menggunakan database `ven_testing`; dilarang mengarahkan test ke database aplikasi `ven`.

### 2. Android Mobile Client (Gradle Unit Test)
```powershell
cd ven-mobile
.\gradlew.bat testDebugUnitTest
```
> ✅ **Status: 145 test — 145 lulus (25 suite, 100% lulus, 0 galat)** — mencakup ViewModel, UiState, navigasi, & logika utilitas.

### 3. Build & Smoke Test
```powershell
cd ven-mobile
.\gradlew.bat assembleDebug
```
> ✅ **Status: BUILD SUCCESSFUL** — APK debug (~87,7 MB, filter ABI `arm64-v8a`) tersedia di `app/build/outputs/apk/debug/`.

### 4. Postman API Suite
Koleksi lengkap pengujian endpoint API dan verifikasi 7 pilar kepatuhan database tersedia di folder [`postman/`](postman/) siap diimpor ke Postman.

### 5. Validasi Live Multiplayer 2 Akun (Laravel + Edgegap + Unity Netcode)

> [!TIP]
> Kedua akun (`fajri` di emulator Android & `rakapratama` pada sesi kedua) otomatis mendapatkan instance dedicated server Edgegap yang sama (`request_id: c4c83afc72ef` — `34.0.79.203:31552` UDP) dari endpoint `POST /api/room-server/13` dan tersinkronisasi real-time di dalam ruang pameran `#13`.

#### Tangkapan Layar Menghadap Pengguna Lain (`rakapratama`)

| **Sudut Pandang Orang Pertama (1st-Person)** — menghadap avatar `rakapratama` | **Sudut Pandang Orang Ketiga (3rd-Person)** — dua karakter berhadapan |
|:---:|:---:|
| ![Sudut Pandang Orang Pertama (1st-Person) — Menghadap Avatar rakapratama](docs/images/multiplayer_clean_1st.png) | ![Sudut Pandang Orang Ketiga (3rd-Person) — Dua Karakter Berhadapan di Ruang Pameran](docs/images/multiplayer_clean_3rd.png) |

#### Ringkasan Teknis Pengujian

| Komponen | Hasil Aktual |
| --- | --- |
| **Akun 1 (Android `emulator-5554`)** | `fajri` — masuk Pameran `#13` (*Cyber Security Expo*) |
| **Akun 2 (Client Kedua)** | `rakapratama` — masuk Pameran `#13` yang sama |
| **Provisioning Backend** | [RoomServerController.php](backend-api/backend/app/Http/Controllers/Pengguna/RoomServerController.php) & [LayananEdgegapServer.php](backend-api/backend/app/Services/Edgegap/LayananEdgegapServer.php) memakai ulang `request_id: c4c83afc72ef` |
| **Dedicated Server Edgegap** | Versi `26.11.25-00.35.24-UTC` (`34.0.79.203:31552` UDP, `Status.READY`) |
| **Sinkronisasi Avatar & NameTag** | `RoomMultiplayerSync.cs` me-render karakter 3D `Body` + label username `rakapratama` |
| **Unit & Feature Test Backend** | `EdgegapServerTest` & `DiskusiRuanganRoomDtoTest` — **8/8 lulus (32 assertion)** |

---

## 📊 Status Proyek & Dokumentasi

| Dokumen | Isi |
|---|---|
| 📋 [`docs/STATUS-PROYEK-VEN.md`](docs/STATUS-PROYEK-VEN.md) | Status modul per fitur (✅/⚠️/❌), hasil verifikasi terkini (test, build, tanggal, commit), daftar bagian mock, dan kendala aktif beserta rekomendasinya. |
| 🎨 [`ven-mobile/docs/DESIGN.md`](ven-mobile/docs/DESIGN.md) | Spesifikasi design system Vex: palet warna, tipografi, spacing, komponen, dan pola interaksi. |
| 🗄️ [`backend-api/backend/docs/`](backend-api/backend/docs/) | Dokumentasi formal 7 pilar audit keamanan basis data. |
| 🧪 [`postman/`](postman/) | Koleksi Postman pengujian API & audit keamanan. |

---

## 🛠️ Standar Pengembangan & Git Workflow

1. **Clean Code & Architecture**: Seluruh kontribusi wajib mengikuti kaidah *Skinny Controller, Business Logic in Services, Unidirectional Data Flow (Compose)*, dan dokumentasi fungsi yang rapi — lihat [`.agents/rules/`](.agents/rules/).
2. **Status Proyek Selalu Sinkron**: Setiap penambahan/perubahan/penghapusan fitur **wajib** memperbarui [`docs/STATUS-PROYEK-VEN.md`](docs/STATUS-PROYEK-VEN.md) pada commit yang sama.
3. **Kebijakan Git Push**:
   * **AI Agent dilarang menjalankan `git push` otomatis**.
   * Seluruh eksekusi `git push` ke remote repository adalah **hak prerogatif eksklusif dari Developer (Pengguna)** secara manual.

---

## 👥 Tim Pengembang & Kontributor

Dikembangkan oleh **Tim Pengembang VEN** menggunakan pendekatan kolaborasi lintas domain (Backend, Mobile Android, Unity 3D, UI/UX, & QA).

<table>
  <tr>
    <td align="center" width="33%">
      <a href="https://github.com/fajpras"><img src="https://github.com/fajpras.png?size=80" width="64" style="border-radius:50%" alt="@fajpras" /><br/><b>@fajpras</b></a><br/>
      <sub>Backend Laravel · DB Multi-Role · Unity 3D · Edgegap &amp; DevOps</sub>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/wvndy"><img src="https://github.com/wvndy.png?size=80" width="64" style="border-radius:50%" alt="@wvndy" /><br/><b>@wvndy</b></a><br/>
      <sub>Google OAuth · Enkripsi AES-256-GCM · Gemini AI &amp; Keamanan</sub>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/daffarwesa"><img src="https://github.com/daffarwesa.png?size=80" width="64" style="border-radius:50%" alt="@daffarwesa" /><br/><b>@daffarwesa</b></a><br/>
      <sub>Mobile Android (Jetpack Compose) &amp; Alur Autentikasi</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <a href="https://github.com/humayra19"><img src="https://github.com/humayra19.png?size=80" width="64" style="border-radius:50%" alt="@humayra19" /><br/><b>@humayra19</b></a><br/>
      <sub>UI/UX Design · Antarmuka Mobile &amp; Dokumentasi</sub>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/achel-silitonga"><img src="https://github.com/achel-silitonga.png?size=80" width="64" style="border-radius:50%" alt="@achel-silitonga" /><br/><b>@achel-silitonga</b></a><br/>
      <sub>Antarmuka Mobile · Pengujian (QA) &amp; Dokumentasi</sub>
    </td>
    <td align="center" width="33%">
      <a href="https://github.com/fajpras/VEN/graphs/contributors"><b>3D &amp; QA Contributor</b></a><br/>
      <sub>Aset 3D Unity · Pengujian &amp; Pendukung Pengembangan</sub>
    </td>
  </tr>
</table>

### ✨ Kontributor GitHub

<div align="center">

<a href="https://github.com/fajpras/VEN/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=fajpras/VEN&columns=6" alt="Kontributor Repositori VEN" />
</a>

<br/><br/>

[![Commit Activity](https://img.shields.io/github/commit-activity/m/fajpras/VEN?style=flat-square&logo=github&color=6366F1)](https://github.com/fajpras/VEN/graphs/commit-activity)
[![Stars](https://img.shields.io/github/stars/fajpras/VEN?style=flat-square&logo=github&color=F59E0B)](https://github.com/fajpras/VEN/stargazers)
[![Forks](https://img.shields.io/github/forks/fajpras/VEN?style=flat-square&logo=github&color=10B981)](https://github.com/fajpras/VEN/network/members)
[![Issues](https://img.shields.io/github/issues/fajpras/VEN?style=flat-square&logo=github&color=EF4444)](https://github.com/fajpras/VEN/issues)

</div>

---

## 📄 Lisensi & Hak Cipta

Hak Cipta © 2026 Tim Pengembang **VEN (Value Exchange Network)**.
Seluruh hak cipta dilindungi undang-undang.

<div align="center">
  <sub>Dibangun dengan 💜 oleh Tim Pengembang VEN</sub>
</div>
