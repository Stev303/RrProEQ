# Notifikasi pengumuman RrProEQ

RrProEQ menerima pengumuman Firebase Cloud Messaging (FCM) pada topik `rrproeq-all-users`. Firebase Console dapat mengirim pesan ke semua instalasi yang berlangganan topik itu; tidak perlu backend Cloud Run atau mengubah kode untuk setiap pengumuman.

## Konfigurasi satu kali

1. Buat project Firebase dan tambahkan aplikasi Android dengan package name `com.rr.proeq`.
2. Simpan `google-services.json` di folder `app/`. Gradle mengambil nilai konfigurasi klien dari file tersebut saat build.
3. Build dan rilis RrProEQ satu kali. APK ini yang membuat perangkat berlangganan ke topik pengumuman.
4. Di Firebase Console, buka **Messaging**, buat kampanye notifikasi, pilih target topik `rrproeq-all-users`, lalu kirim.

Nilai Firebase tersebut adalah konfigurasi klien aplikasi; jangan menaruh service-account JSON atau kredensial Admin SDK di APK. Penerimaan push memerlukan Android dengan Google Play services. Pada Android 13 ke atas, pengguna harus mengizinkan notifikasi.

Jika konfigurasi Firebase belum tersedia saat build, fitur push otomatis tidak aktif. Build aplikasi lain tetap dapat berjalan.
