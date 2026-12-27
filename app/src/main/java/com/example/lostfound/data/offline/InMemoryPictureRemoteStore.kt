package com.example.lostfound.data.offline

import com.example.lostfound.data.PictureRemoteStore
import java.io.File

/** The stand-in for Firebase Storage in offline mode and in tests: picture bytes in memory. */
class InMemoryPictureRemoteStore : PictureRemoteStore {

    private val lock = Any()
    private val files = mutableMapOf<String, ByteArray>()
    private var version = 0

    override suspend fun upload(ownerUid: String, remoteId: String, localPath: String): String {
        val bytes = File(localPath).takeIf { it.exists() }?.readBytes() ?: ByteArray(0)
        val path = pathOf(ownerUid, remoteId)
        return synchronized(lock) {
            files[path] = bytes
            version++
            "$SCHEME$path?v=$version"
        }
    }

    override suspend fun download(ownerUid: String, remoteId: String): ByteArray {
        val path = pathOf(ownerUid, remoteId)
        return synchronized(lock) { files[path] } ?: throw NoSuchElementException("No picture at $path")
    }

    override suspend fun delete(ownerUid: String, remoteId: String) {
        synchronized(lock) { files.remove(pathOf(ownerUid, remoteId)) }
    }

    /** Whether a picture is stored for this item (for tests). */
    fun has(ownerUid: String, remoteId: String): Boolean = synchronized(lock) { pathOf(ownerUid, remoteId) in files }

    private fun pathOf(ownerUid: String, remoteId: String) = "users/$ownerUid/items/$remoteId.jpg"

    private companion object {
        const val SCHEME = "memory://"
    }
}
