package com.tejaswi.stickerbatch.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderImageSourceTest {
    @Test
    fun acceptsImageMimeTypes() {
        assertTrue(FolderImageSource.isSupportedImageMimeType("image/png"))
        assertTrue(FolderImageSource.isSupportedImageMimeType("IMAGE/WEBP"))
    }

    @Test
    fun rejectsFoldersAndNonImages() {
        assertFalse(FolderImageSource.isSupportedImageMimeType(null))
        assertFalse(FolderImageSource.isSupportedImageMimeType("vnd.android.document/directory"))
        assertFalse(FolderImageSource.isSupportedImageMimeType("video/mp4"))
    }
}
