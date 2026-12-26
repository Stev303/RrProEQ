# RrProEQ — Android Only

RrProEQ adalah aplikasi equalizer Android dengan antarmuka Jetpack Compose. Paket ini hanya berisi proyek Android; source dan workflow VST3 telah dihapus.

## Fitur aplikasi

- **31-Band Pro EQ** — kurva ISO 20 Hz–20 kHz, gain dan tipe filter per band.
- **Spectrum Analyzer** — Visualizer Android untuk sesi output yang didukung perangkat.
- **Dynamics** — compressor, makeup gain, limiter dan kontrol clarity.
- **360° Audio** — rotasi/panning dan efek virtualizer/reverb yang bergantung pada dukungan OEM.
- **Preset Manager** — preset pabrik dan pengguna, simpan, timpa, rename, duplicate, dan JSON.
- **Gemini Preset Bridge** — parser dan ekspor/impor JSON preset.
- **Pro DSP Rack** — tab tambahan berisi Bass Enhancement, Analog Warmth, Harmonic Generator, Punch Control, De-Esser, dan Frequency Masking Assistant.
- **Pro DSP preset state** — konfigurasi modul disimpan bersama preset lokal dan sesi terakhir.

## Status pemrosesan Pro DSP

Panel dan adapter Pro DSP sudah disambungkan ke `AudioEngineService` / `DynamicsController`. Offset tonal dipetakan ke EQ 31-band, dan petunjuk kompresi dipetakan ke MBC tiga-band pada Android 9+ (API 28+). Pada Android versi lebih lama, hanya pemetaan EQ dan efek legacy yang tersedia.

**Batasan penting:** `RealtimePcmProcessor` adalah prosesor PCM murni untuk buffer yang dimiliki aplikasi. Ia belum menjadi jalur PCM untuk seluruh audio dari aplikasi lain. Karena itu, Analog Warmth dan Harmonic Generator pada jalur output sistem saat ini menggunakan pendekatan tonal/EQ, bukan saturasi dan pembangkitan harmonik sample-level. De-Esser menggunakan pemetaan high-band MBC/EQ, bukan prosesor sidechain khusus. Jangan menyamakan pemetaan tersebut dengan DSP PCM penuh.

## Kompatibilitas audio Android

Engine mencoba memakai efek pada output mix (`audioSessionId = 0`). Android mendokumentasikan bahwa insert effect global pada output mix sudah deprecated; hasilnya bergantung pada versi Android, OEM, dan kebijakan audio perangkat. Jika perangkat menolak efek tersebut, status `isEngineAttached` akan menunjukkan engine tidak terpasang. Uji pada perangkat nyata tetap wajib.

## Build dan test

- Android Gradle Plugin: 8.7.2
- Gradle CI: 8.9
- JDK: 17
- `minSdk`: 24
- `compileSdk`: 35
- CI menjalankan `testDebugUnitTest` dan `assembleDebug`.

AGP 8.7 memerlukan Gradle 8.9. Lihat tabel kompatibilitas resmi di dokumentasi Android: https://developer.android.com/build/releases/about-agp

## Pemeriksaan

Baca `QA_AUDIT.md` dan `INTEGRATION_STATUS_PRO_MODULES.md` untuk status pemeriksaan, keterbatasan dan item yang masih membutuhkan pengujian perangkat.


## Peringatan lisensi sebelum publikasi

Source `TrialLicenseManager.kt` masih memuat secret HMAC simetris di aplikasi. Karena repository saat ini publik, secret tersebut dapat dibaca dari source/APK. Sistem lisensi ini belum aman untuk distribusi komersial publik. Migrasikan ke tanda tangan asimetris atau validasi server sebelum mengandalkan aktivasi PRO sebagai kontrol keamanan.


## Signing APK dan pembaruan

Rilis harus memakai keystore Android yang sama setiap kali agar Android dapat memasang APK baru sebagai pembaruan tanpa menghapus data aplikasi. Jangan commit keystore atau password ke repository.

Workflow membaca repository secrets berikut saat membuat rilis:
- `ANDROID_KEYSTORE_BASE64`: isi file keystore yang di-encode Base64.
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

APK debug tetap hanya untuk CI; workflow menerbitkan rilis hanya jika signing secrets tersedia. Gunakan keystore yang sama dengan APK yang sudah terpasang. Jika APK lama berasal dari GitHub Actions yang memakai debug signing runner sementara, kunci tersebut tidak dapat dipulihkan dari source dan APK bertanda tangan baru tidak bisa memperbarui instalasi itu tanpa uninstall satu kali.

Kunci aktivasi yang disalin sebagai seluruh pesan WhatsApp kini diekstrak dari token `PRO-XXXX-XXXX-XXXX-XXXX`, jadi teks tambahan sesudah kode tidak merusak validasi PRO Lifetime.
