# DAM MUSIC PLAYER

Aplikasi pemutar musik Android berbasis **Kotlin** dan **Jetpack Compose (Material Design 3)** dengan dukungan audio kualitas tinggi, daftar putar kustom, Equalizer 5-band, dan LED Spectrum Analyzer.

## Fitur Utama

- **Dukungan Audio Hi-Res**: Memutar format `FLAC`, `WAV`, `ALAC`, `DSD`, `AAC`, `OGG`, dan `MP3` menggunakan **Jetpack Media3 ExoPlayer**.
- **Daftar Putar Kustom**: Buat, atur warna aksen & ikon, serta kelola lagu dalam daftar putar kustom (termasuk koleksi otomatis Hi-Res, Favorit, dan Terakhir Diputar).
- **LED Spectrum Analyzer**: Visualisasi spektrum LED hijau → kuning → oranye → merah dengan *peak hold* yang menyesuaikan preset Equalizer dan Bass Boost.
- **Equalizer & Bass Boost**: Preset akustik 5-band bawaan (`Hi-Fi Studio`, `Bass Master`, `Vocal Clarity`, `Electronic`, `Jazz & Akustik`, `Flat`) plus pengatur Deep Bass Boost.
- **Pemutar URL YouTube Resmi**: Tambahkan tautan `youtube.com`, `youtu.be`, atau `music.youtube.com` dengan pengambilan judul & channel otomatis serta pemutaran via pemutar resmi YouTube.
- **Tema Gelap & Terang**: Pilihan Mode Gelap, Mode Terang, atau otomatis mengikuti sistem perangkat.

## Build APK Otomatis (GitHub Actions)

Repositori ini dilengkapi workflow GitHub Actions di `.github/workflows/build-apk.yml` yang otomatis membangun file `.apk` setiap kali Anda melakukan:

1. **Push** ke branch `main` / `master`
2. **Push tag versi** (misalnya `v1.0.0`)
3. **Jalankan manual** lewat tab **Actions → Build APK - DAM MUSIC PLAYER → Run workflow**

### Mengunduh File APK

- **Tab Releases**: Setiap push ke `main`/`master` akan memperbarui rilis `latest` lengkap dengan file `DAM-MUSIC-PLAYER-debug.apk` di bagian **Assets** (dan setiap tag `v*` membuat rilis versi baru).
- **Tab Actions**: Buka workflow run terbaru → bagian **Artifacts** → unduh `DAM-MUSIC-PLAYER-APK`.

### Release APK Bertanda Tangan (Opsional)

Secara default workflow membangun `DAM-MUSIC-PLAYER-debug.apk` yang siap dipasang tanpa konfigurasi tambahan. Jika ingin menghasilkan `DAM-MUSIC-PLAYER-release.apk`, tambahkan tiga **Repository Secrets** di **Settings → Secrets and variables → Actions**:

- `RELEASE_KEYSTORE_BASE64`: Isi file upload keystore `.jks` dalam format Base64.
- `STORE_PASSWORD`: Password keystore.
- `KEY_PASSWORD`: Password key alias `upload`.

## Tim Pengembang

Dibangun oleh **BANI ADAM** ([github.com/baniadam-dev](https://github.com/baniadam-dev)) bersama **Asisten AI Gemini**.
