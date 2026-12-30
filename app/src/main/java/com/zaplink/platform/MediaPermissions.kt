package com.zaplink.platform

import android.Manifest
import android.os.Build

/**
 * The media permissions ZapLink needs to browse user-visible media
 * through MediaStore — nothing broader.
 *
 * - API 33+: the granular `READ_MEDIA_*` permissions.
 * - API ≤ 32: `READ_EXTERNAL_STORAGE` (the media-read permission on
 *   those releases; capped via `android:maxSdkVersion` in the manifest).
 *
 * Broad storage access (`MANAGE_EXTERNAL_STORAGE` / all-files access)
 * is deliberately never requested: MediaStore covers media, and the
 * system file picker (SAF) covers everything else the user wants to
 * share, one explicit pick at a time.
 */
fun requiredMediaPermissions(): List<String> = when {
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> listOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
    )
    else -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}
