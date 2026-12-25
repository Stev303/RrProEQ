# QA Audit — RrProEQ Android Only v35

Tanggal paket: 25 Desember 2026
Basis: source Android-only hasil ekstraksi dan perbaikan lokal.

## Hasil pemeriksaan statis

| Pemeriksaan | Hasil |
|---|---|
| ZIP sumber dapat diekstrak dan CRC valid | Lulus |
| Folder/source/workflow VST3 | Tidak ada |
| XML manifest dan resource | Dapat diparse |
| Referensi resource Android | Tidak ditemukan yang hilang pada pemeriksaan statis |
| Struktur Gradle app/root | Ditemukan |
| Gradle CI | Gradle 8.9, sesuai kebutuhan AGP 8.7.x |
| Navigasi tab Pro DSP | Ditambahkan sebagai tab keempat |
| Adapter Pro DSP ke AudioEngineService | Ditambahkan |
| EQ offsets modul | Digabung dengan kurva 31-band dasar |
| Dynamics hint | Dipetakan ke MBC 3-band API 28+ |
| State Pro DSP | Disimpan ke SharedPreferences dan JSON preset |
| Unit tests | Ditambahkan untuk perhitungan offsets dan PCM processor |
| Build APK lokal | Belum dijalankan |
| Uji perangkat Android fisik | Belum dijalankan |

## Perbaikan kode pada paket ini

1. Menghubungkan `ProModulesRackPanel` ke tab navigasi utama.
2. Menjadikan `AudioEngineService` implementasi `ProModulesDspAdapter`.
3. Menambahkan penyimpanan/restore state Pro DSP.
4. Menambahkan `proModulesJson` pada model preset agar state modul ikut tersimpan.
5. Menggabungkan offset EQ modul dengan gain EQ dasar tanpa menimpa state dasar.
6. Mengubah MBC Android 9+ menjadi tiga band (low/mid/high), lalu menerapkan hint ratio/threshold/attack/release dari Pro Modules.
7. Memastikan jalur legacy menerima offset EQ Pro DSP ketika clarity/limiter/spatial control diperbarui.
8. Memperbaiki helper PCM De-Esser agar detector memiliki state sendiri dan memperbaiki komponen harmonik genap dengan penghilangan DC.
9. Menambahkan unit tests dan menjalankannya di workflow sebelum `assembleDebug`.

## Status fungsi enam modul

| Modul | Status integrasi | Batas |
|---|---|---|
| Bass Enhancement | Offset EQ + low-band MBC hint | Subharmonic helper PCM belum dipakai system output |
| Analog Warmth | Tonal EQ offset | Saturasi tape/tube hanya tersedia di helper PCM |
| Harmonic Generator | Presence EQ offset | Harmonic generation sample-level belum masuk system output |
| Punch Control | Mid-band MBC attack/release/ratio hint | Belum transient shaper PCM penuh |
| De-Esser | High-band MBC hint + EQ cut | Bukan detector/sidechain De-Esser khusus pada system output |
| Frequency Masking Assistant | Scan kurva, koreksi offset, clear/undo | Menganalisis kurva EQ aplikasi, bukan memisahkan instrumen audio live |

Dengan demikian panel dan pemetaan kontrol sudah terhubung, tetapi keenam modul belum setara dengan plugin DSP PCM penuh. `RealtimePcmProcessor` menerima `FloatArray`; tidak ada jalur buffer dari audio seluruh aplikasi lain yang memanggil helper ini.

## Batas platform Android

Aplikasi mencoba memasang efek pada `audioSessionId = 0` (global output mix). Android menyatakan insert effects pada global output mix melalui session 0 sudah deprecated. Keberhasilan attach dan pemrosesan seluruh audio aplikasi lain bergantung pada versi Android, OEM, driver dan kebijakan audio. Dokumentasi: https://developer.android.com/reference/android/media/audiofx/AudioEffect

DynamicsProcessing tersedia mulai API 28 dan menyediakan Pre-EQ, MBC, Post-EQ serta Limiter. Dokumentasi: https://developer.android.com/reference/android/media/audiofx/DynamicsProcessing

AGP 8.7 memerlukan Gradle 8.9. Workflow memakai Gradle 8.9. Dokumentasi: https://developer.android.com/build/releases/about-agp

## Status GitHub yang ditemukan

Repository `Stev303/RrProEQ` pada branch `main` memiliki workflow APK terakhir yang gagal pada commit `52360c90954d4f8ae6e30ad0a4ccc4473a6def38`. Log GitHub Actions menunjukkan error kompilasi di `MainActivity.kt`: pemakaian `EqBandState.frequencyHz`, padahal property model bernama `frequency`. Source Android-only pada ZIP ini menggunakan property `frequency`.

Perubahan paket ini belum dapat dipush ke repository karena koneksi GitHub yang tersedia menolak operasi tulis (HTTP 403). Repository saat ini juga masih berisi folder/workflow VST3; ZIP ini tidak.

## Peringatan keamanan lisensi

`TrialLicenseManager.kt` masih berisi secret HMAC simetris di source aplikasi, dan `RrProEQ-Admin-Keygen.html` memakai secret yang sama. Jika repository publik, siapa pun yang membaca source dapat menyalin secret dan membuat key aktivasi. Menghapus file keygen saja tidak menyelesaikan masalah karena secret tetap berada di aplikasi. Untuk rilis publik yang aman, desain lisensi perlu migrasi ke tanda tangan asimetris (private key hanya di admin, public key di aplikasi) atau validasi server. Perubahan itu belum dilakukan karena akan mengubah format dan validitas key aktivasi lama.

## Kesimpulan

Paket ini berisi integrasi source yang lebih lengkap, pemeriksaan struktur, dan unit tests. **Belum boleh disebut build lulus atau berjalan normal di semua HP** sampai GitHub Actions berhasil dan pengujian perangkat fisik selesai. Hasil CI yang harus lulus adalah `testDebugUnitTest` dan `assembleDebug`.
