# Server 3.11 mobile compatibility review

Confirmed official v3.11.0 release, commit17ffd73, reviewed2026-12-01. Source: https://github.com/bookorbit/bookorbit/releases/tag/v3.11.0

Required follow-up, not yet accepted:
- Personal half-star ratings: remove metadata permission requirement only where server capabilities support personal ratings; retain older-server behavior and pending-sync value precision.
- Read-only libraries: deletion can remove records only, so current permanent-file deletion confirmation must become capability/library aware. Disable unsupported file-changing actions.
- Request fulfilment uploads: validate format/size/multi-book errors, then follow import status; no production test uploads.
- Series volumes/chapters/issues and run ordering: preserve new metadata and display labels rather than assuming every index is a volume.
- Smart Scope narrator/story-arc/gap rules and template import need native compatibility review.
- History for deleted files/books must retain sessions and support authorized removal; chart navigation should preserve library context.
- Comic/DjVu page notes and EPUB obfuscated-font HTTP regression need coverage.

Web-only visual changes and Apple Watch/iOS-only integrations are not Android implementation evidence. No server/SPK changes made by this client task.

Authoritative local v3.11.0 tag inspection: book.controller.ts PATCH books/:id/personal-rating has ordinary session authorization, separate from metadata permission. UpdatePersonalRatingDto accepts PERSONAL_RATING_VALUES. BookCard/BookDetail ratingExact is fractional personal value with rating fallback. Implement via separate DTO/path; do not relax authorization on old metadata rating endpoint.

Feature negotiation confirmed from v3.11.0 packages/types/src/app-info.ts: AppInfoResponse.features includes personal-book-rating and half-star-ratings. Use feature flags, not version-string guessing, to select personal endpoint and half-star editor. Library readOnly and BookDetail.libraryReadOnly are optional for older servers.

Personal rating protocol scaffolding implemented: AppInfo.features, BookCard/BookDetail.ratingExact, PersonalRatingRequest(Double?) and separate PATCH route; validation rejects nonfinite/out-of-range/non-step values. Full/F-Droid JVM passed /tmp/bookorbit-personal-rating-contract.log. UI permissions/editor and fractional offline queue not yet connected; feature must not be claimed complete.
