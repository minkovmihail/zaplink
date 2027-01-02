package com.zaplink.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Which media permissions M2 needs, per Android version.
 *
 * Android 13+ (API 33) uses granular `READ_MEDIA_*` permissions
 * instead of broad storage access. Older versions fall back to
 * `READ_EXTERNAL_STORAGE` (scoped storage still applies from
 * API 29). `MANAGE_EXTERNAL_STORAGE` ("all files access") is
 * never requested. Permission strings are literals so the
 * mapping stays unit-testable on the JVM.
 */
object MediaPermissions {

    const val READ_MEDIA_IMAGES: String = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VIDEO: String = "android.permission.READ_MEDIA_VIDEO"
    const val READ_MEDIA_AUDIO: String = "android.permission.READ_MEDIA_AUDIO"
    const val READ_EXTERNAL_STORAGE: String = "android.permission.READ_EXTERNAL_STORAGE"

    fun requiredPermissions(sdkInt: Int): List<String> =
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            listOf(READ_MEDIA_IMAGES, READ_MEDIA_VIDEO, READ_MEDIA_AUDIO)
        } else {
            listOf(READ_EXTERNAL_STORAGE)
        }

    fun hasAllPermissions(required: List<String>, granted: Set<String>): Boolean =
        required.all { it in granted }
}

/** Checks the current grant state of the media permissions. */
class MediaPermissionChecker(context: Context) {

    private val appContext: Context = context.applicationContext

    fun requiredPermissions(): List<String> =
        MediaPermissions.requiredPermissions(Build.VERSION.SDK_INT)

    fun isGranted(permission: String): Boolean =
        appContext.packageManager.checkPermission(
            permission,
            appContext.packageName,
        ) == PackageManager.PERMISSION_GRANTED

    fun isAllGranted(): Boolean =
        MediaPermissions.hasAllPermissions(
            required = requiredPermissions(),
            granted = requiredPermissions().filter { isGranted(it) }.toSet(),
        )
}
