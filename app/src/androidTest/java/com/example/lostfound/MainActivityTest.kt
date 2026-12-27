package com.example.lostfound

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lostfound.ui.common.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The launcher: the app's one Activity starts on Login, or on the list when a user is signed in. */
@RunWith(AndroidJUnit4::class)
class MainActivityTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private fun str(id: Int) = TestApp.context.getString(id)

    @Test
    fun withNobodySignedInTheAppOpensOnLoginWithTheOfflineNotice() {
        TestApp.freshContainer()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag(TestTags.FIELD_EMAIL)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasTestTag(TestTags.FIELD_PASSWORD)).assertIsDisplayed()
            compose.onNode(hasTestTag(TestTags.OFFLINE_NOTICE)).assertIsDisplayed()
            compose.onNode(hasText(str(R.string.go_to_sign_up))).assertIsDisplayed()
        }
    }

    @Test
    fun aSignedInUserGoesStraightToTheListWithThePlusButtonInTheTopBar() {
        val container = TestApp.freshContainer()
        runBlocking { container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD) }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText(str(R.string.list_empty))).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasContentDescription(str(R.string.add_item))).assertIsDisplayed()
            compose.onNode(hasContentDescription(str(R.string.sign_out))).assertIsDisplayed()
        }
    }

    /** As when Android restores New item after killing the process: the in-memory session is gone. */
    @Test
    fun anItemScreenGoesToLoginWhenNobodyIsSignedInAnyMore() {
        val container = TestApp.freshContainer()
        runBlocking { container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD) }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText(str(R.string.list_empty))).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasContentDescription(str(R.string.add_item))).performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag(TestTags.FIELD_TITLE)).fetchSemanticsNodes().isNotEmpty() }

            runBlocking { container.authRepository.signOut() }

            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag(TestTags.FIELD_EMAIL)).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
