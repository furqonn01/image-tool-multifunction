# PasLab

Aplikasi Android native (Kotlin + Jetpack Compose + Material 3) yang bekerja **100% offline** untuk kebutuhan edit pas foto dan gambar sehari-hari tanpa akun, tanpa iklan, dan tanpa watermark.

## Fitur Utama

- **Ukuran & Rasio (Resize / Crop)**
  - Preset pas foto standar Indonesia @ 300 DPI: `2×3 cm` (`236×354 px`), `3×4 cm` (`354×472 px`), `4×6 cm` (`472×709 px`).
  - Preset umum `1:1`, `4:5`, `Asli`, dan `Kustom` (lebar/tinggi piksel dengan kunci rasio aspek).
  - Gestur *pinch-zoom* dan geser langsung di kanvas dengan panduan proporsi kepala & bahu (`Panduan`).
- **Ganti Latar Belakang (On-Device)**
  - Segmentasi potret langsung di perangkat dengan **Google ML Kit Selfie Segmentation** (masker di-*cache* per foto sehingga ubah warna/slider tetap instan).
  - Preset warna baku: **Merah Baku** (`#DB1514`), **Merah Gelap**, **Biru Baku** (`#0B63CE`), **Biru Cerah**, **Putih**, **Abu**, **Transparan** (PNG/WEBP), dan **Warna Kustom** (Hex & Hue/Kecerahan).
  - Penyempurnaan tepi: **Haluskan Tepi** (*separable box blur*), **Ketajaman Masker** (*smoothstep remap*), dan **Redam Bias Warna** (*halo defringing*).
  - Tahan tombol **Bandingkan** untuk melihat perbandingan sebelum/sesudah secara langsung.
- **Atur Ukuran File (Target KB Presisi)**
  - Format `JPG`, `WEBP`, dan `PNG`.
  - Mode **Target KB** (`100 KB`, `200 KB`, `300 KB`, `500 KB`, `1 MB`, atau kustom) dengan pencarian biner kualitas + opsi perkecil resolusi otomatis agar foto tetap tajam.
  - Mode **Kualitas Manual** (`10% – 100%`) dengan pengukur *PrecisionRulerSlider* (*tabular monospace*).
  - Penyimpanan **exact bytes** langsung ke `Pictures/PasLab` lewat `MediaStore` tanpa *re-encode* ulang, lengkap dengan tombol **Bagikan** di *snackbar*.

## Prinsip Desain Anti-AI-Slop

Lihat [DESIGN.md](DESIGN.md) dan [PRODUCT.md](PRODUCT.md).
- Tema netral *Dark Studio* (grafit matte) & *Light Print-Lab* (kertas baryta) agar warna kulit dan latar merah/biru tidak terdistorsi.
- Tipografi *self-hosted* **Plus Jakarta Sans** + **JetBrains Mono** (`tnum` hanya untuk telemetri piksel, DPI, hex, dan KB).
- Zero emoji sebagai ikon, zero gradien dekoratif, zero kartu bersarang, target sentuh minimal `48×48 dp`.
- Adaptif: `NavigationBar` + panel inspektor bawah di ponsel (`< 600 dp`), dan *split view* + `NavigationRail` samping di tablet/lanskap (`≥ 600 dp`).

## Skill GitHub yang Terpasang

Disimpan di `.agents/skills/` (dan terdaftar di Antigravity):
- [`impeccable`](https://github.com/pbakaus/impeccable) — Standar desain anti-AI-slop, mode *Operate*, dan referensi native Android.
- [`edge-to-edge`](https://github.com/android/skills) — Panduan resmi Android untuk *edge-to-edge*, *window insets*, dan IME pada API 35+.
- [`jetpack-compose-performance`](https://github.com/android/skills) — Optimasi recomposition, stabilitas state, dan pemrosesan gambar di luar *main thread*.
- [`compose-component-design`](https://github.com/chrisbanes/skills) — Pola API komponen Compose (*modifier placement* & *slot API*).
- [`compose-state-and-effects`](https://github.com/chrisbanes/skills) — *State hoisting*, `collectAsStateWithLifecycle`, dan manajemen coroutine.

## Build & Pengujian

Prasyarat: JDK 17+ dan Android SDK (API 35).

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Hasil APK debug berada di `app/build/outputs/apk/debug/app-debug.apk`.
