# GoreeCloud Viewer

| Document control | Value |
| --- | --- |
| Status | Development candidate; not released |
| Internal document revision | rev.3 |
| External document version | 0.1.0 (draft) |
| Last edited | 2026-12-23T09:30:34+00:00 |

**Open anything. Read beautifully. Stay in control.**

A native, local-first universal document viewer for Linux and Android under development. The 0.1.0-alpha.15 development candidate provides bounded read-only UTF-8 text preview and trusted PDF page rendering on Linux and Android. Full PDF fidelity, untrusted-document security, Office rendering, annotations, OCR, comparison and optional secure ecosystem integrations remain planned.

Read the [implemented features](docs/IMPLEMENTED%20FEATURES.md), [planned features](docs/PLANNED%20FEATURES.md), [roadmap](docs/ROADMAP.md), [integrations](docs/INTEGRATIONS.md), [competitive objectives](docs/COMPETITIVE-OBJECTIVES.md) and [change log](docs/CHANGELOGS.md).

## Development candidate

- Linux: Qt Quick **6.12.0**, C++ and a shared Rust validation core via C ABI.
- Android: Kotlin, Jetpack Compose, and the pinned GC UI Material 3 Expressive source adapter; bounded Kotlin decoder until Rust JNI is qualified.
- Explicit file selection, strict UTF-8, a 2 MiB bound, text selection and exact-text search. Markdown is plain source, not formatted.
- No document writes, required account, intended telemetry or persistent document library.
- PDF navigation, direct page selection and display zoom via namespace-isolated asynchronous Poppler on Linux and isolated platform PdfRenderer service on Android. Trusted-document prototype only; comprehensive isolation and hostile-document qualification remain open. Local builds, synthetic physical Android rendering and offscreen Linux UI tests passed; no full visual or production acceptance.

See [Alpha.10 sharp rendering and qualification](docs/ALPHA10-SHARP-RENDERING.md), [Alpha.9 continuous reading and qualification](docs/ALPHA9-CONTINUOUS-READING.md), [Alpha.8 scroll reading and qualification](docs/ALPHA8-SCROLL-READING.md), [Alpha.7 reading modes and qualification](docs/ALPHA7-READING-MODES.md), [Alpha.6 page navigation and qualification](docs/ALPHA6-PAGE-NAVIGATION.md), [Alpha.5 renderer resilience and qualification](docs/ALPHA5-RENDERER-RESILIENCE.md), [Alpha.4 Android isolation and qualification](docs/ALPHA4-ANDROID-ISOLATION.md), [Alpha.3 isolation and qualification](docs/ALPHA3-ISOLATION.md), [trusted PDF preview and exact evidence](docs/PDF-PREVIEW.md), [foundation and build instructions](docs/FOUNDATION.md), [qualification evidence](docs/QUALIFICATION.md), and [security boundaries](SECURITY.md). Clone with recursive submodules. No official packages or Stable/Anchor status.

## Icon

The Android app uses the official Reading Page icon from [brand-assets](https://github.com/GoreeCloud/brand-assets/tree/main/products/viewer), approved by the founder on 2026-12-23. The artwork is not covered by the software license. The Linux app has no icon yet.

## License

Original Viewer source is licensed under the GNU General Public License, version 3 or (at your option) any later version (SPDX: GPL-3.0-or-later). See [LICENSE](LICENSE). Third-party code and assets retain their respective licenses. GC UI is a separately licensed MIT submodule; system/platform PDF renderers are invoked without bundling upstream code; redistribution qualification remains open.

## Native GoreeMark embedding (development)
Android opens local `.gmd` source read-only with the shared Rust engine in an isolated process. Optional Linux integration directly reuses the pinned GoreeMark native QML components and Rust engine for local .gmd and .gmdx viewing and interactive forms. See [GoreeMark integration](docs/GOREEMARK.md) for build, trust, evidence and outstanding platform adoption. No default-handler installation or release.
