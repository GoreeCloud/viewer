# Security
This repository is an early development candidate. Use synthetic/non-sensitive documents until platform and security qualification is complete. Do not open hostile files with the prototype. The reader performs bounded read-only text validation; it is not a security sandbox. No networking is required by the local application. Report vulnerabilities privately via the repository security reporting feature if enabled; do not include private documents, credentials or exploit data in public issues.

## Trusted PDF candidate
The PDF feature is for trusted synthetic documents only. Linux resource-limited Poppler subprocess is not a sandbox; Android native PDF parser executes in the app process. No untrusted or confidential documents should be opened. See [PDF preview limitations](docs/PDF-PREVIEW.md).

## Alpha.3 isolation boundary
Linux now requires Bubblewrap namespace isolation with no unsandboxed fallback; see [qualified scope and limitations](docs/ALPHA3-ISOLATION.md). Android remains in-process. Continue trusted synthetic documents only; no comprehensive hostile-file safety or production signing claim.

## Alpha.4 Android isolation boundary
Android PdfRenderer is now delegated to a non-exported isolated service, with read-only descriptor input and bounded validated pixel pipe. See [scope and remaining gates](docs/ALPHA4-ANDROID-ISOLATION.md). Continue trusted synthetic documents only. No guaranteed native worker termination or comprehensive hostile-file qualification.

## Alpha.5 boundary resilience
The isolated Android worker checks the read-only regular descriptor and inability to open the parent-verified app-private directory. The parent validates boundary flags and uses nonblocking bounded pipe reads. See [scope and physical verification](docs/ALPHA5-RENDERER-RESILIENCE.md); no independent comprehensive security audit or native worker termination guarantee. Trusted synthetic documents only.

## Android GoreeMark boundary
The GoreeMark engine runs only in a separate non-exported isolated service, one document per process, with a read-only bounded snapshot and a validated bounded reply. The app process never loads the engine. See [scope and limits](docs/GOREEMARK.md). No independent review or hostile-document qualification; synthetic or trusted documents only.
