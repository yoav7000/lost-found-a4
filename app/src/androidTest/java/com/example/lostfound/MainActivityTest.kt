package com.example.lostfound

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.lostfound.ui.common.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The launcher: the app's one Activity starts on the items list. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    @Test
    fun theAppOpensOnTheListWithThePlusButtonInTheTopBar() {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(TestTags.ITEM_ROW).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText(str(R.string.list_title)) and !hasTestTag(TestTags.ITEM_ROW)).assertIsDisplayed()
        compose.onNode(hasContentDescription(str(R.string.add_item))).assertIsDisplayed()
    }
}
