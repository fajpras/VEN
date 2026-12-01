# AI Agent Rules - VEN (Virtual Exhibition Navigator)

Dokumen ini memuat panduan utama bagi AI Coding Agent dalam mengembangkan dan memelihara ekosistem VEN (Backend Laravel, Mobile Android, & Unity 3D Library).

---

## 1. Arsitektur Proyek
- **Backend API**: `backend-api/backend` (Laravel 11/13, PHP 8.3, MySQL Multi-Role)
- **Mobile Client**: `ven-mobile` (Android Kotlin, Jetpack Compose, Material 3)
- **Unity 3D Library**: `D:\UNITY\VEN` (Unity 6, Vivox Voice, export ke `ven-mobile/unityLibrary`)

---

## 2. Prinsip Kerja AI Agent
1. **Koding Bersih & Struktur Rapi (Clean Code & Architecture)**:
   - Patuhi aturan di `.agents/rules/clean-code.md` dan skill `clean-code-architecture`.
   - Gunakan *skinny controller*, pisahkan logika bisnis ke `app/Services/`, dan validasi ke `app/Http/Requests/`.
   - Di Android, terapkan Unidirectional Data Flow (UDF) dengan memisahkan `Screen.kt` (stateless), `Route.kt` (stateful), `ViewModel.kt`, dan `UiState.kt` dalam subfolder fitur masing-masing.
   - Tidak meninggalkan dead code, import yang tidak terpakai, atau debug statement liar (`dd()`, `dump()`, `Log.d` sementara).
2. **Verifikasi Melalui Testing (TDD First)**:
   - Sebelum menyatakan tugas selesai, selalu jalankan test suite terkait di `backend-api/backend` via PHPUnit (`vendor/phpunit/phpunit/phpunit <path-test>`).
   - Testing wajib menggunakan database `ven_testing`, dilarang mengubah konfigurasi untuk menyentuh database produksi `ven`.
3. **Larangan Git Push Otomatis untuk AI (Manual by User Only)**:
   - AI Agent dilarang keras menjalankan perintah `git push` secara otomatis dalam bentuk apa pun.
   - Semua pekerjaan AI hanya sebatas commit lokal (`git commit`).
   - Eksekusi `git push` ke remote repository adalah hak eksklusif yang hanya dilakukan secara manual oleh Pengguna (Developer).
   - Jangan membuat hook atau konfigurasi sistem yang menghalangi Pengguna dalam menjalankan `git push`.
   - Commit yang sudah terjadi di masa lalu dibiarkan saja.
4. **Keamanan & Privasi Data**:
   - Seluruh data sensitif pihak ketiga (Google ID) wajib dienkripsi dengan AES-256-GCM dan didampingi Blind Index via `VEN_CUSTOM_KEY`.
   - Jangan pernah menampilkan plain kata sandi, token OTP, atau kunci enkripsi di logging atau JSON response publik.
   - Patuhi arsitektur MySQL Multi-Role (*Least Privilege*): `mysql_user`, `mysql_admin`, `mysql_dba`, `mysql` (app).
5. **Database Concurrency & Logging**:
   - Observer aktivitas harus mengimplementasikan `ShouldHandleEventsAfterCommit`.
   - Pemanggilan manual `LogSistem::aktivitas` tidak boleh dilakukan di dalam transaksi data yang belum di-commit untuk mencegah *lock-wait* antar koneksi PDO.
6. **Sinkronisasi Status Proyek (Wajib Saat Ada Fitur Baru)**:
   - Setiap penambahan, perubahan, atau penghapusan fitur **wajib memperbarui** `docs/STATUS-PROYEK-VEN.md` pada perubahan/commit yang sama.
   - Status modul harus diubah sesuai kondisi nyata: `✅ Selesai`, `⚠️ Sebagian`, atau `❌ Belum/Mock`.
   - Modul yang sebelumnya mock dan kini sudah tersambung API harus dipindahkan dari bagian "Masih Mock" ke "Sudah Selesai".
   - Angka hasil test (backend/Android), tanggal verifikasi, branch, dan commit wajib diperbarui.
   - Blok ringkasan `**Perubahan ...**` di bagian atas `docs/STATUS-PROYEK-VEN.md` **hanya menyimpan maksimal 3 perubahan terakhir** (hapus entri ke-4 dan lebih lama saat menambah entri baru).
   - Dilarang menandai fitur "selesai" tanpa bukti test/build/smoke test.
   - Patuhi detail aturan di `.agents/rules/status-proyek.md`.
7. **Standar Ruang Privat, Unity 3D, & Sinkronisasi `unityLibrary`**:
   - Tidak ada sistem lobby *waiting-approval*; akses ruang privat divalidasi sebelum masuk melalui `POST /api/undangan/{id}/masuk` + token sesi pendek (`sesi_ruangan_tokens`) + status `dibatalkan` (`StatusUndangan`).
   - Komunikasi Kotlin ↔ Unity wajib memakai kontrak JSON v1 dengan antrean pesan di `UnityBridge` hingga event `ready` diterima.
   - `PillVoice` hanya untuk Ruang Privat dan Pemilik Pameran di ruang umumnya; `voice.Join(...)` Vivox **hanya dipanggil bila pengguna berhak bicara (`isPrivateRoom || isRoomOwner`)** agar pengunjung ruang publik tidak memicu indikator privasi mikrofon Android.
   - `micIcons` di `PlayScreenUI` wajib dikumpulkan khusus dari `MicButton` (jangan gabungkan array Inspector lama).
   - Hook tombol `InfoButton` (`InteractiveSpotlightGuide`) wajib mengikat `onClick` pada parent **dan seluruh child `Button`** (karena `InfoButton/Icon` memiliki komponen `Button` sendiri di scene).
   - Setelah menyinkronkan export Unity (`robocopy /MIR`) ke `ven-mobile/unityLibrary/src/main`, **wajib segera restore**:
     `git checkout -- ven-mobile/unityLibrary/src/main/java/com/unity3d/player/appui/HapticFeedback.java ven-mobile/unityLibrary/src/main/java/com/unity3d/player/appui/AppUIGameActivity.java`
   - Jalankan Gradle CLI dengan `--no-daemon` saat Android Studio terbuka untuk mencegah race condition `R.jar`.
8. **Migrasi DB Lokal, Grants, & Fixture Test CI**:
   - Migrasi database lokal `ven` wajib memakai `--database=mysql_dba` karena akun aplikasi `ven` bersifat *strictly least-privilege* (hanya login & log).
   - Setiap penambahan/penghapusan tabel atau kolom wajib diselaraskan di `SetupDatabase.php` dan `SetupDatabaseGrantsTest.php`, lalu verifikasi dengan `php artisan ven:setup-db` (0 warning).
   - Seluruh fixture `Model3D::create(...)` pada Feature Test wajib menyertakan kolom wajib `kapasitas` dan `gambar` agar tidak gagal di database CI fresh (`ven_testing`) dengan MySQL strict mode.
   - Pemanggilan API sekunder di ViewModel Android (mis. `ApiUndangan.getSesiAktif()`) wajib berjalan non-blocking agar tidak menghambat render feed utama maupun unit test offline.
9. **Konfigurasi Lingkungan Uji Lokal (`.env`)**:
   - Emulator Android langsung (tanpa `adb reverse`): `BASE_URL=http://10.0.2.2:8000/api/` pada `ven-mobile/.env` dan `APP_URL=http://10.0.2.2:8000` pada `backend-api/backend/.env`.
   - Emulator atau HP Fisik via USB: `BASE_URL=http://127.0.0.1:8000/api/` pada `ven-mobile/.env` dan `APP_URL=http://127.0.0.1:8000` pada `backend-api/backend/.env` + jalankan `adb reverse tcp:8000 tcp:8000`.
10. **Aturan Koordinasi Multi-Agent (`/swarm`)**:
    - Bila pengguna mengaktifkan `/swarm`, pecah kepemilikan worker berdasarkan batas layer yang tidak bertabrakan: `backend` (`backend-api/backend`), `android` (`ven-mobile/app`), `unity` (`D:\UNITY\VEN` & sync `unityLibrary`), dan `verifier` (PHPUnit, Gradle test, audit dead code).
    - Setiap worker tetap wajib mematuhi larangan `git push`, batas hak akses DB multi-role, dan pembaruan `docs/STATUS-PROYEK-VEN.md`.

---

## 3. Skills yang Tersedia
Bila menangani tugas spesifik, aktifkan skill di `.agents/skills/`:
- `clean-code-architecture`: Standar koding bersih, refactoring, dan penataan struktur folder profesional.
- `code-comments`: Standar penulisan, peninjauan, dan pembersihan komentar kode agar ringkas dan hanya menyimpan komentar yang bernilai.
- `laravel-backend-expert`: Standar backend Laravel, controller, service, multi-koneksi DB VEN.
- `laravel-best-practices`: Indeks aturan mendalam untuk optimasi query, Eloquent, validasi, dan job queue.
- `android-compose-expert`: Standar Android Kotlin, Jetpack Compose, MVVM/MVI.
- `ven-security-audit`: Standar keamanan AES-256-GCM, Blind Index, OTP, RBAC.
- `ven-tdd-testing`: Standar pengujian PHPUnit dan isolasi fixture test.

---

## 4. Aturan Tambahan (Rules)
Selain prinsip kerja di atas, AI Agent wajib membaca dan mematuhi aturan berikut:
- `.agents/rules/clean-code.md`: Standar koding bersih dan struktur folder.
- `.agents/rules/no-git-push.md`: Larangan `git push` otomatis oleh AI.
- `.agents/rules/status-proyek.md`: Kewajiban memperbarui status proyek setiap ada penambahan fitur.

