# Klik Foto CamRec

Aplikasi Android sederhana untuk mengambil foto lewat jendela mengambang (floating overlay) di atas aplikasi lain.

## Fitur

- **1-klik start**: Buka app → izinkan overlay & kamera → service langsung jalan dan foto otomatis diambil.
- **Floating control**: Bar kompak melayang di bagian bawah layar (bisa digeser dengan drag).
  - `📸` Ambil foto
  - `🔄` Ganti kamera depan/belakang
  - `✕` Hentikan service
- **Penyimpanan**: Foto tersimpan ke `Pictures/KlikFotoCamRec/` dan langsung muncul di galeri.
- **Foreground service**: Notifikasi minimal (tanpa suara, tanpa icon status bar) sesuai syarat Android.

## Requirements

- Android 5.0+ (minSdk 21), compileSdk 34
- Izin yang diminta:
  - `CAMERA`
  - `SYSTEM_ALERT_WINDOW` (tampil di atas aplikasi lain)
  - `FOREGROUND_SERVICE_CAMERA`
  - `POST_NOTIFICATIONS` (Android 13+)
  - `READ/WRITE_EXTERNAL_STORAGE` (Android ≤ 9)

## Build

```bash
gradlew assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`

## Struktur

- `MainActivity.java` — permission flow (overlay, kamera, notifikasi) lalu start service.
- `FloatingCameraService.java` — overlay window + capture foto via `Camera` API + `SurfaceTexture`, simpan ke `MediaStore`.
- `res/drawable/ic_launcher.xml` — icon vector aplikasi.

## Catatan

- Foto diambil tanpa preview (headless capture via `SurfaceTexture`).
- Di Android 10+ penyimpanan memakai scoped storage (`MediaStore` + `RELATIVE_PATH`), tidak perlu izin storage.
