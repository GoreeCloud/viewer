# Native GoreeMark integration — development candidate

Founder direction, 2026-12-14: GoreeMark should be viewable natively throughout GoreeCloud. The canonical engine and native components are owned by GoreeCloud/goreemark, not forked into each consumer. Viewer is the first Linux consumer; Android, Drive, Work, UCLI Documentor, OpenCloud file workflows and OS integrations require separate adoption and verification. No document conversion is required for the native Linux embedding.

## Build

Optional development integration, pinned to GoreeMark dev.13 commit b6b48be36ef522f1580d0c08d22d6fc1067c1bad (draft PR #14, hosted core CI passed). Use a clean independently verified checkout of that exact public source, with Rust 1.99.1 and its locked registry dependencies already available offline. Build the existing Viewer recursive submodules, Qt Quick 6.12.0 and Rust foundation as documented.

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

The integrated QML DocumentView and FormView display structured text, typed visual blocks, normalized package PNG, inline styles, quizzes and local interactive forms with preserved sessions. Native open uses viewer-host or viewer-package-host and the existing bounded JSON-lines protocol. Explicit local file selection only; reject direct symlinks, nonregular files, remote URLs, query/fragment. Existing trusted-directory and concurrent path substitution limitations apply. Plain source and package integrity-only are labeled unauthenticated. Adjacent .gmdx.sig (even broken symlink) requires explicit trusted-signer workflow, not implicit unsigned open; the ordinary opening path refuses encrypted .gmdx.age and signature files. Use the explicit protected workflow below. Absence of a sidecar does not prove authenticity. Do not use integrity-only mode for documents that require signer authentication. Standalone GoreeMark dev.13 supports explicit signed, encrypted and signed-encrypted modes; the integrated protected workflow now supports explicit identity and signer paths. No writes, automatic sync, network, document content logs, or persistent form state. No default handler installed.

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

Local Qt 6.12.0 Linux build and 11 CTest cases pass: existing text, PDF, reading and sandbox regressions, embedded source and package, actual native view item, form selection and calculation updates, normalized PNG Image.Ready, exact package readback, sidecar/locked/symlink denial. Tests use synthetic fixtures. Core hosted workflow currently verifies Viewer Rust and shared PDF fixture only; hosted Qt, Android integration, full interactive native trust-chooser qualification, OS file associations, complete GC UI, AT, independent review and production rollout remain open. No real private document or production keys used. This is an optional development adapter, not Stable/Anchor or an official release.

## Protected opening and Candidate-gated preference — December 14

The Open document picker lists GoreeMark first in this development build, while preserving text, PDF and All files access. Protected opens a separate file-selection workflow. Choose a local package, an age identity for encrypted input, and a detached signature plus independently trusted public key for authentication. Authentication is selected by default and required for unencrypted protected opening; encryption-only opening must be explicitly selected and is refused when a recognized signature sidecar exists. Signature files are not documents. No implicit key discovery or unsigned fallback. The standalone engine retains the established bounded validation, private identity permissions and exact plaintext signature check. No plaintext output file is created. Memory, trusted path, key lifecycle and independent security review limits remain.

Set GOREEMARK_AGE_KEYGEN to the absolute path of an independently qualified age-keygen for synthetic local protected tests. The local Qt suite passed 12/12 including 11 admission scenarios, with actual embedded presentation and trust labels on success and cleared model on denial. Test uses the application protected-open QML entry point, not full manual/native file chooser interaction. No production identities or private documents.

Founder direction makes GoreeMark mandatory first-class default at verified Candidate, retaining legacy access. This is a development preference, not activation of the ecosystem migration gate. No system file associations, production changes or default-handler installation.
