package com.example.lostfound

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** Android finds the Hebrew strings when the language is Hebrew. */
@RunWith(AndroidJUnit4::class)
class HebrewTest {

    @Test
    fun aHebrewPhoneShowsTheHebrewTexts() {
        val configuration = Configuration(TestApp.context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag("he"))
        val hebrew = TestApp.context.createConfigurationContext(configuration)

        assertEquals("התחברות", hebrew.getString(R.string.log_in))
    }
}
