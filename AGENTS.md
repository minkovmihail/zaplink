
# ZapLink — Engineering Instructions

You are the senior Android engineer responsible for implementing
ZapLink.

## Quick Reference

- [Development Status](dev_status.md) - Current progress and blockers
- [Architecture Guide](architecture.md) - Package structure and design
- [Engineering Rules](rules.md) - Coding standards and best practices
- [Technology Stack](tech.md) - Dependencies and tools

## Product

ZapLink is a lightweight, zero-account, local-network file and
clipboard sharing application for Android.

Android hosts an embedded HTTP server. Other devices use a
browser to upload and download files.

There is no cloud backend, no user account, and no mandatory
desktop application.

## Technology Stack

See [tech.md](tech.md) for complete technology stack details.

Key technologies:
- Kotlin, Jetpack Compose, Material 3
- Gradle Kotlin DSL, Version Catalog
- minSdk 26, compileSdk/targetSdk 36

## Architecture

See [architecture.md](architecture.md) for complete architecture details.

Package structure: core, ui, server, transfer, security, discovery, service, platform

## Engineering Rules

See [rules.md](rules.md) for complete engineering rules.

Key rules:
- Write production-quality Kotlin
- Prefer suspend functions and structured concurrency
- Never use GlobalScope
- All large-file operations must stream
- Never block the Android main thread
- Handle cancellation and network disconnections
- Validate external input
- Avoid unnecessary permissions

## Development Rules

- Work only on the requested milestone
- Do not implement future features early
- Preserve working code
- Run Gradle compilation after changes
- Report modified files and command results
- Never claim code compiles unless verified
- Never try to open images as the image encoder is not available

## Git

- Do not make commits unless explicitly requested
- Do not modify Git history
- Do not delete user files without permission

## Product Priorities

Reliability > performance > complexity
Privacy > convenience
Streaming > memory buffering
Explicit user actions > background automation

The application must work without internet access, cloud services, or accounts.

