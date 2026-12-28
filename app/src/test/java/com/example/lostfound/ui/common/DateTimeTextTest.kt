package com.example.lostfound.ui.common

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

class DateTimeTextTest {

    private val phoneLocale = Locale.getDefault()

    @Before
    fun useEnglish() = Locale.setDefault(Locale.US)

    @After
    fun restoreLocale() = Locale.setDefault(phoneLocale)

    @Test
    fun timeFollowsThe12Or24HourSettingAndNotTheLanguage() {
        val afternoon = LocalTime.of(13, 40)
        assertEquals("1:40 PM", DateTimeText.time(afternoon, is24Hour = false))
        assertEquals("13:40", DateTimeText.time(afternoon, is24Hour = true))
    }

    @Test
    fun noDateOrTimeIsEmptyText() {
        assertEquals("", DateTimeText.date(null))
        assertEquals("", DateTimeText.time(null, is24Hour = true))
    }
}
