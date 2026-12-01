# Aturan Sinkronisasi Status Proyek

Aturan ini wajib ditaati oleh AI Agent setiap kali melakukan **penambahan, perubahan, atau penghapusan fitur** pada proyek VEN.

Dokumen acuan status proyek: **`docs/STATUS-PROYEK-VEN.md`**

---

## 1. Prinsip Utama

> **Setiap penambahan fitur mengubah status proyek.**

Artinya, pekerjaan pada kode **belum dianggap selesai** sebelum `docs/STATUS-PROYEK-VEN.md` diperbarui pada perubahan/commit yang sama. Dokumen status bukan pelengkap, melainkan bagian dari definisi selesai (*definition of done*).

---

## 2. Definisi "Penambahan / Perubahan Fitur"

Aturan ini berlaku untuk:

- Endpoint, route, controller, service, command, atau job baru di backend.
- Perubahan skema database/migrasi (`--database=mysql_dba`), grant di `SetupDatabase.php`, atau fixture test CI.
- Screen, composable, ViewModel, UiState, atau alur navigasi baru di Android.
- Sinkronisasi export Unity 3D (`D:\UNITY\VEN` → `ven-mobile/unityLibrary`), perubahan kontrak `UnityBridge` JSON v1, atau perbaikan scene/script Unity (Vivox, Spotlight Tour, katalog).
- Integrasi API baru (mengubah fitur dari mock/simulasi menjadi data nyata).
- Perubahan perilaku fitur yang sudah ada (misalnya validasi, alur publish, penyimpanan data).
- Penghapusan atau penggantian fitur (*deprecation*).
- Perbaikan kendala yang tercatat pada bagian "Kendala" di dokumen status.

Perubahan yang **tidak** mengubah status (misalnya refactor internal tanpa perubahan perilaku, perbaikan typo, atau update komentar) tetap wajib memperbarui bagian hasil verifikasi bila angka test berubah.

---

## 3. Kewajiban AI Agent

Saat menambahkan atau mengubah fitur, AI Agent **wajib**:

1. **Memperbarui baris modul terkait** di `docs/STATUS-PROYEK-VEN.md` dengan status yang sesuai.
2. **Memindahkan modul** dari bagian "Masih Mock / Belum Tersambung" ke bagian "Sudah Selesai" jika fitur sudah benar-benar terhubung ke backend.
3. **Memperbarui angka hasil verifikasi**: jumlah test backend, jumlah test Android, jumlah route, status build Android/Unity, serta hasil `php artisan ven:setup-db` bila skema/grant berubah.
4. **Memperbarui metadata dokumen**: tanggal verifikasi, branch aktif, dan commit terakhir.
5. **Menambah kendala baru** yang ditemukan, atau **menghapus kendala** yang sudah diperbaiki (tidak perlu menyimpan arsip tabel "Kendala yang Sudah Diperbaiki" karena riwayat perbaikan sudah tercatat di Git).
6. **Menyertakan `docs/STATUS-PROYEK-VEN.md`** dalam perubahan/commit yang sama dengan perubahan kode fitur.

---

## 4. Arti Status

| Simbol | Arti | Syarat |
|:--:|---|---|
| ✅ | **Selesai & terverifikasi** | Kode berjalan, terhubung ke API/database, dan dibuktikan dengan test atau smoke test |
| ⚠️ | **Sebagian / butuh konfigurasi** | Kode ada tetapi bergantung pada konfigurasi (API key, kredensial) atau baru sebagian alur yang tersambung |
| ❌ | **Belum / masih mock** | Masih menggunakan data dummy, simulasi `delay()`, atau placeholder |

**Larangan:** menandai fitur dengan ✅ tanpa bukti test, build, atau smoke test yang dijalankan pada sesi tersebut.

---

## 5. Format Pembaruan

- Tambahkan/ubah baris pada tabel modul yang relevan (Backend, Android, atau Artefak Pendukung).
- **Batas riwayat perubahan (maksimal 3 entri):** pada blok ringkasan `**Perubahan ...**` di bagian atas `docs/STATUS-PROYEK-VEN.md`, **hanya simpan maksimal 3 perubahan terakhir** (*rolling window*). Setiap kali menambahkan entri perubahan baru di paling atas, hapus entri yang ke-4 dan lebih lama agar dokumen tetap ringkas dan tidak menumpuk harian.
- Gunakan path file + nomor baris saat mencatat lokasi mock, misalnya:
  `ven-mobile/.../ScheduleScreen.kt:47`.
- Untuk kendala baru, gunakan tabel pada bagian "Kendala dan Rekomendasi Perbaikan" sesuai struktur prioritasnya: `No, Kendala, Dampak, Rekomendasi` (Prioritas Sedang) dan `No, Kendala, Rekomendasi` (Prioritas Rendah), dengan bukti file/baris dicantumkan di uraian kendala.
- Cantumkan perintah verifikasi yang dijalankan pada bagian "Cara Verifikasi Ulang" bila ada perubahan cara menjalankan.

---

## 6. Checklist Wajib Sebelum Menyatakan Tugas Selesai

- [ ] Fitur baru sudah diimplementasikan dan terhubung ke sumber data nyata.
- [ ] Jika ada perubahan skema/grants DB: migrasi lokal memakai `--database=mysql_dba`, `SetupDatabase.php` & `SetupDatabaseGrantsTest.php` selaras, dan `php artisan ven:setup-db` lulus dengan **0 warning**.
- [ ] Jika ada sinkronisasi `unityLibrary` (`robocopy /MIR`): `HapticFeedback.java` dan `AppUIGameActivity.java` sudah di-restore via `git checkout --`.
- [ ] Test terkait dijalankan (PHPUnit untuk backend, `./gradlew ... --no-daemon` untuk Android bila Android Studio terbuka) dan hasilnya dicatat.
- [ ] Build aplikasi diverifikasi (minimal `:app:assembleDebug --no-daemon` untuk perubahan Android).
- [ ] `docs/STATUS-PROYEK-VEN.md` sudah diperbarui (maksimal 3 entri perubahan terbaru di blok ringkasan atas, status modul, angka test, tanggal, branch, commit).
- [ ] Kendala baru/selesai sudah dicatat atau dihapus.
- [ ] Dokumen status disertakan dalam commit lokal bersama perubahan kode (tanpa `git push`).

---

## 7. Contoh Penerapan

**Kasus:** modul Schedule yang sebelumnya memakai `dummyScheduleUiState` kini tersambung ke endpoint `undangan`.

**Yang harus dilakukan:**

1. Ubah status baris *Schedule* di tabel Android dari `❌` menjadi `✅`.
2. Hapus baris *Schedule* dari tabel "Bagian yang Masih Mock".
3. Perbarui angka test Android dan backend bila ada test baru.
4. Perbarui tanggal verifikasi, branch, dan commit terakhir.
5. Sertakan `docs/STATUS-PROYEK-VEN.md` dalam commit yang sama.
