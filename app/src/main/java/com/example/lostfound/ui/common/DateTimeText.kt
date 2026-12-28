package com.example.lostfound.ui.common

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How the app shows a date and a time, in the phone's language ("Dec 10, 2026", "9:15 AM" or "09:15"). */
object DateTimeText {
    fun date(date: LocalDate?): String =
        date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)).orEmpty()

    fun time(time: LocalTime?, is24Hour: Boolean): String =
        time?.format(DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a")).orEmpty()
}

/** The time in 12 or 24 hours, by the phone's own setting: the same one that the time picker follows. */
@Composable
fun timeText(time: LocalTime?): String =
    DateTimeText.time(time, is24Hour = DateFormat.is24HourFormat(LocalContext.current))
