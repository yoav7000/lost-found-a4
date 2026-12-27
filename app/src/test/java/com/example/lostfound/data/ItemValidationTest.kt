package com.example.lostfound.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ItemValidationTest {

    private val items = SampleItems.items
    private val day = LocalDate.of(2026, 12, 20)
    private val time = LocalTime.of(10, 30)

    @Test
    fun aTitleAndANewIdAreValid() {
        assertTrue(validate(ItemFields(title = "Keys", id = "LF-2000", date = day, time = time), items).isValid)
    }

    @Test
    fun phoneAndLocationAreOptional() {
        assertEquals(ItemErrors(), validate(ItemFields(title = "Keys", id = "LF-2000", phone = "", location = "", date = day, time = time), items))
    }

    @Test
    fun aBlankTitleIsRequired() {
        val errors = validate(ItemFields(title = "   ", id = "LF-2000"), items)
        assertEquals(FieldError.Required, errors.title)
        assertFalse(errors.isValid)
    }

    @Test
    fun aBlankIdIsRequired() {
        assertEquals(FieldError.Required, validate(ItemFields(title = "Keys", id = " "), items).id)
    }

    @Test
    fun anIdAnotherItemUsesIsTakenIgnoringCaseAndSpaces() {
        assertEquals(FieldError.IdTaken, validate(ItemFields(title = "Keys", id = " lf-1001 "), items).id)
    }

    @Test
    fun anItemBeingEditedMayKeepItsOwnId() {
        val item = items[0]
        assertTrue(validate(item.toFields(), items, editingKey = item.key).isValid)
    }

    @Test
    fun anItemBeingEditedCannotTakeAnotherItemsId() {
        val item = items[0]
        val fields = item.toFields().copy(id = items[1].id)
        assertEquals(FieldError.IdTaken, validate(fields, items, editingKey = item.key).id)
    }

    @Test
    fun aMissingDateIsRequired() {
        val errors = validate(ItemFields(title = "Keys", id = "LF-2000", time = time), items)
        assertEquals(ItemErrors(date = FieldError.Required), errors)
        assertFalse(errors.isValid)
    }

    @Test
    fun aMissingTimeIsRequired() {
        val errors = validate(ItemFields(title = "Keys", id = "LF-2000", date = day), items)
        assertEquals(ItemErrors(time = FieldError.Required), errors)
        assertFalse(errors.isValid)
    }

    @Test
    fun everyErrorIsReportedAtOnce() {
        assertEquals(
            ItemErrors(FieldError.Required, FieldError.Required, FieldError.Required, FieldError.Required),
            validate(ItemFields(), items),
        )
    }
}
