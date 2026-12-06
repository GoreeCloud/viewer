# GoreeCloud Viewer

**Open anything. Read beautifully. Stay in control.**

A native, local-first universal document viewer for Linux and Android under development. The first development candidate provides a read-only bounded UTF-8 text preview; high-fidelity PDF/Office rendering, annotations, OCR, comparison and optional secure ecosystem integrations remain planned.

## Development candidate

- Linux: Qt Quick **6.12.0**, C++ and a shared Rust validation core via C ABI.
- Android: Kotlin, Jetpack Compose, and the pinned GC UI Material 3 Expressive source adapter; bounded Kotlin decoder until Rust JNI is qualified.
- Explicit file selection, strict UTF-8, a 2 MiB bound, text selection and exact-text search. Markdown is plain source, not formatted.
- No document writes, required account, intended telemetry or persistent document library.
- Local compilation and synthetic tests are not a production release or device/visual acceptance.

See [foundation and build instructions](docs/FOUNDATION.md), [qualification evidence](docs/QUALIFICATION.md), and [security boundaries](SECURITY.md). Clone with recursive submodules. No official packages or Stable/Anchor status.

## License

Original Viewer source is licensed under the GNU General Public License, version 3 or (at your option) any later version (SPDX: GPL-3.0-or-later). See [LICENSE](LICENSE). Third-party code and assets retain their respective licenses. GC UI is a separately licensed MIT submodule; no third-party document renderer has been incorporated.
