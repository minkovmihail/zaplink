# Engineering Rules

## Kotlin Best Practices

1. **Write production-quality Kotlin**
   - Follow Kotlin coding conventions
   - Use meaningful variable and function names
   - Keep functions focused and small
   - Use `internal` for package-private visibility

2. **Prefer suspend functions and structured concurrency**
   - Never mix suspend and blocking code
   - Use `coroutineScope` or `supervisorScope` for parallel operations
   - Use `withContext(Dispatchers.IO)` for I/O operations

3. **Never use GlobalScope**
   - Always tie coroutines to a lifecycle or scope
   - Use `viewModelScope` in ViewModels
   - Use `lifecycleScope` in Activities/Fragments
   - Use custom scopes for services

4. **All large-file operations must stream**
   - Use `InputStream` and `OutputStream` directly
   - Buffer in fixed-size chunks (64KB-128KB)
   - Never use `readBytes()` or `toByteArray()` for large files

5. **Use bounded buffers**
   - For queues: `Channel` with capacity limit
   - For lists: prefer `ArrayDeque` over `ArrayList`
   - Avoid unbounded collections

## Threading & Performance

6. **Never block the Android main thread**
   - All disk I/O in background threads
   - All network I/O in background threads
   - All CPU-intensive operations in background threads

7. **Handle cancellation correctly**
   - Check `isActive` in loops
   - Use `ensureActive()` in critical sections
   - Cancel children when parent cancels
   - Clean up resources on cancellation

8. **Handle network disconnections**
   - Retry transient failures with backoff
   - Timeout long operations
   - Handle `SocketTimeoutException`
   - Notify user of permanent failures

## Security

9. **Validate external input**
   - Validate all HTTP request parameters
   - Validate file names and paths
   - Validate content types
   - Reject files with unsafe names

10. **Never trust uploaded filenames**
    - Sanitize all user-provided filenames
    - Generate server-side file IDs
    - Store files in secure locations

11. **Never expose unauthenticated file access**
    - All endpoints require device authentication
    - No public file URLs
    - Use time-limited tokens for file access

12. **Never store secrets in logs**
    - Redact sensitive information
    - Use secure logging for security events
    - Log at appropriate level (INFO, WARNING, ERROR)

## Android Best Practices

13. **Avoid unnecessary permissions**
    - Only request permissions needed for current milestone
    - Document why each permission is needed
    - Request permissions at runtime when possible

14. **Follow Android lifecycle rules**
    - Observe lifecycle in Activities/Fragments
    - Use `repeatOnLifecycle` for Flow collections
    - Clean up in `onDestroy` or `onCleared`

15. **Use Material 3 Compose components**
    - Follow Material Design guidelines
    - Use theming consistently
    - Prefer composables over Views

## Code Quality

16. **Avoid unnecessary abstractions and overengineering**
    - Solve the current problem only
    - Don't anticipate future needs
    - Keep it simple

17. **Write tests for important business logic**
    - Test edge cases
    - Test error handling
    - Test concurrency scenarios
    - Test security validation

## File Operations

### Do
- Stream files in chunks
- Use `FileInputStream` and `FileOutputStream`
- Validate file sizes before processing
- Clean up temporary files
- Handle `OutOfMemoryError` gracefully

### Don't
- Load entire files into memory
- Use `Files.readAllBytes()`
- Buffer more than 1MB at once
- Trust user-provided file paths
- Store files in world-writable locations
