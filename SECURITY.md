# SECURITY.md — PasLab Security Architecture

PasLab dirancang dengan prinsip **zero-trust, offline-first, dan least-privilege** agar aman bagi data pribadi pengguna (khususnya pas foto & dokumen identitas) serta tidak membuka celah keamanan ke perangkat Android.

## 1. Zero Dangerous & Zero Network Permissions

Pada `AndroidManifest.xml` hasil penggabungan (*merged manifest*), PasLab **tidak meminta izin jaringan maupun izin penyimpanan/kamera berbahaya**:
- `INTERNET` dan `ACCESS_NETWORK_STATE` yang secara transitif dibawa oleh runtime ML Kit **dihapus paksa** dengan `tools:node="remove"`.
- Tidak menggunakan `READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, maupun `CAMERA`:
  - Pemilihan foto memakai **Android Photo Picker** (`ActivityResultContracts.PickVisualMedia`) tanpa izin.
  - Pengambilan foto mendelegasikan ke aplikasi kamera sistem (`ActivityResultContracts.TakePicture`) via URI `FileProvider` terbatas.
  - Penyimpanan Android 10+ (API 29+) memakai scoped `MediaStore` (`Pictures/PasLab`) tanpa izin.
  - Penyimpanan Android 8–9 (API 26–28) memakai **Storage Access Framework** (`ActivityResultContracts.CreateDocument`) tanpa izin `WRITE_EXTERNAL_STORAGE`.

## 2. Perlindungan Backup, Jaringan & Log

- `android:allowBackup="false"` dengan `backup_rules.xml` dan `data_extraction_rules.xml` yang mengecualikan seluruh domain dari *cloud backup* dan transfer perangkat.
- `android:usesCleartextTraffic="false"` dengan `network_security_config.xml` (tanpa *cleartext* dan hanya mempercayai sertifikat sistem).
- Aturan ProGuard/R8 release menghapus panggilan `Log.v`, `Log.d`, dan `Log.i` agar tidak ada metadata file bocor ke `logcat`.

## 3. Anti-Tapjacking & Safe Intent Handling

- `window.decorView.filterTouchesWhenObscured = true` menolak ketukan yang tertutup overlay aplikasi lain (mencegah pembajakan tombol *Simpan* / *Bagikan*).
- `FileProvider` diset `android:exported="false"`, `android:grantUriPermissions="true"`, dan dibatasi hanya ke subdirektori `cache/camera/` dan `cache/exports/` ([file_paths.xml](app/src/main/res/xml/file_paths.xml)).
- Intent *Share* (`ACTION_SEND`) hanya memberikan `FLAG_GRANT_READ_URI_PERMISSION` disertai `ClipData.newRawUri(...)`, dan dibungkus `try/catch (ActivityNotFoundException)`.
- Hanya `MainActivity` (`MAIN`/`LAUNCHER`) yang diekspor; tidak ada `Service`, `Receiver`, atau `ContentProvider` buatan sendiri yang terekspos ke aplikasi lain.

## 4. Validasi Input & Kebersihan Cache

Dikelola terpusat di [SecurityGuardrails.kt](app/src/main/java/id/paslab/editor/security/SecurityGuardrails.kt) dan diuji di [SecurityGuardrailsTest.kt](app/src/test/java/id/paslab/editor/security/SecurityGuardrailsTest.kt):
- **Skema URI ketat:** Hanya mengizinkan skema `content://`; menolak `file://`, `http://`, `https://`, `javascript:`, dan `null`.
- **Proteksi Decompression Bomb / OOM:** Memeriksa `inJustDecodeBounds` sebelum alokasi memori penuh (maksimum `20.000 px` per sisi, `150 MP` total piksel, `50 MB` ukuran file).
- **Anti Path Traversal:** Semua segmen nama file disanitasi ke `[a-z0-9_]` dan setiap path dicek berada di dalam direktori induk kanonik (`isPathContainedInDir`).
- **Pembersihan metadata EXIF/GPS:** Hasil ekspor dikodekan ulang dari buffer piksel murni sehingga koordinat GPS dan metadata kamera asli tidak ikut tersimpan atau dibagikan.
- **Higienitas cache sementara:** File tangkapan kamera langsung dihapus setelah foto dimuat, dibatalkan, atau ditutup; file ekspor sementara dibatasi & dibersihkan saat lebih dari 30 menit.
