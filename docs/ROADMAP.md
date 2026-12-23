# Viewer — Roadmap

| Document control | Value |
| --- | --- |
| Status | Development candidate; not released |
| Internal document revision | rev.1 |
| External document version | 0.1.0 (draft) |
| Last edited | 2026-12-23T07:35:17+00:00 |

Milestones have an order but no dates. None is complete.

| Milestone | Scope | Status |
| --- | --- | --- |
| 1. Native foundation | Rust core, Linux and Android apps, safe file access, CI | In progress. Hosted Linux app tests are missing |
| 2. Document rendering | PDF, GoreeMark, Markdown, text, images, search, sessions | In progress. PDF, plain text and GoreeMark work in limited form |
| 3. Professional reader | Annotations, bookmarks, library, printing, accessibility | Not started, apart from reading modes |
| 4. More formats | Office, e-books, comics, scans | Not started |
| 5. Productivity | OCR, PDF tools, comparison, redaction | Not started |
| 6. Ecosystem | Platform systems in [INTEGRATIONS.md](INTEGRATIONS.md) | Not started, apart from the GoreeCloud UI theme on Android |
| 7. Release qualification | Security review, signed packages, store delivery | Not started |

## Release gates
A Stable or Anchor claim needs all required checks on the exact version, a vulnerability check, real-device evidence, an official icon, and the platform integrations or a recorded reason for leaving one out. Work is tracked in the owner's Task Projects.
