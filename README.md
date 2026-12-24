# ScreenOff Camera

Aplikasi Android (Kotlin + CameraX) yang merekam video dan suara saat layar mati atau terkunci.

## Fitur
- Pilih kamera depan atau belakang
- Rekaman berjalan di foreground service, maksimal 4 jam per sesi
- Notifikasi "Sedang merekam" dengan tombol Stop, juga di lockscreen
- Hasil disimpan di `Movies/ScreenOffCamera`

## Cara pakai
1. Buka aplikasi, tekan **Mulai rekam**, izinkan kamera, mikrofon, dan notifikasi.
2. Matikan layar.
3. Hentikan lewat notifikasi atau aplikasi.

Rekaman harus dimulai dari dalam aplikasi, karena Android membatasi akses kamera dari background.

## Build APK
Push ke GitHub, buka tab **Actions** > **Build APK** > pilih run > unduh artifact
`ScreenOffCamera-debug`. Workflow tidak membuat GitHub Release.

Build lokal (butuh JDK 17, Android SDK 35, Gradle 8.9): `gradle assembleDebug`

## Catatan
- Butuh Android 10 ke atas.
- Di sebagian HP (mis. Xiaomi, Oppo, Vivo) nonaktifkan optimasi baterai untuk aplikasi ini.
- Indikator kamera/mikrofon bawaan Android tetap tampil. Aplikasi ini tidak dirancang
  untuk perekaman tersembunyi. Rekam orang lain hanya dengan izin mereka.
