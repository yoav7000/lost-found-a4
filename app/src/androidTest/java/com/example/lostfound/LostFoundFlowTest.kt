package com.example.lostfound

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToLog
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.lostfound.data.InMemoryItemRepository
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.SampleItems
import com.example.lostfound.data.toFields
import com.example.lostfound.ui.common.DateTimeText
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.navigation.EditItem
import com.example.lostfound.ui.navigation.ItemDetails
import com.example.lostfound.ui.navigation.ItemList
import com.example.lostfound.ui.navigation.LostFoundNavHost
import com.example.lostfound.ui.navigation.NewItem
import com.example.lostfound.ui.theme.LostFoundTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Every A3 flow on a device, through the app's real [LostFoundNavHost], its real ViewModels and the app's
 * one repository. The test holds the NavController, so it can check which route is showing and what the
 * route carries.
 */
@RunWith(AndroidJUnit4::class)
class LostFoundFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController

    private val repository: InMemoryItemRepository
        get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as LostFoundApplication)
            .container.itemRepository as InMemoryItemRepository

    private fun str(@StringRes id: Int, vararg args: Any): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    @Before
    fun setUp() {
        // Every test starts from the three sample items, whatever the test before it changed.
        repository.reset(SampleItems.fields)
        compose.setContent {
            navController = rememberNavController()
            LostFoundTheme { LostFoundNavHost(navController = navController) }
        }
        waitForScreen(R.string.list_title)
    }

    // ---- The list ----

    @Test
    fun listShowsEveryItemWithPictureTitleIdAndReturnedCheckbox() {
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(TestTags.ITEM_ROW).fetchSemanticsNodes().size == 3 }
        assertTrue(currentRouteIs<ItemList>())
        for (item in repository.items.value) {
            row(item).assertIsDisplayed()
            compose.onNode(
                hasTestTag(TestTags.LIST_PICTURE) and hasAnySibling(hasText(item.title)),
                useUnmergedTree = true,
            ).assertIsDisplayed()
            if (item.isReturned) checkbox(item.title).assertIsOn() else checkbox(item.title).assertIsOff()
        }
    }

    @Test
    fun theCheckboxTogglesReturnedAndDetailsShowsTheSameStatus() {
        val umbrella = repository.items.value[0] // starts not returned
        checkbox(umbrella.title).assertIsOff().performClick()
        checkbox(umbrella.title).assertIsOn()
        assertEquals(true, repository.items.value[0].isReturned)

        row(umbrella).performClick()
        waitForScreen(R.string.details_title)
        compose.onNode(hasTestTag(TestTags.DETAILS_STATUS)).assertTextEquals(str(R.string.returned))

        // The status chip on details flips it back, and the list agrees.
        compose.onNode(hasTestTag(TestTags.DETAILS_STATUS)).performClick()
        compose.onNode(hasTestTag(TestTags.DETAILS_STATUS)).assertTextEquals(str(R.string.not_returned))
        pressBack()
        waitForScreenGone(R.string.details_title)
        checkbox(umbrella.title).assertIsOff()
    }

    // ---- Details: the route carries the key ----

    @Test
    fun aRowOpensThatItemsDetailsAndTheRouteCarriesOnlyItsKey() {
        for (item in repository.items.value) {
            row(item).performClick()
            waitForScreen(R.string.details_title)

            compose.runOnIdle {
                val entry = navController.currentBackStackEntry!!
                assertEquals(ItemDetails(item.key), entry.toRoute<ItemDetails>())
                val args = entry.arguments!!.keySet().filterNot { it.startsWith("android-support-nav") }
                assertEquals(listOf("key"), args)
                assertEquals(item.key, entry.arguments!!.getLong("key"))
            }
            compose.onNode(hasTestTag(TestTags.DETAILS_TITLE)).assertTextEquals(item.title)
            compose.onNode(hasText(item.id)).assertIsDisplayed()
            compose.onNode(hasText(item.phone)).assertIsDisplayed()
            compose.onNode(hasText(item.location)).assertIsDisplayed()
            compose.onNode(hasText(DateTimeText.date(item.date))).performScrollTo().assertIsDisplayed()
            compose.onNode(hasText(DateTimeText.time(item.time))).performScrollTo().assertIsDisplayed()

            pressBack()
            waitForScreenGone(R.string.details_title)
        }
    }

    // ---- New item ----

    @Test
    fun plusOpensNewItemAndSavingWithDateAndTimeShowsTheDialogThenTheList() {
        compose.onNode(hasContentDescription(str(R.string.add_item))).performClick()
        waitForScreen(R.string.new_item_title)
        assertTrue(currentRouteIs<NewItem>())

        field(TestTags.FIELD_TITLE).performTextReplacement("Red scarf")
        field(TestTags.FIELD_ID).performTextReplacement("LF-2001")
        field(TestTags.FIELD_PHONE).performTextReplacement("050-999-8888")
        field(TestTags.FIELD_LOCATION).performTextReplacement("Lecture hall 3")

        // Date: the first of this month, picked in the Material 3 DatePickerDialog.
        val day = LocalDate.now().withDayOfMonth(1)
        pickDate(day)
        field(TestTags.FIELD_DATE).assert(hasText(DateTimeText.date(day)))

        // Time: 9:30 (AM or PM, whichever half of the day the dial starts in), picked on the TimePicker dial.
        pickTime(hour = 9, minute = 30)
        field(TestTags.FIELD_TIME).performScrollTo()

        clickText(R.string.save)

        // The AlertDialog says it was saved; the form is still behind it.
        waitForTag(TestTags.SAVED_DIALOG)
        compose.onNode(hasText(str(R.string.saved_new_message, "Red scarf"))).assertIsDisplayed()
        assertTrue(currentRouteIs<NewItem>())
        val items = repository.items.value
        assertEquals(4, items.size)
        val added = items.last()
        assertEquals("Red scarf", added.title)
        assertEquals("LF-2001", added.id)
        assertEquals("050-999-8888", added.phone)
        assertEquals("Lecture hall 3", added.location)
        assertEquals(day, added.date)
        assertEquals(9, added.time.hour % 12)
        assertEquals(30, added.time.minute)
        assertEquals(false, added.isReturned)

        // OK closes the dialog and only then goes back to the list, which shows the new item.
        clickDialogOk()
        waitForScreenGone(R.string.new_item_title)
        assertTrue(currentRouteIs<ItemList>())
        row(added).assertIsDisplayed()
        checkbox(added.title).assertIsOff()
    }

    @Test
    fun missingFieldsOrATakenIdBlockSavingAndShowNoDialog() {
        compose.onNode(hasContentDescription(str(R.string.add_item))).performClick()
        waitForScreen(R.string.new_item_title)
        clickText(R.string.save)

        // Title, id, date and time are all required.
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasText(str(R.string.error_required))).fetchSemanticsNodes().size == 4
        }
        compose.onNode(hasTestTag(TestTags.SAVED_DIALOG)).assertDoesNotExist()
        assertEquals(3, repository.items.value.size)

        // An id another item uses is rejected too.
        field(TestTags.FIELD_TITLE).performTextReplacement("Red scarf")
        field(TestTags.FIELD_ID).performTextReplacement("LF-1001")
        clickText(R.string.save)
        compose.onNode(hasText(str(R.string.error_id_taken))).assertIsDisplayed()
        compose.onNode(hasTestTag(TestTags.SAVED_DIALOG)).assertDoesNotExist()
        assertEquals(3, repository.items.value.size)

        // Back leaves without saving.
        pressBack()
        waitForScreenGone(R.string.new_item_title)
        assertEquals(3, repository.items.value.size)
    }

    // ---- Edit ----

    @Test
    fun editInTheDetailsTopBarChangesEveryFieldAndDetailsAndListShowTheNewValues() {
        val bottle = repository.items.value[2] // "Blue water bottle", 18 Dec 2026, not returned
        row(bottle).performClick()
        waitForScreen(R.string.details_title)
        compose.onNode(hasContentDescription(str(R.string.edit))).performClick()
        waitForScreen(R.string.edit_item_title)
        compose.runOnIdle { assertEquals(EditItem(bottle.key), navController.currentBackStackEntry!!.toRoute<EditItem>()) }

        field(TestTags.FIELD_TITLE).performTextReplacement("Green water bottle")
        field(TestTags.FIELD_ID).performTextReplacement("LF-3003")
        field(TestTags.FIELD_PHONE).performTextReplacement("053-000-1111")
        field(TestTags.FIELD_LOCATION).performTextReplacement("Main entrance")
        val newDay = LocalDate.of(2026, 12, 20) // the picker opens on the item's month, December 2026
        pickDate(newDay)
        pickTime(hour = 7, minute = 45)
        compose.onNode(hasTestTag(TestTags.FIELD_RETURNED)).performScrollTo().assertIsOff().performClick()
        compose.onNode(hasTestTag(TestTags.FIELD_RETURNED)).assertIsOn()
        clickText(R.string.save)

        waitForTag(TestTags.SAVED_DIALOG)
        compose.onNode(hasText(str(R.string.saved_edit_message, "Green water bottle"))).assertIsDisplayed()
        val updated = repository.items.value[2]
        assertEquals(bottle.key, updated.key) // same item, same place
        assertEquals("Green water bottle", updated.title)
        assertEquals("LF-3003", updated.id)
        assertEquals("053-000-1111", updated.phone)
        assertEquals("Main entrance", updated.location)
        assertEquals(newDay, updated.date)
        assertEquals(7, updated.time.hour % 12)
        assertEquals(45, updated.time.minute)
        assertEquals(true, updated.isReturned)

        // OK goes back to details, which shows the new values.
        clickDialogOk()
        waitForScreenGone(R.string.edit_item_title)
        waitForScreen(R.string.details_title)
        assertTrue(currentRouteIs<ItemDetails>())
        compose.onNode(hasTestTag(TestTags.DETAILS_TITLE)).assertTextEquals("Green water bottle")
        compose.onNode(hasText("LF-3003")).assertIsDisplayed()
        compose.onNode(hasText("053-000-1111")).assertIsDisplayed()
        compose.onNode(hasText("Main entrance")).assertIsDisplayed()
        compose.onNode(hasTestTag(TestTags.DETAILS_STATUS)).assertTextEquals(str(R.string.returned))
        compose.onNode(hasText(DateTimeText.date(newDay))).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText(DateTimeText.time(updated.time))).performScrollTo().assertIsDisplayed()

        // The top bar's back arrow returns to the list, which shows the new values too.
        compose.onNode(hasContentDescription(str(R.string.back))).performClick()
        waitForScreenGone(R.string.details_title)
        row(updated).assertIsDisplayed()
        checkbox("Green water bottle").assertIsOn()
        compose.onNode(hasTestTag(TestTags.ITEM_ROW) and hasText(bottle.title)).assertDoesNotExist()
    }

    // ---- Delete ----

    @Test
    fun deleteAsksFirstThenRemovesTheItemAndReturnsToTheList() {
        val card = repository.items.value[1] // "Student card"
        row(card).performClick()
        waitForScreen(R.string.details_title)
        compose.onNode(hasContentDescription(str(R.string.edit))).performClick()
        waitForScreen(R.string.edit_item_title)

        // Cancel keeps it.
        clickText(R.string.delete)
        waitForTag(TestTags.DELETE_DIALOG)
        compose.onNode(hasText(str(R.string.cancel)) and hasClickAction()).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(TestTags.DELETE_DIALOG)).fetchSemanticsNodes().isEmpty() }
        assertNotNull(repository.items.value.firstOrNull { it.key == card.key })

        // Confirm deletes it; Edit and Details both leave, and the list no longer has it.
        clickText(R.string.delete)
        waitForTag(TestTags.DELETE_DIALOG)
        compose.onNode(hasText(str(R.string.delete_confirm)) and hasClickAction()).performClick()
        waitForScreenGone(R.string.edit_item_title)
        waitForScreenGone(R.string.details_title)
        assertTrue(currentRouteIs<ItemList>())
        compose.runOnIdle { assertNull(navController.previousBackStackEntry) } // nothing left under the list
        assertNull(repository.items.value.firstOrNull { it.key == card.key })
        compose.onNode(hasTestTag(TestTags.ITEM_ROW) and hasText(card.title)).assertDoesNotExist()
        assertEquals(2, compose.onAllNodesWithTag(TestTags.ITEM_ROW).fetchSemanticsNodes().size)
    }

    // ---- Back navigation ----

    @Test
    fun backFromEveryScreenGoesOneStepBackAndChangesNothing() {
        val umbrella = repository.items.value[0]

        // System back and the top bar's back arrow from New item.
        compose.onNode(hasContentDescription(str(R.string.add_item))).performClick()
        waitForScreen(R.string.new_item_title)
        pressBack()
        waitForScreenGone(R.string.new_item_title)
        compose.onNode(hasContentDescription(str(R.string.add_item))).performClick()
        waitForScreen(R.string.new_item_title)
        compose.onNode(hasContentDescription(str(R.string.back))).performClick()
        waitForScreenGone(R.string.new_item_title)
        assertTrue(currentRouteIs<ItemList>())

        // List -> Details -> Edit, then back: Edit -> Details -> List.
        row(umbrella).performClick()
        waitForScreen(R.string.details_title)
        compose.onNode(hasContentDescription(str(R.string.edit))).performClick()
        waitForScreen(R.string.edit_item_title)
        pressBack()
        waitForScreenGone(R.string.edit_item_title)
        assertTrue(currentRouteIs<ItemDetails>())
        compose.onNode(hasTestTag(TestTags.DETAILS_TITLE)).assertTextEquals(umbrella.title)
        compose.onNode(hasContentDescription(str(R.string.back))).performClick()
        waitForScreenGone(R.string.details_title)
        assertTrue(currentRouteIs<ItemList>())
        assertEquals(SampleItems.fields, repository.items.value.map { it.toFields() })
    }

    // ---- Helpers ----

    private inline fun <reified T : Any> currentRouteIs(): Boolean = compose.runOnIdle {
        navController.currentBackStackEntry?.destination?.hasRoute<T>() == true
    }

    /**
     * System back, through the Activity's OnBackPressedDispatcher (where the NavHost listens). Unlike
     * Espresso.pressBack() this does not need the window to have focus, which a system dialog on the
     * emulator can take away.
     */
    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun row(item: LostItem): SemanticsNodeInteraction =
        compose.onNode(hasTestTag(TestTags.ITEM_ROW) and hasText(item.title) and hasText(str(R.string.item_id_label, item.id)))

    private fun checkbox(title: String): SemanticsNodeInteraction =
        compose.onNode(hasContentDescription(str(R.string.mark_returned, title)))

    private fun field(tag: String): SemanticsNodeInteraction = compose.onNode(hasTestTag(tag)).performScrollTo()

    private fun clickText(@StringRes id: Int) {
        compose.onNode(hasText(str(id)) and hasClickAction()).performScrollTo().performClick()
    }

    private fun clickDialogOk() {
        compose.onNode(hasText(str(R.string.ok)) and hasClickAction()).performClick()
    }

    /** Opens the date field's picker, taps [day] in the month it shows, and confirms with OK. */
    private fun pickDate(day: LocalDate) {
        compose.onNode(hasTestTag(TestTags.PICK_DATE)).performScrollTo().performClick()
        // Each day of the month grid reads as its full date, for example "Tuesday, December 1, 2026".
        val label = day.format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.US))
        val dayNode = (hasText(label, substring = true) or hasContentDescription(label, substring = true)) and hasClickAction()
        waitOrDump(dayNode)
        compose.onNode(dayNode).performClick()
        clickDialogOk()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(dayNode).fetchSemanticsNodes().isEmpty() }
    }

    /** Opens the time field's picker, taps [hour] then [minute] on the clock dial, and confirms with OK. */
    private fun pickTime(hour: Int, minute: Int) {
        compose.onNode(hasTestTag(TestTags.PICK_TIME)).performScrollTo().performClick()
        waitForScreen(R.string.select_time)
        // The dial's numbers read as "9 o'clock" (or "9 hours" on a 24-hour phone) and "30 minutes".
        tapDialNumber(hour)
        tapDialNumber(minute)
        clickDialogOk()
        waitForScreenGone(R.string.select_time)
    }

    private fun tapDialNumber(number: Int) {
        val matcher = descriptionStartsWith("$number ") and hasClickAction()
        waitOrDump(matcher)
        // A real touch on the number, which the dial turns into an angle. The number's semantic click action
        // picked the wrong number on the CI emulator (7 gave 5, 9 gave 6), so it is not used.
        compose.onNode(matcher).performClick()
        compose.waitForIdle()
    }

    private fun descriptionStartsWith(prefix: String) = SemanticsMatcher("content description starts with '$prefix'") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith(prefix) } == true
    }

    /** Waits for a node; if it never shows, prints every window's semantics tree to logcat, then fails. */
    private fun waitOrDump(matcher: SemanticsMatcher) {
        try {
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            compose.onAllNodes(isRoot(), useUnmergedTree = true).printToLog("LostFoundFlowTest")
            throw AssertionError("No node: ${matcher.description}", e)
        }
    }

    private fun waitForTag(tag: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Waits until the screen (or dialog) with this title is showing. */
    private fun waitForScreen(@StringRes title: Int) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(str(title))).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Waits until the screen (or dialog) with this title has left. */
    private fun waitForScreenGone(@StringRes title: Int) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(str(title))).fetchSemanticsNodes().isEmpty() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
