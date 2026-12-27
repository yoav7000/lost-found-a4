package com.example.lostfound.ui.common

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How the app shows a date and a time: in the phone's language and format ("Dec 10, 2026", "9:15 AM"). */
object DateTimeText {
    fun date(date: LocalDate?): String =
        date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)).orEmpty()

    fun time(time: LocalTime?): String =
        time?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)).orEmpty()
}
