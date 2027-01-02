package com.zaplink.transfer

/**
 * Human-readable byte sizes for the browser landing page.
 * Pure formatting: no I/O, no Android types.
 */
fun formatFileSize(size: Long): String {
    if (size < 0L) return "0 B"
    if (size < 1024L) return "$size B"
    val units = listOf("KiB", "MiB", "GiB", "TiB")
    var value = size.toDouble()
    var unitIndex = -1
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    return if (value >= 100.0) {
        "${value.toLong()} ${units[unitIndex]}"
    } else {
        "${"%.1f".format(value)} ${units[unitIndex]}"
    }
}
