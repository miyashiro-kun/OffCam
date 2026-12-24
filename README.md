# ScreenOff Camera

Aplikasi Android (Kotlin + CameraX) yang merekam video dan suara saat layar mati atau terkunci.

## Fitur
- Ketuk ikon: muncul popup pilihan rekam (kamera belakang/depan), tanpa halaman aplikasi
- Stabilizer otomatis: OIS jika tersedia, jika tidak EIS; statusnya tampil di notifikasi
- Rekaman berjalan di foreground service, maksimal 4 jam per sesi
- Notifikasi "Sedang merekam" dengan tombol Stop, juga di lockscreen
- Hasil disimpan di `Movies/ScreenOffCamera`

## Cara pakai
1. Ketuk ikon, pilih kamera, izinkan kamera, mikrofon, dan notifikasi. Popup menutup sendiri.
2. Matikan layar.
3. Hentikan lewat notifikasi, atau ketuk ikon lalu **Stop**.

Rekaman harus dimulai dari popup aplikasi, karena Android membatasi akses kamera dari background.

## Build APK
Push ke GitHub, buka tab **Actions** > **Build APK** > pilih run > unduh artifact
`ScreenOffCamera-debug`. Workflow tidak membuat GitHub Release.

Build lokal (butuh JDK 17, Android SDK 35, Gradle 8.9): `gradle assembleDebug`

## Catatan
- Butuh Android 10 ke atas.
- Di sebagian HP (mis. Xiaomi, Oppo, Vivo) nonaktifkan optimasi baterai untuk aplikasi ini.
- Indikator kamera/mikrofon bawaan Android tetap tampil. Aplikasi ini tidak dirancang
  untuk perekaman tersembunyi. Rekam orang lain hanya dengan izin mereka.
