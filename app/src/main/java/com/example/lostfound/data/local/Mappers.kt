package com.example.lostfound.data.local

import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.RemoteItem
import java.time.LocalDate
import java.time.LocalTime

fun ItemEntity.toItem() = LostItem(
    key = itemKey,
    id = visibleId,
    title = title,
    phone = phone,
    location = location,
    date = LocalDate.parse(reportDate),
    time = LocalTime.parse(reportTime),
    isReturned = isReturned,
    pictureLocalPath = pictureLocalPath,
    pictureUrl = pictureUrl,
)

/** Copies validated form input into the entity (text trimmed). The picture is handled by the caller. */
fun ItemEntity.withFields(fields: ItemFields) = copy(
    visibleId = fields.id.trim(),
    title = fields.title.trim(),
    phone = fields.phone.trim(),
    location = fields.location.trim(),
    reportDate = requireNotNull(fields.date) { "An item needs a date" }.toString(),
    reportTime = requireNotNull(fields.time) { "An item needs a time" }.toString(),
    isReturned = fields.isReturned,
)

fun ItemEntity.toRemote(pictureUrl: String?) = RemoteItem(
    remoteId = remoteId,
    id = visibleId,
    title = title,
    phone = phone,
    location = location,
    date = reportDate,
    time = reportTime,
    isReturned = isReturned,
    pictureUrl = pictureUrl,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

/** The entity for a document pulled from Firestore, keeping this phone's key when the item is known. */
fun RemoteItem.toEntity(ownerUid: String, itemKey: Long, pictureLocalPath: String?) = ItemEntity(
    itemKey = itemKey,
    remoteId = remoteId,
    ownerUid = ownerUid,
    visibleId = id,
    title = title,
    phone = phone,
    location = location,
    reportDate = date,
    reportTime = time,
    isReturned = isReturned,
    pictureLocalPath = pictureLocalPath,
    pictureUrl = pictureUrl?.takeIf { it.isNotBlank() },
    createdAt = createdAt,
    updatedAt = updatedAt,
    needsSync = false,
    pictureNeedsUpload = false,
)
