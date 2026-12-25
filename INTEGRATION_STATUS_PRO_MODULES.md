# Status integrasi 6 Pro DSP Modules — Android

## Integrasi source yang sudah dikerjakan

- `ProModulesRackPanel` ditambahkan sebagai tab **PRO DSP** di navigasi aplikasi.
- `ProModulesViewModel` menjadi state holder panel dan mendukung restore/export JSON.
- `AudioEngineService` mengimplementasikan `ProModulesDspAdapter`.
- `DynamicsController` menerima offset EQ modul dan menggabungkannya dengan 31-band dasar.
- Pada API 28+, konfigurasi MBC diperluas menjadi tiga band (low/mid/high) dan menerima `DynamicsHint` dari Pro Modules.
- Pada Android API 24–27, modul menggunakan pemetaan EQ/efek legacy; tidak semua fungsi dinamika tersedia.
- JSON modul disimpan ke SharedPreferences dan ke properti `proModulesJson` pada preset pengguna.
- Menambahkan unit test untuk bypass offsets, bass focus, De-Esser target band, dan batas output prosesor PCM.
- Workflow CI menjalankan unit test sebelum membangun APK.

## Pemetaan aktual dan batas fitur

| Modul | Jalur yang terhubung | Batasan |
|---|---|---|
| Bass Enhancement | EQ offset low-frequency + low-band MBC hint | Tidak melakukan subharmonic synthesis pada audio sistem |
| Analog Warmth | EQ tonal low-mid/high shelf | Saturasi tape/tube sample-level hanya ada di helper PCM, belum di jalur system output |
| Harmonic Generator | EQ presence offset + hint high-band bila terkait | Tidak membangkitkan harmonik sample-level pada audio sistem |
| Punch Control | MBC attack/release dan rasio mid-band | Bukan transient shaper PCM penuh pada system output |
| De-Esser | High-band MBC hint dan EQ cut | Bukan sidechain de-esser khusus dengan detector independen di system output |
| Frequency Masking Assistant | Analisis kurva 31-band, offset koreksi, undo/clear | Analisis memakai kurva EQ aplikasi, bukan pemisahan sumber/instrumen audio live |

## Batasan platform

Aplikasi menggunakan `audioSessionId = 0` untuk mencoba efek pada output mix. Android menyatakan penggunaan insert effect pada global output mix sudah deprecated. Perilakunya tergantung OEM, versi Android dan kebijakan audio perangkat. Engine tidak dapat dijamin memproses audio setiap aplikasi pada semua HP.

Untuk PCM DSP penuh dari sumber audio eksternal, aplikasi memerlukan jalur playback/capture yang dikuasai aplikasi (misalnya player internal atau playback capture dengan izin pengguna dan batasan kebijakan Android). Prosesor PCM helper tidak otomatis menerima buffer audio sistem.

## Verifikasi yang masih wajib

1. Jalankan workflow GitHub Actions: `testDebugUnitTest` dan `assembleDebug`.
2. Instal APK pada perangkat Android 9+ dan satu perangkat Android 7/8 bila ingin mendukung fallback.
3. Periksa `isEngineAttached`, Logcat `RrDynamicsController`, dan status Visualizer.
4. Uji YouTube/musik pada perangkat target; dukungan output mix tidak seragam.
5. Uji setiap slider, bypass, scan/clear masking, simpan/timpa/rename/duplicate preset, restart aplikasi, dan restore sesi.
6. Uji level output agar tidak clipping saat beberapa modul diaktifkan bersama.

Status build yang valid hanya berasal dari hasil GitHub Actions. Paket ini belum dapat menyatakan lulus build/perangkat sampai workflow dan uji HP berhasil.
