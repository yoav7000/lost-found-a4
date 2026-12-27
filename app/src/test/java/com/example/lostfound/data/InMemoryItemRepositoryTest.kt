package com.example.lostfound.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class InMemoryItemRepositoryTest {

    private lateinit var repository: InMemoryItemRepository
    private val day = LocalDate.of(2026, 12, 20)
    private val time = LocalTime.of(10, 30)

    @Before
    fun setUp() {
        repository = InMemoryItemRepository(SampleItems.fields)
    }

    private fun fields(title: String, id: String) = ItemFields(title, id, date = day, time = time)

    @Test
    fun startsWithTheInitialItemsInOrderWithDistinctKeys() = runTest {
        val items = repository.items.first()
        assertEquals(listOf("LF-1001", "LF-1002", "LF-1003"), items.map { it.id })
        assertEquals(items.size, items.map { it.key }.toSet().size)
        assertEquals(SampleItems.items, items)
    }

    @Test
    fun addAppendsANotReturnedItemWithANewKeyDateAndTime() = runTest {
        val added = repository.add(ItemFields("Keys", "LF-2000", "050-000-0000", "Parking lot", day, time))

        val items = repository.items.first()
        assertEquals(4, items.size)
        assertEquals(added, items.last())
        assertFalse(added.isReturned)
        assertEquals(day, added.date)
        assertEquals(time, added.time)
        assertTrue(items.dropLast(1).none { it.key == added.key })
    }

    @Test
    fun addTrimsSpacesAroundText() = runTest {
        val added = repository.add(ItemFields("  Keys ", " LF-2000 ", " 050 ", " Hall ", day, time))
        assertEquals(LostItem(added.key, "LF-2000", "Keys", "050", "Hall", day, time), added)
    }

    @Test(expected = IllegalArgumentException::class)
    fun addWithoutADateIsRefused() = runTest {
        repository.add(ItemFields("Keys", "LF-2000", time = time))
    }

    @Test
    fun keysAreNeverReusedAfterDelete() = runTest {
        val last = repository.items.first().last()
        repository.delete(last.key)
        val added = repository.add(fields("Keys", "LF-2000"))
        assertNotEquals(last.key, added.key)
    }

    @Test
    fun itemFollowsThatKeyAndIsNullWhenMissing() = runTest {
        val second = repository.items.first()[1]
        assertEquals(second, repository.item(second.key).first())
        assertNull(repository.item(999L).first())
    }

    @Test
    fun updateChangesEveryFieldIncludingIdDateAndTimeButKeepsTheKeyAndPosition() = runTest {
        val original = repository.items.first()[1]
        val newFields = ItemFields("Student card (blue)", "LF-9999", "053-000-0000", "Front desk", day, time, false)

        assertTrue(repository.update(original.key, newFields))

        val updated = repository.items.first()[1]
        assertEquals(
            LostItem(original.key, "LF-9999", "Student card (blue)", "053-000-0000", "Front desk", day, time, false),
            updated,
        )
        assertEquals(updated, repository.item(original.key).first())
        assertEquals(3, repository.items.first().size)
    }

    @Test
    fun updateLeavesTheOtherItemsAlone() = runTest {
        val before = repository.items.first()
        repository.update(before[0].key, fields("Changed", "LF-0"))
        assertEquals(before.drop(1), repository.items.first().drop(1))
    }

    @Test
    fun updateOfAMissingKeyChangesNothing() = runTest {
        val before = repository.items.first()
        assertFalse(repository.update(999L, fields("X", "Y")))
        assertEquals(before, repository.items.first())
    }

    @Test
    fun deleteRemovesOnlyThatItem() = runTest {
        val (first, second, third) = repository.items.first()
        assertTrue(repository.delete(second.key))
        assertEquals(listOf(first, third), repository.items.first())
        assertNull(repository.item(second.key).first())
        assertFalse(repository.delete(second.key))
    }

    @Test
    fun setReturnedChangesOnlyThatItem() = runTest {
        val (first, second, third) = repository.items.first()
        repository.setReturned(first.key, true)
        val after = repository.items.first()
        assertTrue(after[0].isReturned)
        assertEquals(second, after[1])
        assertEquals(third, after[2])
        repository.setReturned(first.key, false)
        assertFalse(repository.items.first()[0].isReturned)
    }

    @Test
    fun everyChangePublishesANewList() = runTest {
        val before = repository.items.first()
        repository.setReturned(before[0].key, true)
        val after = repository.items.first()
        assertTrue(before !== after)
        assertFalse(before[0].isReturned) // the old list is not changed in place
    }

    @Test
    fun resetRestoresTheGivenItemsWithNewKeys() = runTest {
        val oldKeys = repository.items.first().map { it.key }.toSet()
        repository.delete(oldKeys.first())
        repository.add(fields("Keys", "LF-2000"))

        repository.reset(SampleItems.fields)

        val items = repository.items.first()
        assertEquals(SampleItems.fields, items.map { it.toFields() })
        assertTrue(items.none { it.key in oldKeys }) // keys are still never reused
    }
}
