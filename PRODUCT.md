# PRODUCT.md — PasLab

## Summary

**PasLab** is an offline-first native Android photo utility for Indonesian **pas foto** preparation and everyday image adjustments. No account, no cloud upload, no watermarks, and no ad clutter.

## Primary Mode

**Operate** — users open the app to finish a concrete task quickly and accurately:
1. **Ukuran (Resize & Crop):** Standard Indonesian pas foto presets (`2×3 cm`, `3×4 cm`, `4×6 cm` at 300 DPI), social presets (`1:1`, `4:5`), `Asli`, or custom pixel dimensions with optional aspect-ratio lock, plus pinch/pan framing and an optical head-and-shoulder guide overlay.
2. **Latar (Background Replacement):** On-device ML Kit Selfie Segmentation to replace backgrounds cleanly with standard **Merah Baku** (`#DB1514`), **Merah Gelap**, **Biru Baku** (`#0B63CE`), **Biru Cerah**, **Putih**, **Abu**, **Transparan**, or a custom hex/HSL color. Includes bilinear mask upscaling, feathering, confidence threshold, and halo defringing controls.
3. **File (Target File Size Optimizer):** Save as `JPG`, `WEBP`, or `PNG` using either **Target KB** mode (e.g., 100 KB, 200 KB, 300 KB, 500 KB, 1 MB, or custom KB required by CPNS/campus/visa portals) with binary-search quality + optional smart downscaling, or **Kualitas Manual** mode.

## Users & Context

Indonesian students, job seekers (CPNS/BUMN/private), travelers, and office admins working on phones or tablets under indoor ambient light, often needing exact red/blue backgrounds and strict KB limits offline.

## Language

Bahasa Indonesia for all visible UI copy, labels, errors, and accessibility descriptions.

## Explicit Constraints

- 100% on-device processing (ML Kit Selfie Segmentation + pure Kotlin imaging engine).
- Export writes the **exact optimized bytes** directly to `Pictures/PasLab` via `MediaStore` without re-encoding.
- Instant before/after hold-to-compare and one-tap share after saving.
