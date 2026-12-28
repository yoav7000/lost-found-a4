package com.example.lostfound

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.text.format.DateFormat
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
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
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
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.isInternal
import com.example.lostfound.data.LostItem
import com.example.lostfound.data.offline.InMemoryItemRemoteSource
import com.example.lostfound.data.offline.InMemoryPictureRemoteStore
import com.example.lostfound.ui.common.PictureLoadedKey
import com.example.lostfound.ui.common.PictureSourceKey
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.not
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Every item flow on a device, through the app's real [LostFoundNavHost], its real ViewModels, the real
 * Room repository and picture files, with the in-memory stand-ins for Firebase (offline mode). A user is
 * signed in and has the three sample items. The photo picker is stubbed with Espresso-Intents: it answers
 * with a small PNG. The test holds the NavController, so it can check which route is showing and what the
 * route carries.
 */
@RunWith(AndroidJUnit4::class)
class LostFoundFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController
    private lateinit var container: AppContainer

    private val repository get() = container.itemRepository

    /** The signed-in user's items in the order they were added (the list shows them newest first). */
    private fun items(): List<LostItem> = runBlocking { repository.items.first() }.sortedBy { it.key }

    private fun str(@StringRes id: Int, vararg args: Any): String = TestApp.context.getString(id, *args)

    @Before
    fun setUp() {
        // Every test starts with a new container: a new Room file, a signed-in user and the three sample items.
        container = TestApp.freshContainer()
        runBlocking {
            container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD)
            SampleItems.fields.forEach { repository.add(it) }
        }
        Intents.init()
        compose.setContent {
            navController = rememberNavController()
            LostFoundTheme { LostFoundNavHost(signedIn = true, navController = navController) }
        }
        waitForScreen(R.string.list_title)
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(TestTags.ITEM_ROW).fetchSemanticsNodes().size == 3 }
    }

    @After
    fun tearDown() {
        Intents.release()
    }

    // ---- The list ----

    @Test
    fun listShowsEveryItemWithPictureTitleIdAndReturnedCheckbox() {
        assertTrue(currentRouteIs<ItemList>())
        for (item in items()) {
            row(item).assertIsDisplayed()
            // The row does not say "Returned" to TalkBack; only the checkbox tells the status.
            compose.onNode(rowMatcher(item) and hasText(str(R.string.returned))).assertDoesNotExist()
            compose.onNode(
                hasTestTag(TestTags.LIST_PICTURE) and hasAnySibling(hasText(item.title)),
                useUnmergedTree = true,
            ).assertIsDisplayed()
            if (item.isReturned) checkbox(item.title).assertIsOn() else checkbox(item.title).assertIsOff()
        }
    }

    @Test
    fun theCheckboxTogglesReturnedAndDetailsShowsTheSameStatus() {
        val umbrella = items()[0] // starts not returned
        checkbox(umbrella.title).assertIsOff().performClick()
        waitForChecked(umbrella.title, true)
        assertTrue(items()[0].isReturned)

        row(umbrella).performClick()
        waitForScreen(R.string.details_title)
        waitForNode(hasTestTag(TestTags.DETAILS_STATUS) and hasText(str(R.string.returned)))

        // The status chip on details flips it back, and the list agrees.
        compose.onNode(hasTestTag(TestTags.DETAILS_STATUS)).performClick()
        waitForNode(hasTestTag(TestTags.DETAILS_STATUS) and hasText(str(R.string.not_returned)))
        pressBack()
        waitForScreenGone(R.string.details_title)
        waitForChecked(umbrella.title, false)
        assertFalse(items()[0].isReturned)
    }

    // ---- Details: the route carries the key ----

    @Test
    fun aRowOpensThatItemsDetailsAndTheRouteCarriesOnlyItsKey() {
        for (item in items()) {
            row(item).performClick()
            waitForScreen(R.string.details_title)

            compose.runOnIdle {
                val entry = navController.currentBackStackEntry!!
                assertEquals(ItemDetails(item.key), entry.toRoute<ItemDetails>())
                val args = entry.arguments!!.keySet().filterNot { it.startsWith("android-support-nav") }
                assertEquals(listOf("key"), args)
                assertEquals(item.key, entry.arguments!!.getLong("key"))
            }
            waitForNode(hasTestTag(TestTags.DETAILS_TITLE) and hasText(item.title))
            compose.onNode(hasText(item.id)).assertIsDisplayed()
            compose.onNode(hasText(item.phone)).assertIsDisplayed()
            compose.onNode(hasText(item.location)).assertIsDisplayed()
            compose.onNode(hasText(DateTimeText.date(item.date))).performScrollTo().assertIsDisplayed()
            compose.onNode(hasText(timeOf(item))).performScrollTo().assertIsDisplayed()

            pressBack()
            waitForScreenGone(R.string.details_title)
        }
    }

    // ---- New item ----

    @Test
    fun plusOpensNewItemAndSavingWithDateTimeAndPictureShowsTheDialogThenTheList() {
        compose.onNode(hasContentDescription(str(R.string.add_item))).performClick()
        waitForScreen(R.string.new_item_title)
        assertTrue(currentRouteIs<NewItem>())

        field(TestTags.FIELD_TITLE).performTextReplacement("Red scarf")
        field(TestTags.FIELD_ID).performTextReplacement("LF-2001")
        field(TestTags.FIELD_PHONE).performTextReplacement("050-999-8888")
        field(TestTags.FIELD_LOCATION).performTextReplacement("Lecture hall 3")

        // Picture: the stubbed photo picker answers with a red PNG, which is copied into the app's storage.
        stubPhotoPicker(TestApp.testPicture("red", Color.RED))
        compose.onNode(hasTestTag(TestTags.PICK_PICTURE)).performScrollTo().performClick()
        intended(not(isInternal()))
        val picturePath = waitForFormPicture(previous = null)
        assertTrue(picturePath.startsWith(File(TestApp.context.filesDir, "pictures").absolutePath))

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
        val items = items()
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
        assertEquals(picturePath, added.pictureLocalPath)
        assertTrue(File(picturePath).exists())

        // OK closes the dialog and only then goes back to the list, which shows the new item with its picture.
        clickDialogOk()
        waitForScreenGone(R.string.new_item_title)
        assertTrue(currentRouteIs<ItemList>())
        waitForNode(rowMatcher(added))
        checkbox(added.title).assertIsOff()
        waitForNode(pictureShowing(TestTags.LIST_PICTURE, picturePath), unmerged = true)

        // In the background the item and its picture reach the (stand-in) Firestore and Storage.
        val uid = container.authRepository.currentUser.value!!.uid
        compose.waitUntil(TIMEOUT) { remoteDocs(uid).any { it.id == "LF-2001" && it.pictureUrl != null } }
        val doc = remoteDocs(uid).first { it.id == "LF-2001" }
        assertTrue((container.pictureRemoteStore as InMemoryPictureRemoteStore).has(uid, doc.remoteId))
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
        assertEquals(3, items().size)

        // An id another item uses is rejected too.
        field(TestTags.FIELD_TITLE).performTextReplacement("Red scarf")
        field(TestTags.FIELD_ID).performTextReplacement("LF-1001")
        clickText(R.string.save)
        waitForNode(hasText(str(R.string.error_id_taken)))
        compose.onNode(hasTestTag(TestTags.SAVED_DIALOG)).assertDoesNotExist()
        assertEquals(3, items().size)

        // Back leaves without saving.
        pressBack()
        waitForScreenGone(R.string.new_item_title)
        assertEquals(3, items().size)
    }

    // ---- Edit ----

    @Test
    fun editInTheDetailsTopBarChangesEveryFieldAndThePictureAndDetailsAndListShowTheNewValues() {
        // "Blue water bottle", 18 Dec 2026, not returned, here with a green picture.
        val oldPicture = runBlocking {
            val bottle = items()[2]
            val path = repository.importPicture(TestApp.testPicture("green", Color.GREEN).toString())
            repository.update(bottle.key, bottle.toFields().copy(picture = path))
            path
        }
        val bottle = items()[2]
        waitForNode(pictureShowing(TestTags.LIST_PICTURE, oldPicture), unmerged = true)
        row(bottle).performClick()
        waitForScreen(R.string.details_title)
        waitForNode(pictureShowing(TestTags.DETAILS_PICTURE, oldPicture), unmerged = true)
        compose.onNode(hasContentDescription(str(R.string.edit))).performClick()
        waitForScreen(R.string.edit_item_title)
        compose.runOnIdle { assertEquals(EditItem(bottle.key), navController.currentBackStackEntry!!.toRoute<EditItem>()) }

        waitForNode(pictureShowing(TestTags.FORM_PICTURE, oldPicture), unmerged = true)
        stubPhotoPicker(TestApp.testPicture("blue", Color.BLUE))
        compose.onNode(hasTestTag(TestTags.PICK_PICTURE)).performScrollTo().performClick()
        val newPicture = waitForFormPicture(previous = oldPicture)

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
        val updated = items()[2]
        assertEquals(bottle.key, updated.key) // same item, same place
        assertEquals("Green water bottle", updated.title)
        assertEquals("LF-3003", updated.id)
        assertEquals("053-000-1111", updated.phone)
        assertEquals("Main entrance", updated.location)
        assertEquals(newDay, updated.date)
        assertEquals(7, updated.time.hour % 12)
        assertEquals(45, updated.time.minute)
        assertEquals(true, updated.isReturned)
        assertEquals(newPicture, updated.pictureLocalPath)
        assertFalse(File(oldPicture).exists()) // the replaced picture's file is deleted

        // OK goes back to details, which shows the new values.
        clickDialogOk()
        waitForScreenGone(R.string.edit_item_title)
        waitForScreen(R.string.details_title)
        assertTrue(currentRouteIs<ItemDetails>())
        waitForNode(hasTestTag(TestTags.DETAILS_TITLE) and hasText("Green water bottle"))
        compose.onNode(hasText("LF-3003")).assertIsDisplayed()
        compose.onNode(hasText("053-000-1111")).assertIsDisplayed()
        compose.onNode(hasText("Main entrance")).assertIsDisplayed()
        waitForNode(hasTestTag(TestTags.DETAILS_STATUS) and hasText(str(R.string.returned)))
        compose.onNode(hasText(DateTimeText.date(newDay))).performScrollTo().assertIsDisplayed()
        compose.onNode(hasText(timeOf(updated))).performScrollTo().assertIsDisplayed()
        waitForNode(pictureShowing(TestTags.DETAILS_PICTURE, newPicture), unmerged = true)

        // The top bar's back arrow returns to the list, which shows the new values too.
        compose.onNode(hasContentDescription(str(R.string.back))).performClick()
        waitForScreenGone(R.string.details_title)
        waitForNode(rowMatcher(updated))
        waitForChecked("Green water bottle", true)
        waitForNode(pictureShowing(TestTags.LIST_PICTURE, newPicture), unmerged = true)
        compose.onNode(hasTestTag(TestTags.ITEM_ROW) and hasText(bottle.title)).assertDoesNotExist()
    }

    // ---- Delete ----

    @Test
    fun deleteAsksFirstThenRemovesTheItemAndReturnsToTheList() {
        val card = items()[1] // "Student card"
        row(card).performClick()
        waitForScreen(R.string.details_title)
        compose.onNode(hasContentDescription(str(R.string.edit))).performClick()
        waitForScreen(R.string.edit_item_title)

        // Cancel keeps it.
        clickText(R.string.delete)
        waitForTag(TestTags.DELETE_DIALOG)
        compose.onNode(hasText(str(R.string.cancel)) and hasClickAction()).performClick()
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(TestTags.DELETE_DIALOG)).fetchSemanticsNodes().isEmpty() }
        assertNotNull(items().firstOrNull { it.key == card.key })

        // Confirm deletes it; Edit and Details both leave, and the list no longer has it.
        clickText(R.string.delete)
        waitForTag(TestTags.DELETE_DIALOG)
        compose.onNode(hasText(str(R.string.delete_confirm)) and hasClickAction()).performClick()
        waitForScreenGone(R.string.edit_item_title)
        waitForScreenGone(R.string.details_title)
        assertTrue(currentRouteIs<ItemList>())
        compose.runOnIdle { assertNull(navController.previousBackStackEntry) } // nothing left under the list
        // Nothing in the app takes the next Back either, so Android leaves the app.
        compose.runOnIdle { assertFalse(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks()) }
        assertNull(items().firstOrNull { it.key == card.key })
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithTag(TestTags.ITEM_ROW).fetchSemanticsNodes().size == 2 }
        compose.onNode(hasTestTag(TestTags.ITEM_ROW) and hasText(card.title)).assertDoesNotExist()
    }

    // ---- Back navigation ----

    @Test
    fun backFromEveryScreenGoesOneStepBackAndChangesNothing() {
        val umbrella = items()[0]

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
        waitForNode(hasTestTag(TestTags.DETAILS_TITLE) and hasText(umbrella.title))
        compose.onNode(hasContentDescription(str(R.string.back))).performClick()
        waitForScreenGone(R.string.details_title)
        assertTrue(currentRouteIs<ItemList>())
        assertEquals(SampleItems.fields, items().map { it.toFields() })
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

    private fun rowMatcher(item: LostItem): SemanticsMatcher =
        hasTestTag(TestTags.ITEM_ROW) and hasText(item.title) and hasText(str(R.string.item_id_label, item.id))

    private fun row(item: LostItem): SemanticsNodeInteraction = compose.onNode(rowMatcher(item))

    /** The node with [tag] shows the picture at [path], and Coil has loaded it. */
    private fun pictureShowing(tag: String, path: String): SemanticsMatcher =
        hasTestTag(tag) and
            SemanticsMatcher.expectValue(PictureSourceKey, path) and
            SemanticsMatcher.expectValue(PictureLoadedKey, true)

    private fun pictureSourceOf(tag: String): String? =
        compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes()
            .firstOrNull()?.config?.getOrNull(PictureSourceKey)

    /** Waits until the form shows a picture other than [previous], loaded, and returns its path. */
    private fun waitForFormPicture(previous: String?): String {
        compose.waitUntil(TIMEOUT) { pictureSourceOf(TestTags.FORM_PICTURE).let { it != null && it != previous } }
        val path = pictureSourceOf(TestTags.FORM_PICTURE)!!
        waitForNode(pictureShowing(TestTags.FORM_PICTURE, path), unmerged = true)
        return path
    }

    /** The photo picker returns [picture], as if the user picked it. */
    private fun stubPhotoPicker(picture: Uri) {
        intending(not(isInternal())).respondWith(
            Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(picture)),
        )
    }

    private fun remoteDocs(uid: String) = (container.itemRemoteSource as InMemoryItemRemoteSource).documentsOf(uid)

    private fun waitForChecked(title: String, checked: Boolean) {
        val matcher = hasContentDescription(str(R.string.mark_returned, title)) and (if (checked) isOn() else isOff())
        waitForNode(matcher)
    }

    private fun waitForNode(matcher: SemanticsMatcher, unmerged: Boolean = false) {
        try {
            compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            compose.onAllNodes(isRoot(), useUnmergedTree = true).printToLog("LostFoundFlowTest")
            throw AssertionError("No node: ${matcher.description}", e)
        }
    }

    private fun checkbox(title: String): SemanticsNodeInteraction =
        compose.onNode(hasContentDescription(str(R.string.mark_returned, title)))

    private fun field(tag: String): SemanticsNodeInteraction = compose.onNode(hasTestTag(tag)).performScrollTo()

    private fun clickText(@StringRes id: Int) {
        compose.onNode(hasText(str(id)) and hasClickAction()).performScrollTo().performClick()
    }

    private fun clickDialogOk() {
        compose.onNode(hasText(str(R.string.ok)) and hasClickAction()).performClick()
    }

    /** The item's time as the app shows it, in the phone's 12 or 24 hour setting. */
    private fun timeOf(item: LostItem): String =
        DateTimeText.time(item.time, is24Hour = DateFormat.is24HourFormat(TestApp.context))

    // The pickers are opened by a tap on the field itself. That also moves the focus there, so the keyboard of
    // the text field before it does not come back and move the form under the next tap.

    /** Opens the date field's picker, taps [day] in the month it shows, and confirms with OK. */
    private fun pickDate(day: LocalDate) {
        field(TestTags.FIELD_DATE).performClick()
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
        field(TestTags.FIELD_TIME).performClick()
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
        // The last match is the one on the dial: at 11:09 the time above the dial also reads "9 minutes".
        compose.onAllNodes(matcher).onLast().performClick()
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
