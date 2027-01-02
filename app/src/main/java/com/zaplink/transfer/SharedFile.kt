package com.zaplink.transfer

import kotlinx.serialization.Serializable

/**
 * Metadata for one file that can be listed and downloaded over
 * HTTP, without exposing any filesystem path or Android content
 * URI.
 *
 * [id] is a stable, opaque, server-generated identifier (see
 * [FileIds]) that is only meaningful to the [FileCatalog] which
 * issued it. [size] is in bytes. [lastModified] is epoch seconds
 * when the source provides it, otherwise `null`.
 */
@Serializable
data class SharedFile(
    val id: String,
    val name: String,
    val size: Long,
    val mimeType: String,
    val lastModified: Long? = null,
)
