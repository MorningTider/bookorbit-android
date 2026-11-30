# Official Android comparison, 2026-11-30

Reference: Google Play installation of app.bookorbit.reader 1.0.0 (7), API35 ARM64. This is a runtime comparison, not a claim that our fork has equivalent features. The fork keeps its own identity and custom features. Account screenshots stay local.

| Area | Observed official behavior | Fork status |
| --- | --- | --- |
| Bottom navigation | Five standard same-bar tabs | Corrected and interaction-tested, including custom routes |
| Current book | Glass, Bookshelf, Fan, Orbit | Style controls and bounded layouts implemented and interaction-tested; official visual acceptance remains open |
| Reading summary | Week, Pages, Tiles | Implemented using seven-day daily-reading data; full official visual/behavior acceptance remains open |
| Home shelf captions | None, title, title and author | Implemented and interaction-tested; full visual acceptance remains open |
| Home content | Library selection, section visibility and drag ordering | Existing shortcut/stat toggles cover only part of this |
| Library | Three-column covers, sorting, filtering, library switch, overflow | Existing functions require systematic visual and state comparison |
| Search | Barcode, browse shortcuts and genre counts | Known gaps; no full parity acceptance |
| Offline downloads | Current reading suggestions, size estimate and download all | Existing offline engine; screen and storage-management gaps |
| Requests | Find, Mine, Queue, barcode, title/author, combined media search | Metadata lookup and personal records implemented; management, scanning and layout gaps remain |
| Notebook | Entry search, types, filters, ordering and review actions | Fork has simpler notes; official emulator fails device verification, so normal-data behavior remains unverified |
| Details | Centered cover/title, primary read, actions, metadata summary and grouped overflow | Existing behavior requires layout and action comparison |
| Settings | Grouped nested screens for appearance, covers, readers, audio and network policies | Individual implemented options are not equivalent to full screen parity |
| Activity/history | Dedicated entries visible under More | Existing statistics and history require full state comparison |
| Performance | User reports smoother official UI | No comparable frame-time baseline yet; must not claim a measured cause or completed optimization |

Implementation alone does not close a row. Acceptance requires matching behavior, relevant automated regression, and visual/state comparison. Large lists must remain paginated or virtualized, with bounded loading and image decoding. A test count alone does not establish UI parity or performance.
