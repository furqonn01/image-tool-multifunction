# SECURITY.md — PasLab Security Architecture

PasLab dirancang dengan prinsip **zero-trust, offline-first, dan least-privilege** agar aman bagi data pribadi pengguna (khususnya pas foto & dokumen identitas) serta tidak membuka celah keamanan ke perangkat Android.

## 1. Least-Privilege Scoped Permissions & Zero Network Access

Pada `AndroidManifest.xml` hasil penggabungan (*merged manifest*), PasLab **tidak meminta izin jaringan maupun izin tulis/akses penuh penyimpanan**:
- `INTERNET` dan `ACCESS_NETWORK_STATE` yang secara transitif dibawa oleh runtime ML Kit **dihapus paksa** dengan `tools:node="remove"`.
- Tidak menggunakan `WRITE_EXTERNAL_STORAGE` maupun `MANAGE_EXTERNAL_STORAGE`:
  - Penyimpanan Android 10+ (API 29+) memakai scoped `MediaStore` (`Pictures/PasLab`) tanpa izin.
  - Penyimpanan Android 8–9 (API 26–28) memakai **Storage Access Framework** (`ActivityResultContracts.CreateDocument`) tanpa izin tulis.
- Izin runtime minimal & *version-scoped* (dikelola di [PermissionPolicy.kt](app/src/main/java/id/paslab/editor/security/PermissionPolicy.kt)) agar menu **Pengaturan Aplikasi → Izin** tampil jelas dan kompatibel di berbagai OEM Android:
  - `CAMERA` — diminta saat pengguna menekan tombol **Kamera**.
  - `READ_MEDIA_IMAGES` + `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+ / API 34+) — mendukung izin penuh maupun akses foto sebagian (*selected photos*).
  - `READ_MEDIA_IMAGES` (Android 13 / API 33).
  - `READ_EXTERNAL_STORAGE` dengan `maxSdkVersion="32"` (Android 8–12 / API 26–32).
  - Jika izin ditolak, aplikasi menyediakan tombol **Pengaturan** langsung di *snackbar* serta tetap mendukung fallback pemilih sistem (`PickVisualMedia` / `OpenDocument`).

## 2. Perlindungan Backup, Jaringan & Log

- `android:allowBackup="false"` dengan `backup_rules.xml` dan `data_extraction_rules.xml` yang mengecualikan seluruh domain dari *cloud backup* dan transfer perangkat.
- `android:usesCleartextTraffic="false"` dengan `network_security_config.xml` (tanpa *cleartext* dan hanya mempercayai sertifikat sistem).
- Aturan ProGuard/R8 release menghapus panggilan `Log.v`, `Log.d`, dan `Log.i` agar tidak ada metadata file bocor ke `logcat`.

## 3. Anti-Tapjacking & Safe Intent Handling

- `window.decorView.filterTouchesWhenObscured = true` menolak ketukan yang tertutup overlay aplikasi lain (mencegah pembajakan tombol *Simpan* / *Bagikan*).
- `FileProvider` diset `android:exported="false"`, `android:grantUriPermissions="true"`, dan dibatasi hanya ke subdirektori `cache/camera` dan `cache/exports` ([file_paths.xml](app/src/main/res/xml/file_paths.xml)).
- Kontrak kamera khusus (`TakePictureWithUriGrantContract`) menyertakan `ClipData` dan memberi izin URI sementara read/write secara eksplisit hanya kepada aplikasi kamera yang menangani intent tersebut.
- Intent *Share* (`ACTION_SEND`) hanya memberikan `FLAG_GRANT_READ_URI_PERMISSION` disertai `ClipData.newRawUri(...)`, dan dibungkus `try/catch (ActivityNotFoundException)`.
- Hanya `MainActivity` (`MAIN`/`LAUNCHER`) yang diekspor; tidak ada `Service`, `Receiver`, atau `ContentProvider` buatan sendiri yang terekspos ke aplikasi lain.

## 4. Validasi Input, Decoding Aman & Kebersihan Cache

Dikelola terpusat di [SecurityGuardrails.kt](app/src/main/java/id/paslab/editor/security/SecurityGuardrails.kt) dan diuji di [SecurityGuardrailsTest.kt](app/src/test/java/id/paslab/editor/security/SecurityGuardrailsTest.kt) serta [PermissionPolicyTest.kt](app/src/test/java/id/paslab/editor/security/PermissionPolicyTest.kt):
- **Skema URI ketat:** Hanya mengizinkan skema `content://`; menolak `file://`, `http://`, `https://`, `javascript:`, dan `null`.
- **Single-pass bounded stream copy:** Gambar disalin **satu kali** ke file sementara privat (`cache/inbox/`) dengan batas keras `50 MB`, lalu langsung dihapus pada blok `finally` (kompatibel dengan penyedia URI satu kali baca dan `HEIC`/`AVIF` via `ImageDecoder` *software allocator*).
- **Proteksi Decompression Bomb / OOM:** Memeriksa `inJustDecodeBounds` / `ImageDecoder.OnHeaderDecodedListener` sebelum alokasi memori penuh (maksimum `20.000 px` per sisi, `150 MP` total piksel, `50 MB` ukuran file).
- **Anti Path Traversal:** Semua segmen nama file disanitasi ke `[a-z0-9_]` dan setiap path dicek berada di dalam direktori induk kanonik (`isPathContainedInDir`).
- **Pembersihan metadata EXIF/GPS:** Hasil ekspor dikodekan ulang dari buffer piksel murni (`ARGB_8888`) sehingga koordinat GPS dan metadata kamera asli tidak ikut tersimpan atau dibagikan.
- **Higienitas cache sementara:** File tangkapan kamera langsung dihapus setelah foto dimuat, dibatalkan, atau ditutup; file `inbox/` dan ekspor sementara dibersihkan saat lebih dari 30 menit.
