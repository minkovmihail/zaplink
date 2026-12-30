
# ZapLink — Engineering Instructions

You are the senior Android engineer responsible for implementing
ZapLink.

## Product

ZapLink is a lightweight, zero-account, local-network file and
clipboard sharing application for Android.

Android hosts an embedded HTTP server. Other devices use a
browser to upload and download files.

There is no cloud backend, no user account, and no mandatory
desktop application.

## Technology

- Kotlin
- Jetpack Compose
- Material 3
- Gradle Kotlin DSL
- Gradle version catalog
- minSdk 26
- compileSdk 36
- targetSdk 36
- Ktor Server with CIO
- Kotlin Coroutines and Flow
- Kotlinx Serialization
- Manual dependency injection initially

Use stable compatible dependency versions. Do not use
unnecessary alpha, beta, or snapshot dependencies.

## Architecture

Use package-based separation inside one Android application
module initially.

Packages:

- core
- ui
- server
- transfer
- security
- discovery
- service
- platform

Do not create additional Gradle modules without explicit
approval.

Keep networking, transfer logic, storage, and UI independent.

## Engineering Rules

1. Write production-quality Kotlin.
2. Prefer suspend functions and structured concurrency.
3. Never use GlobalScope.
4. Never load entire files into memory.
5. All large-file operations must stream.
6. Use bounded buffers.
7. Never block the Android main thread.
8. Handle cancellation correctly.
9. Handle network disconnections.
10. Validate external input.
11. Never trust uploaded filenames.
12. Never expose unauthenticated file access.
13. Never store secrets in logs.
14. Avoid unnecessary permissions.
15. Follow Android lifecycle rules.
16. Use Material 3 Compose components.
17. Avoid unnecessary abstractions and overengineering.
18. Write tests for important business logic.

## Development Rules

Work only on the requested milestone.

Do not implement features belonging to future milestones.

Before editing, inspect the existing repository.

Preserve working code.

You can ask me clarifying questions at any time.

Do not run emulator. If we need to test something on an emulator, give the user instructions what to test.

After implementation:

- Run Gradle compilation.
- Run relevant unit tests.
- Fix errors introduced by your changes.
- Report all modified and created files.
- Report commands executed and their actual results.
- Mention anything that remains incomplete.

Never claim that code compiles or tests pass unless
you actually executed the corresponding commands.

Do not rewrite the entire project to implement a small feature.

## Git

Do not make commits unless explicitly requested.

Do not modify Git history.

Do not delete user files without permission.

## Product priorities

Reliability > performance > complexity.

Privacy > convenience.

Streaming > memory buffering.

Explicit user actions > background automation.

The application must work without internet access,
cloud services, or accounts.

## Verified facts & lessons (Phase 2 debugging)

- Android throws `NetworkOnMainThreadException` for any socket
  I/O on the main thread (default since API 11, independent of
  StrictMode). Any blocking network call reached from a
  `viewModelScope.launch` coroutine (Main dispatcher) must be
  wrapped in `withContext(Dispatchers.IO)`. This silently produced
  the "Server did not begin listening on port 8080" false negative
  until `ServerViewModel.startSharing()/stopSharing()` were fixed.
- Ktor 3.6.3 CIO: `embeddedServer(...).start(wait = false)`
  blocks internally (`runBlocking`) until the server socket is
  actually bound. If it returns without throwing, the port is live.
  `EmbeddedServer.isListening()` is a defensive probe returning
  `Result<Unit>`; its failure cause is chained into
  `ServerStartFailedException` and surfaced via
  `ServerStatus.errorMessage`. Never swallow probe exceptions with
  a bare `runCatching { ... }.isSuccess` again.
- The UI's only diagnostic channel is `ServerStatus.errorMessage`
  (`ServerViewModel` discards the `Result` from `start()`). Route
  user-visible diagnostics through the status flow.
- Desktop JVM unit tests (`testDebugUnitTest`) do NOT enforce
  main-thread network restrictions, so Main-thread I/O bugs and
  ANR/jank are invisible there. They must be caught by review or
  device testing, not by the JVM suite.
- `EmbeddedServerTest` patterns: dynamic ports via
  `ServerSocket(0)`; the probe-failure path is forced
  deterministically by binding the server to loopback alias
  `127.0.0.2` (the probe targets `127.0.0.1`, so the connection is
  refused). Works on Linux/macOS/Windows loopback semantics.
- Emulator note: an in-process probe to `127.0.0.1` reaches the
  app's own server; the `10.0.2.2` alias only matters for
  client-to-host access from the emulator, never for self-probes.
- The working tree may contain the user's own uncommitted changes
  (e.g. `.gitignore`, `opencode.json`, `package-lock.json`).
  Leave them untouched; never commit or revert them without being
  asked.

## Verified facts & lessons (M2 file API)

- `java.io.RandomAccessFile` has NO `(FileDescriptor, String)`
  constructor (not in the Android SDK, not in standard Java). To get
  random access over a content-URI fd:
  `FileInputStream(descriptor.fileDescriptor).channel` →
  `FileChannel`. Closing the FileChannel closes the underlying stream
  and fd; the `ParcelFileDescriptor` wrapper is then abandoned on
  purpose (never close both).
- Ktor 3.6.3 names the 416 status
  `HttpStatusCode.RequestedRangeNotSatisfiable` (not
  `RangeNotSatisfiable`).
- Ktor 3 client test APIs verified via javap:
  `io.ktor.client.request.header` (request builder),
  `io.ktor.client.statement.readRawBytes` (binary body),
  `ByteWriteChannel.writeFully(bytes, offset, length)` (streaming).
- MediaStore `_id` is per-collection, so shared-file ids carry a
  collection prefix (`img:`/`vid:`/`aud:`); SAF ids are
  `usr:` + SHA-256(uri) prefix. Client-supplied ids are always
  re-validated server-side, never treated as paths.

