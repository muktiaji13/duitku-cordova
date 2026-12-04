# DuitKu Android (Apache Cordova)

Repositori proyek aplikasi Android **DuitKu** (`id.mukutist.duitku`) yang terhubung ke API produksi `https://api-duitku.mukutist.my.id` dengan dukungan penuh **Offline-First Sync Queue**.

## Rilis Otomatis via GitHub Actions (Tanpa Install SDK Lokal)

Setiap *push* ke branch `main` atau pembuatan tag versi (misal `v2.1.0`) akan otomatis menjalankan workflow `.github/workflows/release-apk.yml` untuk:
1. Mengunduh pustaka offline (`Chart.js` & `Tailwind`) ke dalam bundle APK.
2. Mengompilasi & menandatangani (**V1/V2/V3 Signed Release**) file **`DuitKu-v2.1.0.apk`**.
3. Mempublikasikan file APK langsung ke halaman **GitHub Releases** agar siap diunduh pengguna ponsel Android.

## Build Lokal di Arch Linux (Opsional)

Jika ingin mengompilasi sendiri di komputer lokal:
```bash
npm install
npx cordova platform add android@13.0.0
npm run build:release
```
