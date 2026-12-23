# Native GoreeMark integration — development candidate

| Document control | Value |
| --- | --- |
| Status | Development candidate; not released |
| Internal document revision | rev.4 |
| External document version | 0.1.0 (draft) |
| Last edited | 2026-12-23T19:08:50+00:00 |

Founder direction, 2026-12-14: GoreeMark should be viewable natively throughout GoreeCloud. The canonical engine and native components are owned by GoreeCloud/goreemark, not forked into each consumer. Viewer is the first Linux and Android consumer; Drive, Work, UCLI Documentor, OpenCloud file workflows and OS integrations require separate adoption and verification. No document conversion is required for the native Linux embedding.

## Build

Optional development integration. Linux and Android share one pin, the `rev` in `engines/goreemark/Cargo.toml` (now 0.1.0-dev.41). CMake refuses any other revision. Use a clean independently verified checkout of that exact public source, with Rust 1.99.1 and its locked registry dependencies already available offline. Build the existing Viewer recursive submodules, Qt Quick 6.12.0 with Qt SVG, and Rust foundation as documented.

```sh
cmake -S apps/linux -B /absolute/private/viewer-build \
  -DCMAKE_PREFIX_PATH=/absolute/Qt/6.12.0/gcc_64 \
  -DGOREEMARK_SOURCE=/absolute/verified/goreemark-checkout
cmake --build /absolute/private/viewer-build
ctest --test-dir /absolute/private/viewer-build --output-on-failure
```

Optional GOREEMARK_TARGET chooses a trusted private Cargo target directory. CMake checks source revision and cleanliness at configure time; keep both source and built engine paths immutable and trusted through build/run. The development app compiles the exact external controller and QML resources directly and starts its built Rust engine, not a separately installed browser or renderer. No automatic network fetch. No source duplication or package redistribution. Apache-2.0 GoreeMark components retain their license; Viewer remains GPL-3.0-or-later. Distribution notices, source offer and all dependency qualifications remain open. With no GOREEMARK_SOURCE, the optional integration is unavailable and format selection gives an explicit unavailable message.

## Local opening and trust

Use Open document in Viewer, or invoke the development executable with an absolute path:

```sh
viewer --open-goreemark /absolute/document.gmd
viewer --open-goreemark /absolute/document.gmdx
```

The integrated QML DocumentView and FormView display structured text, typed visual blocks, normalized package PNG, inline styles, quizzes and local interactive forms with preserved sessions. Native open uses viewer-host or viewer-package-host and the existing bounded JSON-lines protocol. Explicit local file selection only; reject direct symlinks, nonregular files, remote URLs, query/fragment. Existing trusted-directory and concurrent path substitution limitations apply. Plain source and package integrity-only are labeled unauthenticated. Adjacent .gmdx.sig (even broken symlink) requires explicit trusted-signer workflow, not implicit unsigned open; the ordinary opening path refuses encrypted .gmdx.age and signature files. Use the explicit protected workflow below. Absence of a sidecar does not prove authenticity. Do not use integrity-only mode for documents that require signer authentication. Standalone GoreeMark supports explicit signed, encrypted and signed-encrypted modes; the integrated protected workflow now supports explicit identity and signer paths. No writes, automatic sync, network, document content logs, or persistent form state. No default handler installed.

## Shared consumer contract

- .gmd: UTF-8 GoreeMark source (existing profile marker determines extended semantics).
- .gmdx: validated canonical GMDX archive, with optional detached signature; do not treat as general ZIP or use untrusted extraction.
- .gmdx.age: encrypted envelope; explicit approved identity required, no plaintext staging by default.
- .gmdx.sig: detached signature, not a viewable document.
- File names are routing hints only. Core admission validates bytes; no fallback on malformed data or failed required authentication.
- A future registered MIME/OS association must be consistent across consumers and tested, not asserted registered today. Host storage/authorization and trust policy remain separate from rendering. For remote documents, resolve only explicitly authorized provider content into an admitted local snapshot or bounded byte interface; never forward arbitrary remote URLs to the parser.
- Linux: reuse Qt native components and bounded engine bridge. Android: qualify Rust JNI or another bounded Rust integration and Compose native presentation; no WebView fallback as a native implementation. Web: qualify a local-safe WASM renderer and host UI adapter, not a server-dependent conversion requirement. CLI: reuse Rust APIs/protocol. A common model is not a substitute for platform accessibility or testing.
- Preserve all six applicable MIPS gates (GC UI, Mesh, Identity, Open Sync, Wardveil, GoreeShield); local no-account/no-network rendering does not qualify ecosystem integration. Respect host permission, opt-in sync, no background indexing of confidential content, recovery and data boundaries.

## Evidence and limitations

Local Qt 6.12.0 Linux build and 11 CTest cases pass: existing text, PDF, reading and sandbox regressions, embedded source and package, actual native view item, form selection and calculation updates, normalized PNG Image.Ready, exact package readback, sidecar/locked/symlink denial. Tests use synthetic fixtures. That was the December 14 local result. Since December 23, `.github/workflows/linux.yml` builds the app and runs all 15 tests on every change, with none missing. One of them opens the document used by the Android device checks and requires the same committed model, so both apps receive the same content. Two tests walk through every screen, in light colors and in dark colors with 150% text, and save pictures for review. GoreeMark documents on Linux follow the text colors of the desktop but not yet its text size. full interactive native trust-chooser qualification, OS file associations, complete GC UI, AT, independent review and production rollout remain open. No real private document or production keys used. This is an optional development adapter, not Stable/Anchor or an official release.

## Protected opening and Candidate-gated preference — December 14

The Open document picker lists GoreeMark first in this development build, while preserving text, PDF and All files access. Protected opens a separate file-selection workflow. Choose a local package, an age identity for encrypted input, and a detached signature plus independently trusted public key for authentication. Authentication is selected by default and required for unencrypted protected opening; encryption-only opening must be explicitly selected and is refused when a recognized signature sidecar exists. Signature files are not documents. No implicit key discovery or unsigned fallback. The standalone engine retains the established bounded validation, private identity permissions and exact plaintext signature check. No plaintext output file is created. Memory, trusted path, key lifecycle and independent security review limits remain.

Set GOREEMARK_AGE_KEYGEN to the absolute path of an independently qualified age-keygen for synthetic local protected tests. The local Qt suite passed 12/12 including 11 admission scenarios, with actual embedded presentation and trust labels on success and cleared model on denial. Test uses the application protected-open QML entry point, not full manual/native file chooser interaction. No production identities or private documents.

Founder direction makes GoreeMark mandatory first-class default at verified Candidate, retaining legacy access. This is a development preference, not activation of the ecosystem migration gate. No system file associations, production changes or default-handler installation.

## Android source viewing — December 22

The Android app opens local `.gmd` source read-only in native Compose. The **GoreeMark** row on the home screen uses the system file picker. A document must start with the GoreeMark 0.1 profile marker and be at most 256 KiB; anything else gets a plain message and is never shown as partly read content.

- One engine: `engines/goreemark` links GoreeMark 0.1.0-dev.41 (`abb0e633b64e1e3a12702d9440ed79cebd2ac375`) and returns the same viewer model as the desktop command `goreemark preview-source`. The committed `goreemark.json` fixture is that command's output at that revision, and the tests require identical bytes.
- Isolation: the engine is loaded only in a non-exported, one-document `isolatedProcess` service with no network permission. Input is a read-only, unlinked snapshot. Output is one length-checked frame read under a deadline. There is no in-process fallback.
- Presentation: every source block kind has a native view. Unknown or malformed replies reject the whole document. The page is flat, without cards. Tables are a grid when each column has at least 96 dp, more with large text, and otherwise show each value with its column name. Links are shown as text and never opened. Forms show a notice instead of controls. Pictures show their description because source files carry no image data.
- Trust: the screen says the source is local and not authenticated.

Not available on Android: `.gmdx` packages, encrypted files, signatures, document identity checks, editing, interactive forms, file associations and opening from other apps. These are unsupported, not hidden failures.

### Build

```sh
rustup target add --toolchain 1.99.1 aarch64-linux-android x86_64-linux-android
ANDROID_NDK_ROOT=/absolute/ndk engines/goreemark/build.sh android
JAVA_HOME=/absolute/jdk-21 engines/goreemark/build.sh host   # only for JVM tests
```

Then build `apps/android` as before. Without the first step the app still builds and reports that GoreeMark is unavailable. `.github/workflows/android.yml` builds both ABIs, runs the JVM tests with no skips allowed, and runs the GoreeMark and PDF device checks in a hosted Android 15 emulator. The GoreeMark checks run twice: light theme with normal text, and dark theme with large text.

### Replacement by Codi

The first-party priority policy makes Codi the preferred language. Codi's Phase 3 gate, one GoreeMark parser source on Android, web and Linux with real-device testing, has not started. Until it passes, this Rust and C bridge is the temporary implementation. It is kept small so that only `engines/goreemark` changes when the parser moves.

### Limits

Synthetic documents only. A hosted emulator is not a physical phone. TalkBack use, tablets, 32-bit devices, hostile-document review and release signing remain open.
