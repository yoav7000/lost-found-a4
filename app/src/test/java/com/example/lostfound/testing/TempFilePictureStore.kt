package com.example.lostfound.testing

import com.example.lostfound.data.PictureStore
import java.io.File
import java.nio.file.Files

/**
 * A [PictureStore] on real files in a temporary folder. "Importing" a source writes the source text as the
 * file's bytes, so a test can follow a picture's bytes through upload and download.
 */
class TempFilePictureStore : PictureStore {
    private val dir: File = Files.createTempDirectory("pictures").toFile()
    private var count = 0

    override suspend fun import(source: String): String = save(source.toByteArray())

    override suspend fun save(bytes: ByteArray): String {
        val file = File(dir, "picture-${++count}.jpg")
        file.writeBytes(bytes)
        return file.absolutePath
    }

    override suspend fun delete(path: String?) {
        if (path != null) File(path).delete()
    }

    override fun exists(path: String?): Boolean = path != null && File(path).exists()

    fun bytesOf(path: String): ByteArray = File(path).readBytes()
}
