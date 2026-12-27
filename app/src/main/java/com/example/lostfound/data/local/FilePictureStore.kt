package com.example.lostfound.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.example.lostfound.data.PictureStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Keeps item pictures as JPEG files in the app's own storage (filesDir/pictures). Room stores only the path.
 * Every function that touches a file runs on Dispatchers.IO, so callers on the main thread are safe.
 */
class FilePictureStore(context: Context) : PictureStore {
    private val appContext = context.applicationContext
    private val dir: File get() = File(appContext.filesDir, "pictures").apply { mkdirs() }

    override suspend fun import(source: String): String = withContext(Dispatchers.IO) {
        val uri = Uri.parse(source)
        val resolver = appContext.contentResolver
        // First only the size, to pick a sample size that keeps the decoded bitmap small.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Not a picture: $source" }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_SIDE || bounds.outHeight / (sample * 2) >= MAX_SIDE) sample *= 2
        val decoded = resolver.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Could not read the picture")
        val rotation = runCatching {
            resolver.openInputStream(uri).use { stream -> if (stream == null) 0 else ExifInterface(stream).rotationDegrees }
        }.getOrDefault(0)
        val bitmap = scaleAndRotate(decoded, rotation)
        val file = newFile()
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        file.absolutePath
    }

    override suspend fun save(bytes: ByteArray): String = withContext(Dispatchers.IO) {
        val file = newFile()
        file.writeBytes(bytes)
        file.absolutePath
    }

    override suspend fun delete(path: String?) {
        if (path == null) return
        withContext(Dispatchers.IO) { File(path).delete() }
    }

    override fun exists(path: String?): Boolean = path != null && File(path).exists()

    private fun newFile() = File(dir, "${UUID.randomUUID()}.jpg")

    private fun scaleAndRotate(source: Bitmap, rotation: Int): Bitmap {
        val ratio = minOf(1f, MAX_SIDE.toFloat() / maxOf(source.width, source.height))
        if (ratio == 1f && rotation == 0) return source
        val matrix = Matrix().apply {
            postScale(ratio, ratio)
            if (rotation != 0) postRotate(rotation.toFloat())
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private companion object {
        /** The longest side of a stored picture, in pixels. */
        const val MAX_SIDE = 1280
        const val JPEG_QUALITY = 85
    }
}
