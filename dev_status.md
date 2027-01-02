# Development Status

## Current milestone: M2 — file browsing and download (done, unverified on device)

Verified with `./gradlew assembleDebug testDebugUnitTest`
(`BUILD SUCCESSFUL`, 69 unit tests passing, including real CIO
HTTP integration tests on ephemeral ports against an in-memory
`FileCatalog`). On-device checks still needed: PC browser
browsing/downloading JPEG, MP4, APK and a large file, and
MediaStore/SAF behaviour with real grants.

### Implemented (M2)

- `transfer/` — pure, JVM-testable layer: `FileCatalog` /
  `SharedFile` / `FileOpenResult` (no paths or URIs exposed),
  opaque stable IDs (`media:<collection>:<rowId>`,
  `saf:<SHA-256 of content URI>`), HTTP Range parsing
  (`200`/`206`/`416`), MIME resolution, safe
  `Content-Disposition` (ASCII fallback + RFC 5987), 64 KiB
  bounded-chunk streaming with cancellation checks.
- `platform/` — `MediaStoreFileCatalog` (images/videos/audio/
  downloads via MediaStore, re-validated by row ID on open)
  plus user-picked SAF files with persisted read grants in
  `PickedFilesStore` (covers files outside MediaStore, e.g.
  `.apk`); granular `READ_MEDIA_*` permissions on API 33+,
  legacy `READ_EXTERNAL_STORAGE` below 33, never
  `MANAGE_EXTERNAL_STORAGE`. Permission state is surfaced in
  the dashboard; MainActivity requests permissions and runs
  the multi-document picker.
- `server/` — `GET /api/v1/files` (JSON listing) and
  `GET /api/v1/files/{id}` (streamed download with
  `Content-Length`, MIME, `Content-Disposition`, `Range`
  support; 404/403/503 JSON errors without leaking paths).
  Landing page (`GET /`) lists files with Download/View links.
  `EmbeddedServer` takes an optional `FileCatalog` defaulting
  to `EmptyFileCatalog`, keeping M1 callers and tests working.

### Not yet implemented (later milestones)

Uploads, authentication, discovery, foreground service,
clipboard sharing.

## Next milestone

M3 — file upload over the M1/M2 server (per project plan).
