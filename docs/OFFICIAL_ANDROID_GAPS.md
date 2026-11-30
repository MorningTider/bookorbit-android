# Official Android comparison, 2026-11-30

Reference: Google Play installation of app.bookorbit.reader 1.0.0 (7), API35 ARM64. This is a runtime comparison, not a claim that our fork has equivalent features. The fork keeps its own identity and custom features. Account screenshots stay local.

| Area | Observed official behavior | Fork status |
| --- | --- | --- |
| Bottom navigation | Five standard same-bar tabs | Corrected and interaction-tested, including custom routes |
| Current book | Glass, Bookshelf, Fan, Orbit | Style controls and bounded layouts implemented and interaction-tested; official visual acceptance remains open |
| Reading summary | Week, Pages, Tiles | Implemented using seven-day daily-reading data; full official visual/behavior acceptance remains open |
| Home shelf captions | None, title, title and author | Implemented and interaction-tested; full visual acceptance remains open |
| Home content | Library selection, section visibility and drag ordering | Shelf visibility, drag/button order and server-backed library selection implemented and native-tested; whole-home visual/state comparison remains open |
| Library | Three-column covers, sorting, filtering, library switch, overflow | Original-cover fit, series index, direct sort/search and native return refresh implemented; overflow views/columns/captions/grouping/bulk selection still pending; full visual/state comparison open |
| Search | Barcode, browse shortcuts and genre counts | ISBN scanner, counted category cards and paged counted genres implemented; native main-nav flow and layout corrections verified; complete visual/search-scope acceptance remains open |
| Offline downloads | Current reading suggestions, size estimate and download all | Bounded projected paging, SQL filters/totals, removal confirmation and bounded suggestions implemented; tested real suggestion-to-worker and removal flow; official visual comparison remains open |
| Requests | Find, Mine, Queue, barcode, title/author, combined media search | Metadata/personal records, admin queue/approval and ISBN scanner implemented with regression; full lookup/layout/release selection and physical scanner acceptance remain open |
| Notebook | Entry search, types, filters, ordering and review actions | Annotation hub only; bounded paging/sort under development. Notebook entry/overview/review routes require official app attestation; emulator also fails device verification. Full Notebook remains open |
| Details | Centered cover/title, primary read, actions, metadata summary and grouped overflow | Native overflow/share/web, confirmed refresh/edit/email/delete implemented and fixture-tested; first-screen proportions/summary corrected; full visual/state and advanced-action acceptance remain open |
| Settings | Grouped nested screens for appearance, covers, readers, audio and network policies | Individual implemented options are not equivalent to full screen parity |
| Activity/history | Dedicated entries visible under More | Existing statistics and history require full state comparison |
| Performance | User reports smoother official UI | No comparable frame-time baseline yet; must not claim a measured cause or completed optimization |

Implementation alone does not close a row. Acceptance requires matching behavior, relevant automated regression, and visual/state comparison. Large lists must remain paginated or virtualized, with bounded loading and image decoding. A test count alone does not establish UI parity or performance.
