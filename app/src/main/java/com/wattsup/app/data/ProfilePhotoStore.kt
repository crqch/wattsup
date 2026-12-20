package com.wattsup.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream

/**
 * Local profile-picture storage. Picked images are copied and downscaled into the app's private
 * files directory so they survive the temporary picker URI permission and never leave the phone.
 */
object ProfilePhotoStore {
    private const val DIR = "profile"
    private const val PREFIX = "avatar_"
    const val TARGET_SIZE = 512

    // Small in-memory cache so returning from a workout detail never flashes the monogram while
    // the same profile picture decodes again.
    private val bitmapCache = object : LinkedHashMap<String, Bitmap>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > 4
    }

    fun cachedBitmap(ref: String): Bitmap? = synchronized(bitmapCache) {
        if (ref.isBlank()) null else bitmapCache[ref]
    }

    private fun cacheBitmap(ref: String, bitmap: Bitmap) {
        if (ref.isBlank()) return
        synchronized(bitmapCache) { bitmapCache[ref] = bitmap }
    }

    private fun forgetBitmap(ref: String) {
        if (ref.isBlank()) return
        synchronized(bitmapCache) { bitmapCache.remove(ref) }
    }

    fun fileFor(context: Context, ref: String): File? {
        if (ref.isBlank() || ref.contains('/') || ref.contains(':')) return null
        return File(File(context.filesDir, DIR), ref).takeIf { it.isFile }
    }

    /**
     * Imports a picked `content://` (or `file://`) image and returns the stored filename. An
     * already-stored filename is returned unchanged. Call from an IO dispatcher.
     */
    fun import(context: Context, source: String): String? {
        val trimmed = source.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith(PREFIX) && fileFor(context, trimmed) != null) return trimmed
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        if (uri.scheme.isNullOrBlank()) return null
        return runCatching {
            val bitmap = decodeUri(context, uri, TARGET_SIZE) ?: return null
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val name = "$PREFIX${System.currentTimeMillis()}.jpg"
            FileOutputStream(File(dir, name)).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            }
            cacheBitmap(name, bitmap)
            cacheBitmap(trimmed, bitmap)
            name
        }.getOrNull()
    }

    /** Deletes a stored picture; safe to call with blank or already-missing references. */
    fun delete(context: Context, ref: String) {
        forgetBitmap(ref)
        fileFor(context, ref)?.delete()
    }

    /** Decodes a stored filename or picked URI into a downscaled bitmap; null when unavailable. */
    fun decode(context: Context, ref: String, maxSize: Int = TARGET_SIZE): Bitmap? {
        if (ref.isBlank()) return null
        cachedBitmap(ref)?.let { return it }
        val decoded = runCatching {
            val stored = fileFor(context, ref)
            when {
                stored != null -> decodeFile(stored, maxSize)
                ref.startsWith("content:") || ref.startsWith("file:") ->
                    decodeUri(context, Uri.parse(ref), maxSize)
                else -> null
            }
        }.getOrNull() ?: return null
        cacheBitmap(ref, decoded)
        return decoded
    }

    private fun decodeUri(context: Context, uri: Uri, maxSize: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                if (width > maxSize || height > maxSize) {
                    val scale = maxSize.toFloat() / maxOf(width, height).toFloat()
                    decoder.setTargetSize(
                        (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        }
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize)
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun decodeFile(file: File, maxSize: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            val source = ImageDecoder.createSource(file)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                if (width > maxSize || height > maxSize) {
                    val scale = maxSize.toFloat() / maxOf(width, height).toFloat()
                    decoder.setTargetSize(
                        (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1),
                    )
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSize)
        }
        return BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun sampleSize(width: Int, height: Int, maxSize: Int): Int {
        var sample = 1
        var w = width.coerceAtLeast(1)
        var h = height.coerceAtLeast(1)
        while (w / 2 >= maxSize || h / 2 >= maxSize) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }
}
