package com.zaplink.transfer

/**
 * Determines a MIME type from a file name (extension first) and,
 * failing that, a stored MIME type such as MediaStore's
 * `MIME_TYPE`. Unknown files fall back to
 * `application/octet-stream`. Never returns a value that is not a
 * syntactically valid `type/subtype` pair.
 */
object MimeTypeResolver {

    const val FALLBACK: String = "application/octet-stream"

    fun resolve(fileName: String, storedMimeType: String? = null): String {
        val byExtension = extensionToMime(fileName.substringAfterLast('.', ""))
        if (byExtension != null) return byExtension
        val stored = storedMimeType?.trim()?.lowercase()
        if (stored != null && MIME_REGEX.matches(stored)) return stored
        return FALLBACK
    }

    private fun extensionToMime(extension: String): String? =
        EXTENSIONS[extension.lowercase()]

    private val MIME_REGEX = Regex("""^[a-z0-9!#$&^_.+-]+/[a-z0-9!#$&^_.+-]+$""")

    private val EXTENSIONS: Map<String, String> = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "gif" to "image/gif",
        "webp" to "image/webp",
        "bmp" to "image/bmp",
        "avif" to "image/avif",
        "svg" to "image/svg+xml",
        "mp4" to "video/mp4",
        "webm" to "video/webm",
        "mkv" to "video/x-matroska",
        "mov" to "video/quicktime",
        "avi" to "video/x-msvideo",
        "3gp" to "video/3gpp",
        "mp3" to "audio/mpeg",
        "wav" to "audio/wav",
        "ogg" to "audio/ogg",
        "oga" to "audio/ogg",
        "flac" to "audio/flac",
        "m4a" to "audio/mp4",
        "apk" to "application/vnd.android.package-archive",
        "pdf" to "application/pdf",
        "zip" to "application/zip",
        "gz" to "application/gzip",
        "tar" to "application/x-tar",
        "txt" to "text/plain",
        "md" to "text/markdown",
        "json" to "application/json",
        "html" to "text/html",
        "htm" to "text/html",
        "css" to "text/css",
        "csv" to "text/csv",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
    )
}
