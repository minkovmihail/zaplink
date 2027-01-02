package com.zaplink.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MimeTypeResolverTest {

    @Test
    fun knownExtensionsResolve() {
        assertEquals("image/jpeg", MimeTypeResolver.resolve("photo.JPG"))
        assertEquals("image/jpeg", MimeTypeResolver.resolve("photo.jpeg"))
        assertEquals("image/png", MimeTypeResolver.resolve("photo.png"))
        assertEquals("video/mp4", MimeTypeResolver.resolve("clip.mp4"))
        assertEquals("audio/mpeg", MimeTypeResolver.resolve("song.mp3"))
        assertEquals(
            "application/vnd.android.package-archive",
            MimeTypeResolver.resolve("app.apk"),
        )
        assertEquals("application/pdf", MimeTypeResolver.resolve("doc.pdf"))
    }

    @Test
    fun extensionWinsOverStoredMimeType() {
        assertEquals("image/png", MimeTypeResolver.resolve("photo.png", "image/jpeg"))
    }

    @Test
    fun validStoredMimeTypeUsedWhenExtensionUnknown() {
        assertEquals("video/x-matroska", MimeTypeResolver.resolve("clip.mkv2", "video/x-matroska"))
        assertEquals("image/jpeg", MimeTypeResolver.resolve("photo", "IMAGE/JPEG"))
    }

    @Test
    fun unknownOrInvalidFallsBackToOctetStream() {
        assertEquals("application/octet-stream", MimeTypeResolver.resolve("file.xyz"))
        assertEquals("application/octet-stream", MimeTypeResolver.resolve("file"))
        assertEquals("application/octet-stream", MimeTypeResolver.resolve("file.xyz", "not-a-mime"))
        assertEquals("application/octet-stream", MimeTypeResolver.resolve("file.xyz", ""))
        assertEquals("application/octet-stream", MimeTypeResolver.resolve("file.xyz", "text/"))
    }
}

class ContentDispositionTest {

    @Test
    fun plainAsciiName() {
        assertEquals(
            """attachment; filename="photo.jpg"; filename*=UTF-8''photo.jpg""",
            ContentDisposition.build("photo.jpg"),
        )
    }

    @Test
    fun pathTraversalIsReducedToSingleSegment() {
        val header = ContentDisposition.build("../../etc/passwd")
        assertTrue(header.contains("""filename="passwd""""))
        assertFalse(header.contains("/"))
        assertFalse(header.contains("\\"))
    }

    @Test
    fun quotesAndControlCharactersAreSanitised() {
        val header = ContentDisposition.build("evil\"\nname.jpg")
        assertFalse(header.substringBefore("filename*").contains("\n"))
        assertEquals(2, header.count { it == '"' })
    }

    @Test
    fun nonAsciiNameUsesRfc5987Encoding() {
        val header = ContentDisposition.build("café.jpg")
        assertTrue(header.contains("""filename="caf_.jpg""""))
        assertTrue(header.contains("filename*=UTF-8''caf%C3%A9.jpg"))
    }

    @Test
    fun blankNameFallsBackToDownload() {
        assertTrue(ContentDisposition.build("  ").contains("""filename="download""""))
    }
}

class FileIdsTest {

    @Test
    fun mediaIdRoundTrips() {
        val id = FileIds.mediaId("images", 42)
        assertEquals("media:images:42", id)
        assertEquals(FileIds.MediaId("images", 42), FileIds.parseMediaId(id))
    }

    @Test
    fun parseMediaIdRejectsMalformedIds() {
        for (bad in listOf(
            "", "media:images:0", "media:images:-1", "media:unknown:1",
            "media:images:abc", "media:images:", "media::1", "../etc/passwd",
            "media:images:99999999999999999999", "/storage/emulated/0/photo.jpg",
            "saf:abc", "media:IMAGES:1", "media:images:1:2",
        )) {
            assertNull("expected null for '$bad'", FileIds.parseMediaId(bad))
        }
    }

    @Test
    fun safIdIsStableOpaqueDigest() {
        val uri = "content://media/external/downloads/123"
        val id = FileIds.safIdFor(uri)
        assertTrue(id.startsWith("saf:"))
        assertEquals(id, FileIds.safIdFor(uri))
        assertFalse(id.contains(uri))
        assertFalse(id.contains("/"))
        assertEquals(4 + 64, id.length)
    }

    @Test
    fun isSafeFileIdRejectsPathsAndControls() {
        assertTrue(FileIds.isSafeFileId("media:images:1"))
        assertTrue(FileIds.isSafeFileId("saf:0123456789abcdef"))
        assertFalse(FileIds.isSafeFileId(""))
        assertFalse(FileIds.isSafeFileId("  "))
        assertFalse(FileIds.isSafeFileId("../secret"))
        assertFalse(FileIds.isSafeFileId("a\\b"))
        assertFalse(FileIds.isSafeFileId("a\nb"))
    }
}

class FileSizeFormatterTest {

    @Test
    fun formatsBytesAndUnits() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("512 B", formatFileSize(512))
        assertEquals("1.0 KiB", formatFileSize(1024))
        assertEquals("1.5 KiB", formatFileSize(1536))
        assertEquals("1023 KiB", formatFileSize(1023 * 1024))
        assertEquals("1.0 MiB", formatFileSize(1024 * 1024))
        assertEquals("2.5 MiB", formatFileSize((2.5 * 1024 * 1024).toLong()))
        assertEquals("1.0 GiB", formatFileSize(1024L * 1024 * 1024))
    }
}
