package com.example.lostfound.data.firebase

import com.example.lostfound.data.RemoteException
import com.example.lostfound.data.SyncError
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.CancellationException

/** Runs a Firestore or Storage call and turns its failure into a [RemoteException] the list can explain. */
internal suspend fun <T> firebaseCall(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: RemoteException) {
    throw e
} catch (e: FirebaseNetworkException) {
    throw RemoteException(SyncError.Network, e)
} catch (e: FirebaseFirestoreException) {
    val error = when (e.code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
        -> SyncError.Network
        FirebaseFirestoreException.Code.PERMISSION_DENIED,
        FirebaseFirestoreException.Code.UNAUTHENTICATED,
        -> SyncError.PermissionDenied
        else -> SyncError.Unknown
    }
    throw RemoteException(error, e)
} catch (e: StorageException) {
    val error = when (e.errorCode) {
        StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> SyncError.Network
        StorageException.ERROR_NOT_AUTHORIZED, StorageException.ERROR_NOT_AUTHENTICATED -> SyncError.PermissionDenied
        else -> SyncError.Unknown
    }
    throw RemoteException(error, e)
} catch (e: Exception) {
    throw RemoteException(SyncError.Unknown, e)
}
