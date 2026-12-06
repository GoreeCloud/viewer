# Alpha.4 — Android isolated PDF rendering

Development candidate 0.1.0-alpha.4, 2026-12-06. Not Stable or Anchor. Linux implementation unchanged from Alpha.3.

## Implementation
- Android manifest declares PdfRenderService non-exported, isolatedProcess=true, process=:pdf_renderer. PdfRenderer construction now exists only in that service. No in-process fallback. The client creates a bounded private snapshot, opens a read-only seekable descriptor and unlinks the file before handing its descriptor to the worker.
- A Messenger request contains two file descriptors and a bounded page index, not document paths or the entire file. A HandlerThread renders a single request; the worker returns a fixed 28-byte header (magic, width, height, page, count, UID, PID) and raw ARGB rows through a pipe. The parent validates dimensions <=1600, count <=10000, expected page, different UID/PID, exact row lengths, EOF and absence of trailing bytes. At most 10,240,000 pixel bytes; no large bitmap Binder transaction. Caller has an atomic single-request guard. Both ends close descriptors; client unbinds in finally; service rejects additional requests per instance.
- Binding wait 5 seconds; monotonic pipe response deadline 15 seconds, poll intervals <=250 ms. No hard total deadline claim: service binding/send, file staging, bitmap allocation and framework teardown may take additional time. No guaranteed immediate termination of a hung native parser, OS service process lifetime, or tested timeout/worker-death recovery yet. UI dispatches work on IO; cancellation may wait for bounded pipe reads. Prior bounds and trusted-document warning remain.
- No new external packages or SDKs. Android platform PdfRenderer, Service, Messenger and ParcelFileDescriptor used. UCLI registry reviewed; ucli.documentor.formats is not a qualified native renderer; no duplicate CLI.

## Verified evidence
- Android offline Gradle 9.4.1 / JDK 21 / AGP 9.2.0 / SDK 37.1 debug and androidTest builds passed. JVM tests 9/9, zero failures/errors/skips. New protocol tests cover valid frame, invalid dimensions, invalid magic, page/count and same UID/PID rejection.
- Merged manifest verified android:exported=false, android:isolatedProcess=true, process=:pdf_renderer. Only existing AndroidX app-specific dynamic receiver permission; no INTERNET or broad storage permission. Static source inspection: sole PdfRenderer construction in PdfRenderService.
- Authorized physical Android API 37 phone: previous Alpha.3 installed APK recovered privately, SHA-256 matched a7f3827f8b2f47f60a2bc6a3c385afc09b6e5a0aadef9b45de04adebc1f25088; old/new debug certificate digest matched. In-place upgrade versionCode 4 / 0.1.0-alpha.4. Instrumentation RESULT_OK: isolated worker reported different UID/PID than the client on two page renders, expected red/blue pixels, bounds, malformed input rejection, unchanged fixture bytes and snapshot cleanup. Test package removed, main activity launched/top-resumed. No private documents used, data reset or production signing.
- New debug APK SHA-256 ab19b8e9d073c65cd0b720e75bbce09c6b2ddffe4a049e01fcf90260a4759063. Test APK SHA-256 ae10fa1e884ad587de20ec1bcd41d95bbb353a938591c1f5931870d4cbeb6e76. Debug certificate only.
- Linux regression CTest 6/6 and Rust 4/4, format check passed. Unchanged Linux executable SHA-256 c579f969949bd089b009d52324156756984a7316ec98ddc069d8b79a91f8b6c4.

## Remaining gates
Trusted synthetic documents only. Worker-reported identity and manifest evidence do not constitute an independent comprehensive isolation/escape audit. Add direct app-private storage and permission negative tests, binder-death, deadline, recovery, malformed frame and repeated lifecycle stress tests. No new Linux package or Android production release; native hosted CI, real interactive picker/page navigation, visual/accessibility, dependency/SBOM, MIPS, Rust JNI, production signing and distribution remain open. Existing Qt optional TaskTree and AGP SDK compatibility warnings remain. Linux namespace isolation is unchanged; no seccomp/cgroup or hostile-document qualification.

## Alpha.5 follow-up
See [Alpha.5 renderer resilience](ALPHA5-RENDERER-RESILIENCE.md) for GVP5 32-byte protocol, descriptor/private-directory checks, pipe-fault tests and cancel/recovery evidence. Alpha.4 protocol above is historical.
