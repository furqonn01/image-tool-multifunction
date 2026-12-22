# DESIGN.md — PasLab

Derived from `impeccable` (`reference/craft-floor.md`, `reference/operate.md`, `reference/android.md`) for an **Operate-mode** native Android darkroom/print-lab utility.

## Visual World

Physical reference: **analog darkroom print trimmer & baryta proof bench**. The canvas recedes to neutral matte graphite (Dark Studio) or warm baryta paper (Light Print-Lab) so portrait skin tones and Merah/Biru background replacements are judged accurately without surrounding color cast.

## Color Roles (Material 3)

### Dark Studio (Default Dark)
| Role | Hex | Usage |
|---|---|---|
| `background` / `surface` | `#101113` | App chrome, sheets |
| `surfaceContainerLowest` | `#0B0C0E` | Photo canvas well |
| `surfaceContainerLow` | `#16181C` | Inspector container / navigation bar |
| `surfaceContainer` | `#1D2026` | Subtle elevated control surface |
| `surfaceContainerHigh` | `#252931` | Active chips / pressed state |
| `primary` | `#F2F0EA` | Primary CTA & selected emphasis (warm paper) |
| `onPrimary` | `#141619` | Text/icon on primary |
| `secondary` | `#D4953B` | Darkroom amber accent (optical guides, active ticks) |
| `tertiary` | `#2EA86B` | Signal emerald (target KB met) |
| `outline` / `outlineVariant` | `#3A404B` / `#282D35` | Single-hairline borders |
| `onSurface` / `onSurfaceVariant` | `#ECEAE3` / `#A7ACB5` | Primary / secondary text |
| `error` | `#E56B6F` | Validation & unreachable target KB recovery |

### Light Print-Lab (Default Light)
| Role | Hex | Usage |
|---|---|---|
| `background` / `surface` | `#F4F3EF` | App chrome, sheets |
| `surfaceContainerLowest` | `#E9E7E1` | Photo canvas well |
| `surfaceContainerLow` | `#FFFFFF` | Inspector container / navigation bar |
| `surfaceContainer` | `#EFECE5` | Subtle control surface |
| `surfaceContainerHigh` | `#E4E0D8` | Active chips / pressed state |
| `primary` | `#16181B` | Primary CTA & selected emphasis (ink) |
| `onPrimary` | `#F6F5F0` | Text/icon on primary |
| `secondary` | `#9E6312` | Ochre accent |
| `tertiary` | `#1B7A4B` | Signal emerald (target KB met) |
| `outline` / `outlineVariant` | `#C7C2B8` / `#DDD9D0` | Single-hairline borders |
| `onSurface` / `onSurfaceVariant` | `#17191C` / `#585D66` | Primary / secondary text |
| `error` | `#B3261E` | Validation & unreachable target KB recovery |

## Typography

- **UI Family:** Self-hosted `Plus Jakarta Sans` (Regular 400, Medium 500, Bold 700) mapped onto Material 3 `Typography` roles in `sp`.
- **Telemetry / Data Family:** Self-hosted `JetBrains Mono` (Regular 400, Medium 500, Bold 700) with `fontFeatureSettings = "tnum"` strictly for pixel dimensions, cm@300DPI, hex codes, KB/MB sizes, and JPEG quality `Q`. Never used as decorative chrome.

## Geometry, Rhythm & Elevation

- Single elevation declaration: hairline `1.dp` `outlineVariant` divider **or** tonal surface step — never heavy blurred drop shadows or nested cards.
- Radii: `8.dp` small controls/swatches, `12.dp` panels/fields, `16.dp` sheets.
- Minimum touch target: **48×48 dp** on every interactive control (chips, swatch tiles, slider hit area, icon buttons) with ≥ 8 dp separation.
- Edge-to-edge on API 35+: `enableEdgeToEdge()`, `Scaffold` `innerPadding`, `imePadding()` on numeric/hex input panels, dynamic `SystemBarStyle` synced with active light/dark scheme.
- Adaptive layout: `NavigationBar` + bottom inspector panel on compact width (`< 600.dp`); side-by-side canvas + inspector + trailing `NavigationRail` on medium/expanded widths (`>= 600.dp`).

## Anti-AI-Slop Rules

- No emojis or Unicode pictograms standing in for icons — use Material Vector Icons consistently.
- No gradient text, neon glows, decorative glassmorphism, or one-sided accent stripes on rounded boxes.
- No hero-metric card grids, section numbering (`01/02/03`), or eyebrow/kicker labels above headings.
- No blocking modal popups for normal editing controls — everything stays inline in the docked inspector.
- Crisp darkroom optical crop-frame mark as app icon and empty-state viewfinder; no doodle illustrations.
