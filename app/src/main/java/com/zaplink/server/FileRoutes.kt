package com.zaplink.server

import com.zaplink.transfer.FileNotAvailableException
import com.zaplink.transfer.FilePermissionException
import com.zaplink.transfer.FileRepository
import com.zaplink.transfer.OpenedFile
import com.zaplink.transfer.SharedFile
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** Bounded read buffer for streaming; files are never buffered whole. */
private const val StreamChunkBytes = 64 * 1024

@Serializable
internal data class FileListResponse(val files: List<SharedFile>)

/**
 * M2 file API:
 *
 * - `GET /api/v1/files` — JSON listing of shareable files.
 * - `GET /api/v1/files/{id}` — streamed download with Content-Length,
 *   safe Content-Disposition, MIME type, and HTTP Range support
 *   (206 Partial Content / 416 Range Not Satisfiable).
 *
 * Ids are opaque server-issued tokens; they are validated and
 * re-resolved by the [FileRepository], never treated as paths.
 */
internal fun Route.fileRoutes(fileRepository: FileRepository) {

    get("/api/v1/files") {
        call.respond(FileListResponse(fileRepository.listFiles()))
    }

    get("/api/v1/files/{id}") {
        val id = call.parameters["id"].orEmpty()
        val opened = try {
            fileRepository.open(id)
        } catch (e: FilePermissionException) {
            return@get call.respondText(
                "Permission denied.",
                status = HttpStatusCode.Forbidden,
            )
        } catch (e: FileNotAvailableException) {
            return@get call.respondText(
                "File not found.",
                status = HttpStatusCode.NotFound,
            )
        }
        opened.use { file -> respondFile(call, file) }
    }
}

private suspend fun respondFile(call: ApplicationCall, file: OpenedFile) {
    val total = file.sizeBytes
    val plan = parseRangeRequest(call.request.headers[HttpHeaders.Range], total)

    if (plan is ByteRangePlan.Unsatisfiable) {
        call.response.headers.append(HttpHeaders.ContentRange, "bytes */$total")
        call.respondText(
            "Range Not Satisfiable.",
            status = HttpStatusCode.RequestedRangeNotSatisfiable,
        )
        return
    }

    val (start, end) = when (plan) {
        is ByteRangePlan.Partial -> plan.firstByte to plan.lastByte
        ByteRangePlan.Full -> 0L to (total - 1).coerceAtLeast(-1L)
    }
    val length = (end - start + 1).coerceAtLeast(0L)

    call.response.headers.append(HttpHeaders.AcceptRanges, "bytes")
    call.response.headers.append(
        HttpHeaders.ContentDisposition,
        contentDispositionHeader(file.entry.name),
    )
    if (plan is ByteRangePlan.Partial) {
        call.response.headers.append(
            HttpHeaders.ContentRange,
            "bytes ${plan.firstByte}-${plan.lastByte}/$total",
        )
    }

    val status = if (plan is ByteRangePlan.Partial) {
        HttpStatusCode.PartialContent
    } else {
        HttpStatusCode.OK
    }
    val contentType = runCatching { ContentType.parse(file.entry.mimeType) }
        .getOrDefault(ContentType.Application.OctetStream)

    call.respondBytesWriter(
        contentType = contentType,
        status = status,
        contentLength = length,
    ) {
        // Blocking reads run on the IO dispatcher; writeFully provides
        // backpressure, so memory stays bounded regardless of file size.
        withContext(Dispatchers.IO) {
            val buffer = ByteArray(StreamChunkBytes)
            file.seek(start)
            var remaining = length
            while (remaining > 0) {
                val byteCount = minOf(buffer.size.toLong(), remaining).toInt()
                val read = file.read(buffer, 0, byteCount)
                if (read <= 0) break
                writeFully(buffer, 0, read)
                remaining -= read
            }
        }
    }
}

/**
 * Builds a safe `Content-Disposition: attachment` header with an
 * ASCII fallback and an RFC 5987/6266 UTF-8 encoded filename.
 * Control characters, quotes, backslashes, slashes and colons are
 * stripped from the fallback so a hostile file name cannot inject
 * header content or path separators.
 */
internal fun contentDispositionHeader(fileName: String): String {
    val ascii = fileName
        .filter { it.code in 32..126 && it !in "\"\\/:*" }
        .ifEmpty { "download" }
    return "attachment; filename=\"$ascii\"; filename*=UTF-8''${percentEncode(fileName)}"
}

/** RFC 5987 percent-encoding: everything outside unreserved chars. */
private fun percentEncode(value: String): String {
    val out = StringBuilder(value.length)
    for (byte in value.toByteArray(Charsets.UTF_8)) {
        val code = byte.toInt() and 0xFF
        val char = code.toChar()
        if (char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' || char in "-._~") {
            out.append(char)
        } else {
            out.append('%').append("%02X".format(code))
        }
    }
    return out.toString()
}
