# AGENTS.md — PasLab Android Studio Guidelines

Project: **PasLab** (`id.paslab.editor`) — offline-first, hardened native Android image utility built with Kotlin, Jetpack Compose, and Material 3.

## Installed Supporting Skills

Always consult the matching project skill in `.agents/skills/` before changing UI, state, layout, performance, or security code:

- **`.agents/skills/impeccable/`** (`pbakaus/impeccable`) — Anti-AI-slop visual craft, Operate-mode precision, and native Android conformance (`reference/craft-floor.md`, `reference/operate.md`, `reference/android.md`).
- **`.agents/skills/edge-to-edge/`** (`android/skills`) — Edge-to-edge system bar handling, `Scaffold` inset propagation, `adjustResize`, and IME insets on API 35+.
- **`.agents/skills/jetpack-compose-performance/`** (`android/skills`) — Recomposition control, stability (`@Immutable`), deferred state reads, and bitmap/background work off the main thread.
- **`.agents/skills/android-intent-security/`** (`android/skills`) — Safe Intent creation/handling, `ClipData` URI grants, and component exposure hygiene.
- **`.agents/skills/android-permissions-security/`** (`android/skills`) — Least-privilege permissions, zero-permission Photo Picker & scoped storage, and FileProvider scoping.
- **`.agents/skills/compose-component-design/`** (`chrisbanes/skills`) — Caller-placeable `modifier: Modifier = Modifier` parameters and clean slot/state APIs.
- **`.agents/skills/compose-state-and-effects/`** (`chrisbanes/skills`) — Unidirectional state hoisting, lifecycle-aware `collectAsStateWithLifecycle()`, and disciplined coroutine/effect ownership.

## Core Documents

- Read [PRODUCT.md](PRODUCT.md) for product purpose, audience, mode, and scope.
- Read [DESIGN.md](DESIGN.md) for Material 3 color roles, typography scale, spacing/touch rules, and anti-AI-slop constraints.
- Read [SECURITY.md](SECURITY.md) for threat model, stripped permissions, anti-tapjacking, and input/cache hardening rules.

## Verification

- `./gradlew testDebugUnitTest`
- `./gradlew assembleDebug`
- `./gradlew lintDebug`
