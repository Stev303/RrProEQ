# Checklist QA — RrProEQ Android Only

## Fitur yang harus diuji
- [ ] EQ 31-band: semua frekuensi, gain, Q, tipe filter, reset flat.
- [ ] Spectrum Analyzer: izin RECORD_AUDIO, level dan spektrum, restart Visualizer.
- [ ] Compressor: threshold, ratio, attack, release, knee, makeup, auto-makeup.
- [ ] Master controls: clarity, virtualizer, limiter, surround, drive.
- [ ] 360°: on/off, speed, direction, depth, width, bypass.
- [ ] Pro DSP: keenam modul, bypass all, quick presets, masking scan/fix/clear.
- [ ] Preset: save, overwrite, rename, duplicate, delete, JSON import/export.
- [ ] Persistence: tutup aplikasi, buka ulang, pastikan preset dan Pro DSP state pulih.
- [ ] Trial/license: trial baru, kedaluwarsa, aktivasi dan restore state.
- [ ] UI: navigasi, dialog, orientasi, ukuran layar kecil, tombol dan slider.

## Build CI
1. Push seluruh isi folder `RrProEQ` ke repository Android-only.
2. Buka GitHub → Actions → `Build & Publish Rr Pro EQ APK`.
3. Pastikan langkah `testDebugUnitTest` dan `assembleDebug` sama-sama berhasil.
4. Unduh artifact `Rr-Pro-EQ-Debug-APK`.
5. Instal APK dan jalankan uji perangkat pada daftar di atas.

## Catatan batas DSP
Pro Modules di system output saat ini menggunakan pemetaan EQ/MBC yang didukung Android. `RealtimePcmProcessor` tidak otomatis memproses audio aplikasi lain. Saturasi dan harmonic generation sample-level memerlukan jalur PCM yang dikendalikan aplikasi. Dukungan efek output mix juga berbeda antar-OEM.
