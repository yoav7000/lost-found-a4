package com.example.lostfound

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lostfound.ui.common.DateTimeText
import com.example.lostfound.ui.common.TestTags
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    @Test
    fun inLandscapeTheDatePickerScrollsToTheLastDayOfTheMonth() = withPickerInLandscape(TestTags.FIELD_DATE) {
        val firstDay = LocalDate.now().withDayOfMonth(1)
        val lastDay = firstDay.plusMonths(1).minusDays(1)

        compose.onNode(day(firstDay)).performTouchInput { swipe(center, center - Offset(0f, 1_000f)) }
        compose.onNode(day(lastDay)).assertIsDisplayed().performClick()
        compose.onNode(hasText(str(R.string.ok)) and hasClickAction()).performClick()

        compose.onNode(hasTestTag(TestTags.FIELD_DATE)).assertTextContains(DateTimeText.date(lastDay))
    }

    @Test
    fun inLandscapeTheTimePickerShowsItsWholeDial() = withPickerInLandscape(TestTags.FIELD_TIME) {
        // 9 and 3 are the left and right ends of the clock dial.
        val nine = dialNumber(9).assertIsDisplayed().getUnclippedBoundsInRoot()
        val three = dialNumber(3).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("The dial is only ${three.left - nine.left} wide", three.left - nine.left > 150.dp)
    }

    /** Opens New item for a signed-in user, turns the phone, opens the picker of [field] and runs [check]. */
    private fun withPickerInLandscape(field: String, check: () -> Unit) {
        val container = TestApp.freshContainer()
        runBlocking { container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD) }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor(hasText(str(R.string.list_empty)))
            compose.onNode(hasContentDescription(str(R.string.add_item))).performClick()
            waitFor(hasTestTag(field))
            scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            compose.waitUntil(10_000) {
                var landscape = false
                scenario.onActivity { landscape = it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
                landscape
            }
            waitFor(hasTestTag(field))
            compose.onNode(hasTestTag(field)).performScrollTo().performClick()
            waitFor(hasText(str(R.string.ok)))
            check()
        }
    }

    /** A day in the date picker reads as its full date, for example "Thursday, December 31, 2026". */
    private fun day(date: LocalDate): SemanticsMatcher {
        val label = date.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US))
        return (hasText(label, substring = true) or hasContentDescription(label, substring = true)) and hasClickAction()
    }

    /** An hour on the clock dial reads as "9 o'clock". The last match: the time beside it may read "9 minutes". */
    private fun dialNumber(hour: Int) = compose.onAllNodes(
        SemanticsMatcher("dial number $hour") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith("$hour ") } == true
        },
    ).onLast()

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(10_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }
}
