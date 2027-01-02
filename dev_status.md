# Development Status

## Current milestone: M1 — embedded server (done, unverified on device)

Verified with `./gradlew assembleDebug testDebugUnitTest`
(`BUILD SUCCESSFUL`, 27 unit tests passing, including real CIO
HTTP integration tests on ephemeral ports). On-device / second-
device reachability still needs a manual check.

### Implemented

- `server/EmbeddedServer` — single Ktor CIO engine, idempotent
  `Mutex`-guarded `start()`/`stop()`, `StateFlow` status, bound
  port, local IPv4 address and last error; port conflicts report
  `ServerStatus.Error` instead of crashing; no `GlobalScope`.
- `server/ServerConfig` — default `0.0.0.0:8080` (all LAN
  interfaces), port `0` allowed for tests.
- `server/NetworkAddressProvider` — prefers site-local IPv4,
  needs no Android permission.
- `server/ZapLinkModule` — `GET /` landing page and
  `GET /api/v1/info` JSON (`ServerInfo`).
- `ui/dashboard/DashboardViewModel` + wired `DashboardScreen` —
  Start/Stop Sharing, reactive status, local IPv4 / LAN URL.
- Single `EmbeddedServer` owned lazily by `ZapLinkApp`.

### Not yet implemented (later milestones)

Uploads/downloads, authentication, discovery, foreground service,
clipboard sharing.

## Next milestone

M2 — file upload/download over the M1 server.
