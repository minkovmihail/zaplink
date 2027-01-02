package com.zaplink.platform

import android.content.Context
import android.net.Uri

/**
 * Remembers content URIs the user explicitly picked through the
 * Storage Access Framework picker, together with their
 * persistable read grants. This is the "user-selected file
 * access" for files MediaStore does not cover (for example
 * `.apk` files) — no broad storage permission is needed.
 *
 * Stored as a plain `StringSet` in SharedPreferences: M2 has no
 * database, and the set is expected to stay small.
 */
class PickedFilesStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** All picked URIs, in no guaranteed order. */
    fun all(): List<Uri> =
        preferences.getStringSet(KEY_URIS, emptySet()).orEmpty()
            .mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }

    fun add(uri: Uri) {
        val updated = all().map { it.toString() }.toMutableSet()
        updated += uri.toString()
        preferences.edit().putStringSet(KEY_URIS, updated).apply()
    }

    fun remove(uri: Uri) {
        val updated = all().map { it.toString() }.toMutableSet()
        updated -= uri.toString()
        preferences.edit().putStringSet(KEY_URIS, updated).apply()
    }

    fun contains(uri: Uri): Boolean = uri.toString() in all().map { it.toString() }

    companion object {
        const val PREFS_NAME: String = "zaplink_picked_files"
        const val KEY_URIS: String = "uris"
    }
}
