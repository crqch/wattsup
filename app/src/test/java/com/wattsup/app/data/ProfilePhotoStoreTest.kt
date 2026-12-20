package com.wattsup.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ProfilePhotoStoreTest {

    @Test
    fun exportCropToCacheWritesSquare512AndCanBeImported() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.RED)

        val uri = ProfilePhotoStore.exportCropToCache(
            context = context,
            source = source,
            left = 50,
            top = 0,
            size = 200,
        )
        assertNotNull(uri)
        assertTrue(uri!!.startsWith("file:"))

        val decoded = ProfilePhotoStore.decode(context, uri)
        assertNotNull(decoded)
        assertEquals(ProfilePhotoStore.TARGET_SIZE, decoded!!.width)
        assertEquals(ProfilePhotoStore.TARGET_SIZE, decoded.height)
        assertTrue(Color.red(decoded.getPixel(256, 256)) > 180)

        val stored = ProfilePhotoStore.import(context, uri)
        assertNotNull(stored)
        assertTrue(stored!!.startsWith("avatar_"))
        assertNotNull(ProfilePhotoStore.fileFor(context, stored))
    }

    @Test
    fun decodeForCropReturnsFullWorkingResolution() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.GREEN)
        val dir = java.io.File(context.cacheDir, "profile_crop").apply { mkdirs() }
        val file = java.io.File(dir, "source.png")
        java.io.FileOutputStream(file).use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val decoded = ProfilePhotoStore.decodeForCrop(context, file.toURI().toString())
        assertNotNull(decoded)
        assertEquals(320, decoded!!.width)
        assertEquals(240, decoded.height)
    }
}
