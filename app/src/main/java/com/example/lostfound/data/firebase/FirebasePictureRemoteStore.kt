package com.example.lostfound.data.firebase

import android.net.Uri
import com.example.lostfound.data.PictureRemoteStore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import java.io.File

/** Item pictures in Firebase Storage, at users/{uid}/items/{remoteId}.jpg. */
class FirebasePictureRemoteStore(private val storage: FirebaseStorage) : PictureRemoteStore {

    private fun ref(ownerUid: String, remoteId: String) =
        storage.reference.child("users").child(ownerUid).child("items").child("$remoteId.jpg")

    override suspend fun upload(ownerUid: String, remoteId: String, localPath: String): String = firebaseCall {
        val ref = ref(ownerUid, remoteId)
        val metadata = StorageMetadata.Builder().setContentType("image/jpeg").build()
        ref.putFile(Uri.fromFile(File(localPath)), metadata).await()
        ref.downloadUrl.await().toString()
    }

    override suspend fun download(ownerUid: String, remoteId: String): ByteArray = firebaseCall {
        ref(ownerUid, remoteId).getBytes(MAX_DOWNLOAD_BYTES).await()
    }

    override suspend fun delete(ownerUid: String, remoteId: String) = firebaseCall {
        try {
            ref(ownerUid, remoteId).delete().await()
        } catch (e: StorageException) {
            if (e.errorCode != StorageException.ERROR_OBJECT_NOT_FOUND) throw e
        }
        Unit
    }

    private companion object {
        const val MAX_DOWNLOAD_BYTES = 10L * 1024 * 1024
    }
}
