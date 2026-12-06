# Native foundation qualification — 2026-12-06

Scope: first development candidate on the authorized GoreeCloud Linux development machine. Synthetic fixtures, no personal files; source-level and local debug qualification only.

| Check | Result |
|---|---|
| Rust 1.85.0 cargo test --locked --offline | 4 passed; no dependency fetch |
| cargo fmt --all -- --check | Passed |
| CMake 3.28.3 / Qt 6.12.0 / Ninja x86_64 | Linux build passed |
| CTest native_preview | Passed: selected local file, network URI rejection, final symlink rejection, directory rejection, unchanged fixture |
| CTest qml_smoke | Passed: offscreen software startup |
| Android Gradle 9.4.1, JDK 21, SDK 37.1, AGP 9.2.0 | Offline :app:testDebugUnitTest :app:assembleDebug passed |
| Android JVM tests | 3 passed, zero failures/errors/skips |
| Debug APK | Built locally, SHA-256 82a20b7aa0ca6ab7c9456ad5673fd7029648120f688191f3f68baa06d9946757; not published, production signed or installed |
| Android merged manifest | No INTERNET or broad storage permission; AndroidX app-specific dynamic receiver permission present |

GC UI pinned to 2c5642c197c84f63c8143888e822f8d67a5f950f; original MIT license retained. Android uses the actual source theme, not a released SDK. Linux uses semantic token JSON. Real visual, TalkBack, keyboard workflow and platform integration qualification remain open.

Warnings: Qt's optional QmlAssetDownloaderPrivate dependency reported missing Qt6TaskTree during configure; selected app built and startup passed, no blanket Qt environment acceptance. AGP 9.2.0 reports SDK 37.1 beyond its tested 37.0 level; dependency compatibility review remains open. Android debug symbol stripping could not strip libandroidx.graphics.path.so; package built, release packaging audit remains open. The locally installed ctest shim failed due to Python module resolution; /usr/bin/ctest passed. No system tooling changed.

## Remaining gates

Android NDK/JNI/Rust shared core (installed Rust targets are Linux/wasm only), document renderers, worker isolation, actual device/file-picker tests, real Linux desktop visual review, accessibility, resource limits and performance, dependency/SBOM and release qualification. Linux and Android workflows differ (next-match vs first-match search); no complete cross-platform parity asserted. The current CI workflow covers Rust only. Exact source and PR checks should be linked by GitHub history; no merge or official release claim.

## Alpha.2 follow-up
This file records the Alpha.1 baseline. See [PDF-PREVIEW.md](PDF-PREVIEW.md) for Alpha.2 source and qualification evidence, including physical Android rendering and Linux offscreen PDF UI checks.

## Alpha.3 follow-up
See [Alpha.3 isolation and qualification](ALPHA3-ISOLATION.md) for the newest local tests, physical-device upgrade and limitations.

## Alpha.4 follow-up
See [Alpha.4 Android isolation and qualification](ALPHA4-ANDROID-ISOLATION.md) for current local and physical verification.

## Alpha.5 follow-up
See [Alpha.5 renderer resilience and qualification](ALPHA5-RENDERER-RESILIENCE.md) for current verification.

## Alpha.6 follow-up
See [Alpha.6 page navigation qualification](ALPHA6-PAGE-NAVIGATION.md) for current local and physical evidence.

## Alpha.7 follow-up
See [Alpha.7 reading modes](ALPHA7-READING-MODES.md) for current qualification.

## Alpha.8 follow-up
See [Alpha.8 scroll reading qualification](ALPHA8-SCROLL-READING.md) for current evidence.

## Alpha.9 follow-up
See [Alpha.9 continuous reading qualification](ALPHA9-CONTINUOUS-READING.md) for current evidence.

## Alpha.10 follow-up
See [Alpha.10 sharp rendering qualification](ALPHA10-SHARP-RENDERING.md) for current evidence.
