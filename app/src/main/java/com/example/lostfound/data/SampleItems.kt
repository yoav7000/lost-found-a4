package com.example.lostfound.data

import java.time.LocalDate
import java.time.LocalTime

/** Items the app starts with, so the list is not empty on first launch. Also used by previews and tests. */
object SampleItems {
    val fields = listOf(
        ItemFields(
            "Black umbrella", "LF-1001", "050-123-4567", "Library, 2nd floor",
            LocalDate.of(2026, 12, 10), LocalTime.of(9, 15),
        ),
        ItemFields(
            "Student card", "LF-1002", "052-765-4321", "Cafeteria",
            LocalDate.of(2026, 12, 14), LocalTime.of(13, 40), isReturned = true,
        ),
        ItemFields(
            "Blue water bottle", "LF-1003", "054-111-2222", "Gym lockers",
            LocalDate.of(2026, 12, 18), LocalTime.of(18, 5),
        ),
    )

    val items = fields.mapIndexed { index, f -> f.toItem(index + 1L) }
}
