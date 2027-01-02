# Pengumuman di dalam aplikasi RrProEQ

RrProEQ memakai Firebase In-App Messaging agar pengumuman tampil di dalam aplikasi saat pengguna sedang membuka RrProEQ. Pesan tidak dikirim sebagai notifikasi di baki Android. Firebase Console mengelola kampanye; tidak perlu backend Cloud Run atau build baru untuk setiap pengumuman.

## Konfigurasi satu kali

1. Buat project Firebase dan tambahkan aplikasi Android dengan package name `com.rr.proeq`.
2. Simpan `google-services.json` di folder `app/`. Gradle mengambil nilai konfigurasi klien dari file tersebut saat build.
3. Build dan rilis RrProEQ satu kali agar perangkat memperoleh Firebase Analytics dan In-App Messaging SDK.
4. Di Firebase Console, buka **Messaging → Create campaign → Firebase In-App messages**.
5. Isi judul dan isi pesan. Pada **Target**, pilih aplikasi Android RrProEQ dan audiens semua pengguna. Atur pemicu **app open** agar pesan tampil ketika aplikasi dibuka. Tinjau tampilan, lalu publikasikan kampanye.

Nilai Firebase tersebut adalah konfigurasi klien aplikasi; jangan menaruh service-account JSON atau kredensial Admin SDK di APK. Pesan tampil saat aplikasi terbuka, tidak saat aplikasi tertutup atau berjalan di latar belakang.

Jika konfigurasi Firebase belum tersedia saat build, pesan dalam aplikasi tidak aktif. Build aplikasi lain tetap dapat berjalan.
