# Native foundation — development candidate
The first increment implements a local, read-only UTF-8 text preview, not a universal document reader. Linux uses Qt Quick 6.12.0 and Rust's bounded UTF-8 validator via C ABI. Android uses Kotlin/Compose and the pinned GC UI Material 3 Expressive source adapter; a temporary bounded Kotlin decoder mirrors the Rust contract until an Android NDK/JNI target is independently built. Linux uses canonical GC UI semantic colors from the same pinned source; native shape/control and visual acceptance remain pending. Neutral Linux and Iris Android are provisional, not approved product identity.
Both apps use explicit user-selected documents, max 2 MiB, reject control bytes except whitespace, invalid UTF-8 and PDF magic, do not write or persist content, and support exact text search (Linux next/wrap; Android first-match highlighting). Markdown is literal source, not formatted. Binary recognition is intentionally limited: valid UTF-8 with no rejected bytes may be displayed as text. Linux direct file symlinks and nonregular files are rejected; parent traversal and concurrent local mutations are not a hostile-tree security boundary. Linux read is bounded but synchronous; Android reads in an IO coroutine, provider latency may be unbounded; renderer isolation and robust cancellation are later gates. Android does not request broad storage, INTERNET, or persistence permissions. No telemetry, accounts, sync, parser engines, annotations, OCR, PDF support, App Store admission or releases claimed. No launch-from-file-manager or tablet acceptance yet.
## Build
Clone with --recurse-submodules. Rust 1.85+, Cargo.lock and no external Rust dependencies. Linux requires Qt 6.12.0 and CMake 3.21+:
```
cargo test --locked --offline
cmake -S apps/linux -B build/linux -G Ninja -DCMAKE_PREFIX_PATH=/path/to/Qt/6.12.0/gcc_64
cmake --build build/linux
ctest --test-dir build/linux --output-on-failure
```
Android requires JDK 17+ (qualified Gradle runtime separately), Gradle 9.4.1, SDK 37.1, AGP 9.2.0. From apps/android: gradle :app:testDebugUnitTest :app:assembleDebug. Debug APK only; no release signature. Do not treat offscreen startup, JVM tests or build success as real-device visual or accessibility acceptance.
## Provenance
GC UI source pinned as submodule at 2c5642c197c84f63c8143888e822f8d67a5f950f, original MIT license retained in submodule. Not a published native SDK or blanket acceptance. Qt/Android/Gradle runtime dependencies require exact redistribution audit, SBOM and notices before release. No third-party renderer imported. Original Viewer code GPL-3.0-or-later.

## Alpha.2 follow-up
The Alpha.1 scope above is historical. See [PDF-PREVIEW.md](PDF-PREVIEW.md) for trusted PDF rendering, platform differences, updated evidence and remaining gates.
