package com.zaplink.transfer

/**
 * Fallback MIME resolution for files whose provider reports no (or a
 * generic) type. Kept as a small static map: no Android framework
 * dependency, so it is unit-testable on the JVM.
 */
internal object MimeTypes {

    private const val OCTET_STREAM = "application/octet-stream"

    private val byExtension: Map<String, String> = buildMap {
        put("jpg", "image/jpeg")
        put("jpeg", "image/jpeg")
        put("png", "image/png")
        put("gif", "image/gif")
        put("webp", "image/webp")
        put("heic", "image/heif")
        put("mp4", "video/mp4")
        put("m4v", "video/mp4")
        put("mkv", "video/x-matroska")
        put("webm", "video/webm")
        put("mp3", "audio/mpeg")
        put("m4a", "audio/mp4")
        put("aac", "audio/aac")
        put("flac", "audio/flac")
        put("opus", "audio/opus")
        put("apk", "application/vnd.android.package-archive")
        put("pdf", "application/pdf")
        put("zip", "application/zip")
        put("txt", "text/plain")
        put("csv", "text/csv")
        put("json", "application/json")
        put("xml", "application/xml")
    }

    /**
     * Returns the provider-declared type when it is meaningful,
     * otherwise guesses from the file extension, and finally falls
     * back to `application/octet-stream`.
     */
    fun resolve(declared: String?, fileName: String): String {
        val trimmed = declared?.trim()
        if (!trimmed.isNullOrBlank() && !trimmed.equals(OCTET_STREAM, ignoreCase = true)) {
            return trimmed
        }
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "")
            .lowercase()
        return byExtension[extension] ?: OCTET_STREAM
    }
}
