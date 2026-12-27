package com.example.lostfound.ui.navigation

import kotlinx.serialization.Serializable

// Type-safe routes for the NavHost. A route holds only the item's key, never the item itself:
// the destination's ViewModel reads the key with SavedStateHandle.toRoute() and loads the item.

/** Login with email and password; the start destination when nobody is signed in. */
@Serializable
data object Login

/** Create an account. */
@Serializable
data object SignUp

/** The items list; the start destination when a user is signed in. */
@Serializable
data object ItemList

/** The form for a new item. */
@Serializable
data object NewItem

/** The details of the item with this key. */
@Serializable
data class ItemDetails(val key: Long)

/** The edit form of the item with this key. */
@Serializable
data class EditItem(val key: Long)
