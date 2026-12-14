# Apex Reader – Architecture & Engineering Plan

## 1. System Architecture
Apex Reader follows a layered Clean Architecture + MVVM design:
- **`core/model`**: Domain models (`BookFormat`, `ImportMode`, `ReaderSettings`, `ReaderThemes`, `PageTurnAnimationStyle`, `TocEntry`, `BookSearchHit`).
- **`core/database`**: Normalized Room SQLite schema (`ApexReaderDatabase`) with 12 tables (`books`, `reading_positions`, `collections`, `collection_books`, `bookmarks`, `highlights`, `book_notes`, `vocabulary_words`, `reading_sessions`, `reading_goals`, `reading_journal`, `authorized_folders`), foreign keys, indices, and reactive `Flow<T>` DAOs behind `ApexRepository`.
- **`core/datastore`**: `ReaderPreferencesStore` backed by Jetpack DataStore Preferences for all reading typography, theme, animation, privacy PIN hash, and import defaults.
- **`engine/epub`**: Security-hardened EPUB 2 & EPUB 3 engine (`EpubReadingEngine`) with ZIP path traversal & decompression bomb protection, XXE-safe `XmlPullParser`, OPF metadata/spine parser, EPUB 3 NAV & EPUB 2 NCX TOC parser, cover extraction, and script-stripped XHTML block parser.
- **`engine/pdf`**: Native Android `PdfRenderer` engine (`PdfReadingEngine`) with mutex-serialized page access, 28 MB LRU bitmap cache, adjacent-page prefetching, and PDF first-page cover extraction.
- **`engine/text`**: Plain-text and Markdown engine (`TextReadingEngine`) with heading/chapter detection and code fence preservation.
- **`engine/pagination`**: Reflowable `ReaderPaginationEngine` computing pages from live viewport size and typography settings while preserving exact semantic location (`chapterIndex + charOffset`).
- **`engine/pagecurl`**: Interactive `InteractivePageTurnHost` using Compose Canvas geometric perpendicular-bisector curl rendering, curved paper backside shading, dynamic fold drop shadow, 3D book flip, horizontal/vertical slide, crossfade, paper fold, and instant reduced-motion transitions.
- **`engine/speech`**: Native Android `TextToSpeechEngine` with paragraph queue navigation, offline/network voice distinction, speed/pitch controls, and sleep timer.
- **`engine/statistics`**: Pure `ReadingStatisticsEngine` deriving today/week/month/total minutes, streaks, 7-day chart points, 28-day heatmap, and achievements strictly from real `ReadingSessionEntity` rows.
- **`engine/backup`**: Authenticated `BackupEngine` using AES-256-GCM with PBKDF2WithHmacSHA256 (65,536 iterations, random 16-byte salt & 12-byte IV) plus Markdown notebook export.
- **`ui/`**: Jetpack Compose Material 3 screens (`OnboardingScreen`, `HomeScreen`, `LibraryScreen`, `BookDetailsScreen`, `ReaderScreen`, `NotebookScreen`, `StatisticsScreen`, `SettingsScreen`).

## 2. Security Threat Model & Mitigations
- **Untrusted EPUB ZIP Archives**: Rejects `..` path traversal, absolute paths, null bytes, >2,000 entries, >12 MB single entry, and >96 MB total uncompressed size.
- **Malicious XHTML/JS**: Strips `<script>`, `<style>`, `<iframe>`, and comments; disables arbitrary script execution and external tracking loads.
- **Storage Privacy**: Uses strictly scoped Android Storage Access Framework (`OpenMultipleDocuments`, `OpenDocumentTree`, `PickVisualMedia`). Zero `MANAGE_EXTERNAL_STORAGE` or broad media permissions.
- **Encrypted Backups**: AES-256-GCM authenticated encryption prevents tampering and protects metadata/notes at rest.
