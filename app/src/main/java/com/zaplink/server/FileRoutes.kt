package com.zaplink.server

import com.zaplink.transfer.ContentDisposition
import com.zaplink.transfer.FileCatalog
import com.zaplink.transfer.FileIds
import com.zaplink.transfer.FileOpenResult
import com.zaplink.transfer.FileStreaming
import com.zaplink.transfer.HttpRange
import com.zaplink.transfer.SharedFile
import com.zaplink.transfer.parseHttpRange
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondOutputStream
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.io.IOException

/** JSON payload for `GET /api/v1/files`. Contains no paths or URIs. */
@kotlinx.serialization.Serializable
data class FileListResponse(
    val files: List<SharedFile>,
    val count: Int,
)

/** Error body for file endpoints. Never includes paths or URIs. */
@kotlinx.serialization.Serializable
data class ErrorResponse(
    val error: String,
    val message: String,
)

/**
 * Download endpoints (M2):
 *
 * - `GET /api/v1/files` lists shareable files as [SharedFile]s.
 * - `GET /api/v1/files/{id}` streams one file from its file
 *   descriptor, honouring `Range` (`200` / `206` / `416`).
 *
 * The `{id}` is an opaque [FileIds] identifier only; it is
 * validated by the [FileCatalog] against its authoritative source
 * before anything is opened.
 */
fun Route.filesRoutes(catalog: FileCatalog) {
    get("/api/v1/files") {
        val result = try {
            catalog.list()
        } catch (e: SecurityException) {
            call.respond(
                HttpStatusCode.Forbidden,
                ErrorResponse("permission_denied", "Media access has not been granted."),
            )
            return@get
        }
        val files = result.sortedBy { it.name.lowercase() }
        call.respond(FileListResponse(files = files, count = files.size))
    }

    get("/api/v1/files/{id}") {
        val id = call.parameters["id"].orEmpty()
        if (!FileIds.isSafeFileId(id)) {
            call.respondNotFound()
            return@get
        }
        val result = try {
            catalog.open(id)
        } catch (e: SecurityException) {
            FileOpenResult.PermissionDenied
        } catch (e: IOException) {
            FileOpenResult.Unavailable
        }
        when (result) {
            is FileOpenResult.Success -> serveFile(call, result)
            FileOpenResult.NotFound -> call.respondNotFound()
            FileOpenResult.PermissionDenied -> call.respond(
                HttpStatusCode.Forbidden,
                ErrorResponse("permission_denied", "Access to this file is not permitted."),
            )
            FileOpenResult.Unavailable -> call.respond(
                HttpStatusCode.ServiceUnavailable,
                ErrorResponse("unavailable", "This file could not be opened."),
            )
        }
    }
}

private suspend fun ApplicationCall.respondNotFound() {
    respond(HttpStatusCode.NotFound, ErrorResponse("not_found", "No file with this ID exists."))
}

private suspend fun serveFile(call: ApplicationCall, success: FileOpenResult.Success) {
    val file = success.file
    val range = parseHttpRange(call.request.headers[HttpHeaders.Range], file.size)
    if (range is HttpRange.Unsatisfiable) {
        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(HttpHeaders.ContentRange, "bytes */${file.size}")
        call.respond(
            HttpStatusCode.RequestedRangeNotSatisfiable,
            ErrorResponse("requested_range_not_satisfiable", "The requested range cannot be satisfied."),
        )
        return
    }

    val plan = when (range) {
        HttpRange.NoRange -> RangePlan(
            start = 0L,
            length = file.size,
            status = HttpStatusCode.OK,
            contentRange = null,
        )
        is HttpRange.Satisfiable -> RangePlan(
            start = range.start,
            length = range.length,
            status = HttpStatusCode.PartialContent,
            contentRange = "bytes ${range.start}-${range.endInclusive}/${file.size}",
        )
        HttpRange.Unsatisfiable -> error("handled above")
    }

    call.response.header(HttpHeaders.AcceptRanges, "bytes")
    call.response.header(HttpHeaders.ContentDisposition, ContentDisposition.build(file.name))
    if (plan.contentRange != null) call.response.header(HttpHeaders.ContentRange, plan.contentRange)
    try {
        call.respondOutputStream(
            contentType = safeContentType(file.mimeType),
            status = plan.status,
            contentLength = plan.length,
        ) {
            FileStreaming.copyRange(success.stream, this, plan.start, plan.length)
        }
    } finally {
        success.close()
    }
}

private fun safeContentType(mimeType: String): ContentType =
    runCatching { ContentType.parse(mimeType) }
        .getOrDefault(ContentType.Application.OctetStream)

private data class RangePlan(
    val start: Long,
    val length: Long,
    val status: HttpStatusCode,
    val contentRange: String?,
)
