# Changelog

| Document control | Value |
| --- | --- |
| Status | Development candidate; not released |
| Internal document revision | rev.4 |
| External document version | 0.1.0 (draft) |
| Last edited | 2026-12-24T20:10:00+00:00 |

## 0.1.0-alpha.1 — development candidate (2026-12-06)

- Native Qt Quick Linux and Kotlin/Compose Android text preview source.
- Bounded UTF-8 validation, explicit file selection and exact-text search.
- Rust C ABI on Linux; temporary matching Kotlin decoder on Android.
- Pinned GC UI source and local build/test evidence.
- No published release or universal format support.

## 0.1.0-alpha.2 — development candidate (2026-12-06)

- Bounded trusted PDF page rendering on Linux and Android with previous/next controls and display zoom.
- Real synthetic two-page rendering, Linux composed UI smoke and Android physical-device instrumentation passed.
- Debug-signed Android candidate installed for development; temporary test package removed. No official release.
- Trusted PDF only; parser isolation and broader format/security acceptance remain open.

## 0.1.0-alpha.3 — development candidate (2026-12-06)

- Fail-closed Linux Bubblewrap namespace isolation and asynchronous PDF subprocess lifecycle.
- Direct page-number selection on both native platforms.
- Linux namespace, renderer and composed UI tests passed; Android unit/build and physical renderer regression passed, matching debug-signed app upgraded in place.
- Android parser isolation, hostile-file and full visual/device UI acceptance remain open. No official release.

## 0.1.0-alpha.4 — development candidate (2026-12-06)

- Android non-exported isolated PDF service, descriptor-based input and bounded pixel pipe.
- Response validation, single-request guard, binding and pipe read deadlines; no in-process fallback.
- Android 9 JVM tests and physical isolated UID/PID rendering regression passed; matching debug-signed app upgraded in place. Linux and Rust regressions passed.
- No comprehensive hostile-document acceptance or official release.

## 0.1.0-alpha.5 — development candidate (2026-12-06)

- Verify Android read-only regular PDF descriptor and deny app-private directory access in the isolated renderer.
- Versioned boundary flags, nonblocking bounded pipe reader and cancelable PDF jobs.
- Physical pipe-fault and repeated real render recovery tests passed after correcting initial directory probe; matching debug-signed Android upgraded in place.
- No comprehensive hostile-file, forced native worker death or release acceptance.

## 0.1.0-alpha.6 — development candidate (2026-12-06)

- Collapsible Linux page preview rail, grouped Android page selector and fit-page reset.
- Bounded 240 px thumbnails via existing isolated renderers and GVP6 dimension-profile validation.
- Linux composed UI and thumbnail tests passed; Android 11 JVM tests and physical full-page/thumbnail regression passed; in-place debug upgrade.
- No official release or full interactive/visual acceptance.

## 0.1.0-alpha.7 — development candidate (2026-12-06)

- Adaptive whole-page and width fitting, centered aspect-preserving zoom, bounded display geometry.
- Reduced-chrome focus reading on Linux and Android with explicit exit. Linux keyboard shortcuts.
- Linux composed geometry/focus tests, Android 14 JVM tests and physical fit geometry/renderer regressions passed.
- No official release or interactive Android visual acceptance.

## 0.1.0-alpha.8 — development candidate (2026-12-06)

- Consecutive three-page scroll reading groups on Linux and Android with explicit group navigation and single-page return.
- Seven-page Linux fixture, group replacement and cleanup, composed list checks, Android group-boundary and actual raster tests.
- Linux 8/8, Android 15/15 and physical rendering regression passed; no official release.

## 0.1.0-alpha.9 — development candidate (2026-12-06)

- Virtualized whole-document page list, viewport-centered live counter and bounded rolling cache on Linux and Android.
- Reuse adjacent pages, evict outside window, automatically request visible and nearby pages.
- Linux 9/9 and Rust 4/4, Android 16/16 and physical isolated rendering regression passed. No official release.

## 0.1.0-alpha.10 — development candidate (2026-12-06)

- Opt-in 2400 px isolated single-page Sharp raster profile, 1600 px Standard and rolling cache retained.
- Quality control and Linux Ctrl+2 shortcut; preserve previous page on failed render.
- Linux 9/9, Rust 4/4, Android 19/19 and physical Sharp/Standard regression passed. No official release.

## GoreeMark integration candidate — 2026-12-14
- Optional exact dev.13 native engine and Qt component embedding in Linux Viewer, local source and package opening, direct path handoff and explicit locked/sidecar denial. 11 local native CTest cases passed. No Android or production integration.

## Protected GoreeMark viewing — 2026-12-14
- Explicit native signer and identity selection, default signer authentication, separate encryption-only mode, locked/sidecar denial without fallback. 12 local CTest cases pass, including 11 synthetic protected admissions. GoreeMark first in development document picker; legacy access retained.

## 0.1.0-alpha.11 — development candidate (2026-12-22)
- Android opens local GoreeMark source read-only in native Compose, using the shared Rust engine at dev.39 in a one-document isolated process. No packages, encryption, signatures, editing or interactive forms on Android.
- Hosted Android job builds arm64-v8a and x86_64, runs unit tests and runs the GoreeMark and PDF device checks in an emulator.
- Android status bar icons now follow the light or dark theme.

## 0.1.0-alpha.12 — development candidate (2026-12-23)
- Android shows Markdown tables as tables, with column alignment and styled cells, using the shared engine at dev.40. Narrow columns and large text switch to labeled values. Tables with only a header are shown.
- The Android GoreeMark page is flat instead of a stack of cards. Notes, tips and warnings have a colored rule and a written label.
- Blank table cells are announced to screen readers.
- The hosted Android job also checks the dark theme with large text.
- Added the six standard repository documents in `docs/`.

## 0.1.0-alpha.13 — development candidate (2026-12-23)
- New Android home screen: the three document types are flat rows near the bottom of the screen, each with its own page symbol.
- An open document fills the screen under a slim bar with its file name. Control and text-direction characters are removed from the name.
- PDF and text controls, and the PDF page list, no longer use card surfaces.
- Back closes the open document before it leaves the app.
- Problems are shown in the error color and announced to screen readers.
- The hosted device checks open a text file and a PDF through the new screens.

## 0.1.0-alpha.14 — development candidate (2026-12-23)
- The Android app has its official icon, Reading Page, with round, rounded-square and themed forms.
- CI checks that the icon files are unchanged and saves how a hosted phone draws them.

## 0.1.0-alpha.15 — development candidate (2026-12-23)

- PDF controls on Android take one row instead of four: Previous, the page number, Next and Options. The page gets the space.
- Options opens a menu above the row with zoom, fit, pages, scrolling, focus and the sharper page. It stays open while zooming, and the page stays visible beside it.
- The scrolling view uses the same row. Its Single and Exit buttons are now "Single page" and "Back to page N" in Options.
- Screen readers hear the page number as "Page 1 of 2" and the zoom level when it changes.

## 0.1.0-alpha.16 — development candidate (2026-12-23)

- Two fingers zoom a PDF page on Android, from 100% to 200%. The spot between the fingers stays in place, and moving both fingers moves the page.
- One finger scrolls as before. The zoom steps in Options stay, for one-handed use and screen readers.
- The zoom steps and the sharper page keep the reading place. They used to jump back to the top left.
- The scrolling view of all pages does not zoom yet.

## Linux update — 2026-12-23

- Viewer for Linux uses GoreeMark 0.1.0-dev.40 instead of dev.13. Markdown tables now appear as real tables. Linux and Android share one pinned revision.
- The Linux app has its official icon, Reading Page, and a desktop entry. It does not register itself for any file type.
- GitHub builds the Linux app and runs all 13 tests on every change, including the PDF sandbox and protected GoreeMark files.
- A new test opens the document used by the Android checks and requires exactly the same document model.
- The empty bar under GoreeMark documents is gone.
- The GoreeMark tests wait for the document instead of a fixed time.

## 0.1.0-alpha.17 — development candidate (2026-12-23)

- Viewer for Linux has new flat screens without cards. The start screen lists the document types, and an open document fills the window under one slim bar.
- PDF controls on Linux take one row, with the less used ones in Options. Every earlier control and keyboard shortcut is still there.
- Linux follows a dark desktop on every screen, and its text follows the desktop text size.
- Notes, tips, warnings and details in GoreeMark documents say what they are on Linux, through GoreeMark 0.1.0-dev.41.
- A refused GoreeMark file returns to the start screen with a plain reason.
- Two new tests walk through every Linux screen, in light colors and in dark colors with 150% text. They fail if a button does not fit, also in a narrow window.
- Android uses the same GoreeMark version. Nothing changes on its screens.

## 0.1.0-alpha.18 — development candidate (2026-12-24)

- Viewer for Android has the new look the founder approved on December 24. The page of the app icon becomes the screen: indigo, with a turned corner, and the line you press is lit.
- Opening, problems and the notice before a PDF are full pages now, not dialogs. Every file type can be cancelled while it opens.
- Documents get larger text. Checklists show real check boxes, and notes, tips and warnings have their own soft color and still say what they are.
- PDF controls are one floating bar. The options rise from the bottom while the page stays visible, and all pages have their own screen with small pictures.
- "Hide everything but the page" now hides the controls too. Tap the page or go back to return.
- Search brings the first match into view. Before, a match further down was marked but not shown.
- Turning the phone keeps the open document. Before, it was closed.
- Two fingers keep hold of the same spot on a page that is smaller than the screen.
- Problems are explained in plain words.
