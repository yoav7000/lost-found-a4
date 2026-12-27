package com.example.lostfound.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The in-memory "database" from class: every item, kept while the app runs and gone when it closes.
 * Each change replaces the whole list, so every collector gets the new list.
 */
class InMemoryItemRepository(initial: List<ItemFields> = emptyList()) : ItemRepository {

    private var nextKey = 1L
    private val _items = MutableStateFlow(initial.map { it.toItem(nextKey++) })

    override val items: StateFlow<List<LostItem>> = _items.asStateFlow()

    override fun item(key: Long): Flow<LostItem?> =
        _items.map { list -> list.firstOrNull { it.key == key } }.distinctUntilChanged()

    override suspend fun add(fields: ItemFields): LostItem {
        val item = fields.toItem(nextKey++)
        _items.update { it + item }
        return item
    }

    override suspend fun update(key: Long, fields: ItemFields): Boolean {
        if (_items.value.none { it.key == key }) return false
        val updated = fields.toItem(key)
        _items.update { list -> list.map { if (it.key == key) updated else it } }
        return true
    }

    override suspend fun delete(key: Long): Boolean {
        if (_items.value.none { it.key == key }) return false
        _items.update { list -> list.filterNot { it.key == key } }
        return true
    }

    override suspend fun setReturned(key: Long, isReturned: Boolean) {
        _items.update { list -> list.map { if (it.key == key) it.copy(isReturned = isReturned) else it } }
    }

    /**
     * Replaces every item with [fields], as if the app had just started. New keys continue from the last one,
     * so a key is never reused. Only for the instrumented tests, which share the app's one repository.
     */
    fun reset(fields: List<ItemFields>) {
        _items.value = fields.map { it.toItem(nextKey++) }
    }
}
