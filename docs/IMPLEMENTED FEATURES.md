# Viewer — Implemented features

| Document control | Value |
| --- | --- |
| Status | Development candidate; not released |
| Internal document revision | rev.6 |
| External document version | 0.1.0 (draft) |
| Last edited | 2026-12-23T17:32:02+00:00 |

Implemented means present on this branch with tests on synthetic files. It does not mean released or independently reviewed.

| Capability | Linux | Android | Details |
| --- | --- | --- | --- |
| Official app icon | Yes | Yes | [README.md](../README.md) |
| Flat home screen, full-screen documents with the file name | No | Yes | [CHANGELOG.md](../CHANGELOG.md) |
| Text preview with search, up to 2 MiB | Yes | Yes | [FOUNDATION.md](FOUNDATION.md) |
| Trusted PDF viewing in an isolated process | Yes | Yes | [PDF-PREVIEW.md](PDF-PREVIEW.md), [ALPHA5-RENDERER-RESILIENCE.md](ALPHA5-RENDERER-RESILIENCE.md) |
| Page navigation, reading modes, continuous reading, sharp pages | Yes | Yes | [ALPHA10-SHARP-RENDERING.md](ALPHA10-SHARP-RENDERING.md) and the earlier alpha documents |
| One row of PDF controls with an Options menu | No | Yes | [CHANGELOG.md](../CHANGELOG.md) |
| Two-finger zoom on a PDF page, 100% to 200% | No | Yes | [CHANGELOG.md](../CHANGELOG.md) |
| GoreeMark `.gmd` source, read-only | Optional build | Yes | [GOREEMARK.md](GOREEMARK.md) |
| GoreeMark packages, signatures, encryption and forms | Optional build | No | [GOREEMARK.md](GOREEMARK.md) |

## Evidence
- **Hosted on every change:** the Rust core, the Android build, unit tests, device checks in an Android 15 emulator, and the Linux app with its 13 tests on Ubuntu 24.04 without a real display.
- **Physical Android device:** the GoreeMark and PDF device checks passed on one phone (Android API 37) with alpha.14 and alpha.15, in the light theme at normal text size. Later versions have not been tested on a phone.

## Known limits
Trusted or synthetic documents only. TalkBack use, tablets, hostile files and release signing are not qualified. The Linux app has not been checked on a real desktop since 2026-12-14, and its GoreeMark view has light colors only and does not label notes, tips and warnings.
