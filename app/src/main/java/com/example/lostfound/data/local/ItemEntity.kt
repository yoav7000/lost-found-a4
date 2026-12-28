package com.example.lostfound.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One row of the items table: the item, who owns it, its picture and its sync state.
 * The screens read only this table (through the repository); Firestore is synced with it.
 */
@Entity(
    tableName = "items",
    indices = [
        Index(value = ["remoteId"], unique = true),
        Index(value = ["ownerUid", "createdAt"]),
    ],
)
data class ItemEntity(
    /** The item's identity on this phone. Routes carry it. */
    @PrimaryKey(autoGenerate = true) val itemKey: Long = 0,
    /** A UUID made when the item is created; the Firestore document id and the Storage file name. */
    val remoteId: String,
    /** The uid of the user who reported the item. Every query filters by it. */
    val ownerUid: String,
    val visibleId: String,
    val title: String,
    val phone: String,
    val location: String,
    /** ISO date, "2026-12-10". */
    val reportDate: String,
    /** ISO time, "09:15". */
    val reportTime: String,
    val isReturned: Boolean,
    /** The picture's copy in app storage (filesDir/pictures), or null. */
    val pictureLocalPath: String?,
    /** The picture's download URL in Firebase Storage, once uploaded, or null. */
    val pictureUrl: String?,
    val createdAt: Long,
    /** Grows with every change; the newer of a local and a remote copy wins. */
    val updatedAt: Long,
    /** A local change that is not in Firestore yet. */
    val needsSync: Boolean,
    /** A new picture that is not in Storage yet. */
    val pictureNeedsUpload: Boolean,
    /** Deleted on this phone, waiting to be deleted online. Hidden from every screen. */
    val isDeleted: Boolean = false,
)

/** How far the user's items were pulled from Firestore: the newest syncedAt (server time) seen. */
@Entity(tableName = "sync_marks")
data class SyncMarkEntity(
    @PrimaryKey val ownerUid: String,
    val lastPulledAt: Long,
)
