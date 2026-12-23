# Viewer — Integrations

| Document control | Value |
| --- | --- |
| Status | Development candidate; not released |
| Internal document revision | rev.2 |
| External document version | 0.1.0 (draft) |
| Last edited | 2026-12-23T17:32:02+00:00 |

No integration here is in production.

## Platform systems

| System | Status |
| --- | --- |
| GoreeCloud UI | Partial. Android uses its Material 3 theme from pinned source. Linux uses its color tokens. Neither is fully reviewed |
| GoreeCloud Mesh | None. Local reading needs no connection |
| GoreeCloud Identity | None. No account is needed |
| Open Sync | None. No settings or reading positions are synced |
| Wardveil | None. File limits and isolated processes exist here, but nothing is reported to Wardveil |
| GoreeShield | None. The Android app has no network or storage permission |

Missing required integrations block Anchor status.

## Components

| Component | Use | Version |
| --- | --- | --- |
| GoreeMark on Android | Rust library through `engines/goreemark` | 0.1.0-dev.40, exact revision |
| GoreeMark on Linux | Qt components and engine process | 0.1.0-dev.40, the same pin as Android |
| GoreeCloud UI | Git submodule, MIT | Exact revision |
| Poppler (Linux) and PdfRenderer (Android) | PDF pages in isolated processes | From the system |

The GoreeMark bridge is temporary. The plan is one parser written in Codi, once Codi's Phase 3 gate passes. See [GOREEMARK.md](GOREEMARK.md).

## Boundaries
The apps read only files the user selects and never write to them. Document links are not opened.
