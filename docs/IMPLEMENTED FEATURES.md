# Viewer — Implemented features

| Document control | Value |
| --- | --- |
| Status | Development candidate; not released |
| Internal document revision | rev.3 |
| External document version | 0.1.0 (draft) |
| Last edited | 2026-12-23T09:30:34+00:00 |

Implemented means present on this branch with tests on synthetic files. It does not mean released or independently reviewed.

| Capability | Linux | Android | Details |
| --- | --- | --- | --- |
| Official app icon | No | Yes | [README.md](../README.md) |
| Flat home screen, full-screen documents with the file name | No | Yes | [CHANGELOG.md](../CHANGELOG.md) |
| Text preview with search, up to 2 MiB | Yes | Yes | [FOUNDATION.md](FOUNDATION.md) |
| Trusted PDF viewing in an isolated process | Yes | Yes | [PDF-PREVIEW.md](PDF-PREVIEW.md), [ALPHA5-RENDERER-RESILIENCE.md](ALPHA5-RENDERER-RESILIENCE.md) |
| Page navigation, reading modes, continuous reading, sharp pages | Yes | Yes | [ALPHA10-SHARP-RENDERING.md](ALPHA10-SHARP-RENDERING.md) and the earlier alpha documents |
| GoreeMark `.gmd` source, read-only | Optional build | Yes | [GOREEMARK.md](GOREEMARK.md) |
| GoreeMark packages, signatures, encryption and forms | Optional build | No | [GOREEMARK.md](GOREEMARK.md) |

## Evidence
- **Hosted on every change:** the Rust core, the Android build, unit tests, and device checks in an Android 15 emulator.
- **Local only:** the Linux app and its Qt tests. They have not been repeated since 2026-12-14.
- **Physical Android device:** PDF and text up to alpha.10. GoreeMark has not been tested on a phone.

## Known limits
Trusted or synthetic documents only. TalkBack use, tablets, hostile files and release signing are not qualified. The Linux build still uses GoreeMark dev.13.
