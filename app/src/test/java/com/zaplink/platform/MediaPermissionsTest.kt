package com.zaplink.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaPermissionsTest {

    @Test
    fun api33AndAboveUseGranularMediaPermissions() {
        assertEquals(
            listOf(
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO",
            ),
            MediaPermissions.requiredPermissions(33),
        )
        assertEquals(
            MediaPermissions.requiredPermissions(33),
            MediaPermissions.requiredPermissions(36),
        )
    }

    @Test
    fun belowApi33UsesLegacyExternalStorageOnly() {
        assertEquals(
            listOf("android.permission.READ_EXTERNAL_STORAGE"),
            MediaPermissions.requiredPermissions(32),
        )
        assertEquals(
            listOf("android.permission.READ_EXTERNAL_STORAGE"),
            MediaPermissions.requiredPermissions(26),
        )
    }

    @Test
    fun neverRequestsAllFilesAccess() {
        for (sdk in listOf(26, 29, 32, 33, 36)) {
            assertFalse(MediaPermissions.requiredPermissions(sdk).contains("android.permission.MANAGE_EXTERNAL_STORAGE"))
        }
    }

    @Test
    fun hasAllPermissionsRequiresEveryPermission() {
        val required = MediaPermissions.requiredPermissions(33)
        assertTrue(MediaPermissions.hasAllPermissions(required, required.toSet()))
        assertFalse(MediaPermissions.hasAllPermissions(required, setOf(required.first())))
        assertFalse(MediaPermissions.hasAllPermissions(required, emptySet()))
    }
}
