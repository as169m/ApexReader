# Apex Reader – Known Limitations & Unverified Scope

1. **PDF Text Selection & Scanned PDF OCR**: Uses native Android `PdfRenderer` (bitmap rendering). Fixed-layout PDFs support pinch-zoom, pan, bookmarks, and visual theme filters, while embedded PDF text-layer selection, PDF full-text search, and on-device ML Kit OCR for image-only scanned PDFs are deferred to a future iteration.
2. **Password-Protected PDFs**: Standard `PdfRenderer` on Android does not natively unlock AES-encrypted password-protected PDFs; attempting to open one displays a clear user-facing error instead of crashing.
3. **EPUB Inline Images & Complex CSS Tables**: Text, headings, blockquotes, lists, and monospace code blocks are rendered natively in Compose for full typography control and instant reflow; complex embedded SVG/HTML tables and inline bitmap images inside EPUB chapters are not yet rendered inline.
4. **Hardware & Emulator Verification**: Build compilation and local JVM/Robolectric unit tests are executed automatically; physical device 60 FPS frame-timing profiling and Android home-screen Glance widgets should be validated on target hardware (e.g., OnePlus Nord CE 2).
5. **External Ecosystem IPC**: Apex Core SDK / external Apex companion apps are not present in this standalone workspace; all reader capabilities operate fully offline and independently.
