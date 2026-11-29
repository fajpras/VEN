## Ringkasan Perubahan
<!-- Jelaskan singkat apa yang ditambahkan, diperbaiki, atau diubah -->

## Area Terdampak
- [ ] Backend API (`backend-api/backend`)
- [ ] Android Mobile (`ven-mobile/app`)
- [ ] Unity Library (`ven-mobile/unityLibrary`)
- [ ] CI / Dokumentasi (`.github/`, `docs/`)

## Catatan Database & Konfigurasi
- [ ] Ada migration database baru (`php artisan migrate`)
- [ ] Ada variabel `.env` baru (cantumkan di `.env.example` tanpa nilai rahasia)
- [ ] Tidak ada perubahan skema/konfigurasi

## Checklist Sebelum Merge
- [ ] Tidak ada sisa merge conflict marker (`<<<<<<<`, `>>>>>>>`)
- [ ] Tidak ada file sensitif (`.env`, API key, `.keystore`, `.pem`) yang ikut ter-commit
- [ ] Perubahan sudah diuji secara lokal (PHPUnit / Android Unit Test / Emulator)
- [ ] Seluruh check **VEN CI** (Guardrail, Backend CI, Android CI) berstatus hijau
