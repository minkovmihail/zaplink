# Architecture Guide

## Overview

ZapLink uses a package-based separation within a single Android application module.

## Package Structure

```
com.zaplink
├── core               # Core utilities and base classes
├── ui                 # UI components and screens
│   ├── theme           # Theme and styling
│   └── dashboard       # Main dashboard screen
├── server             # HTTP server implementation
├── transfer           # File transfer logic
├── security           # Security and encryption
├── discovery          # Network discovery
├── service            # Android services
└── platform           # Platform-specific code
```

## Package Responsibilities

### core
- Base exceptions and error handling
- Extensions and utilities
- Constants and enums
- Logging (secure logging only)

### ui
- Composable functions
- UI state management
- Navigation
- Theming
- Dashboard and all screens

### server
- Ktor server setup
- Route definitions
- Request/response handling
- File upload/download endpoints

### transfer
- Transfer protocols
- File chunking and streaming
- Progress tracking
- Transfer state management

### security
- Encryption/decryption
- Key management
- Data validation
- Input sanitization
- Security policies

### discovery
- Network service discovery
- Device detection
- Connection management

### service
- Android foreground services
- Service lifecycle management
- Binder interfaces

### platform
- Platform-specific code
- File system operations
- Permissions handling
- Storage access framework

## Design Principles

### Separation of Concerns
- UI should not depend on server implementation
- Transfer logic should be independent of networking
- Security should be a cross-cutting concern

### Dependency Direction
Dependencies flow from higher-level packages to lower-level ones:
- UI → Transfer → Server → Security
- UI → Discovery → Server

### Data Flow
- UI updates state via ViewModel (or similar)
- State changes trigger Flow emissions
- Flows are collected in composables
- All file operations stream, never load entirely

## Networking Architecture

### Server
- Single embedded HTTP server per app instance
- CIO engine for production
- No WebSocket initially (M0-M2)
- REST-like endpoints for file operations

### Client (Future)
- No dedicated client app
- Browser-based client
- Simple HTTP requests

## File Handling

### Streaming
All file operations must:
1. Never load entire files into memory
2. Use InputStream/OutputStream directly
3. Buffer in fixed-size chunks (64KB-128KB)
4. Respect cancellation via CoroutineScope

### Storage
- Use Android Storage Access Framework
- Respect scoped storage
- No direct external storage access
- Temporary files cleaned up automatically

## Testing Strategy

### Unit Tests
- Pure Kotlin tests in `*Test.kt`
- Mock dependencies when needed
- Test business logic, not Android framework

### Integration Tests
- Test module interactions
- Mock Android framework components

### UI Tests
- Test composable rendering
- Test basic user flows
- Use Compose Test framework

### Not Automated
- Emulator testing (manual)
- Device compatibility (manual)
- Performance testing (manual)
