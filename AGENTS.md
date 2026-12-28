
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

