package com.example.lostfound

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.local.ItemEntity
import com.example.lostfound.ui.common.PictureLoadedKey
import com.example.lostfound.ui.common.PictureSourceKey
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.navigation.LostFoundNavHost
import com.example.lostfound.ui.theme.LostFoundTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Room keeps the items across a restart, and the list loads them in pages. */
@RunWith(AndroidJUnit4::class)
class PagingAndRestartTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun showList() {
        compose.setContent { LostFoundTheme { LostFoundNavHost(signedIn = true) } }
    }

    private fun waitForNode(matcher: SemanticsMatcher, unmerged: Boolean = false) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(matcher, useUnmergedTree = unmerged).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun itemsAndTheirPicturesSurviveAnAppRestart() {
        val before = TestApp.freshContainer()
        val picture = runBlocking {
            before.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD)
            val path = before.itemRepository.importPicture(TestApp.testPicture("restart", Color.MAGENTA).toString())
            before.itemRepository.add(
                ItemFields("Laptop charger", "LF-7001", "", "Room 204", LocalDate.of(2026, 12, 22), LocalTime.of(11, 0), picture = path),
            )
            path
        }
        // Let the background sync finish before the "restart" closes this container.
        compose.waitUntil(TIMEOUT) {
            runBlocking { before.database.itemDao().pendingSync(before.authRepository.currentUser.value!!.uid) }.isEmpty()
        }

        // A restart: a new container opens the same Room file again; the in-memory accounts start empty, and
        // signing up again with the same email gives the same user.
        val after = TestApp.freshContainer(keepData = true)
        runBlocking { after.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD) }
        val items = runBlocking { after.itemRepository.items.first() }
        assertEquals(listOf("Laptop charger"), items.map { it.title })
        assertEquals(picture, items.single().pictureLocalPath)
        assertTrue(File(picture).exists())

        showList()
        waitForNode(hasTestTag(TestTags.ITEM_ROW) and hasText("Laptop charger"))
        waitForNode(
            hasTestTag(TestTags.LIST_PICTURE) and
                SemanticsMatcher.expectValue(PictureSourceKey, picture) and
                SemanticsMatcher.expectValue(PictureLoadedKey, true),
            unmerged = true,
        )
    }

    @Test
    fun theListLoadsMoreThanOnePageWhenScrolledToTheEnd() {
        val container = TestApp.freshContainer()
        runBlocking {
            container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD)
            val uid = container.authRepository.currentUser.value!!.uid
            container.database.itemDao().insertAll((1..ITEMS).map { seeded(uid, it) })
        }
        showList()

        // Newest first: item 100 is at the top. Item 001 is far beyond the first load (three pages of 20).
        waitForNode(hasTestTag(TestTags.ITEM_ROW) and hasText(title(ITEMS)))
        val oldest = hasTestTag(TestTags.ITEM_ROW) and hasText(title(1))
        assertTrue(compose.onAllNodes(oldest).fetchSemanticsNodes().isEmpty())

        var swipes = 0
        while (compose.onAllNodes(oldest).fetchSemanticsNodes().isEmpty() && swipes < MAX_SWIPES) {
            compose.onNode(hasTestTag(TestTags.ITEM_LIST)).performTouchInput { swipeUp() }
            compose.waitForIdle()
            Thread.sleep(100) // let Room answer the next page
            swipes++
        }
        compose.onNode(oldest).assertIsDisplayed()
    }

    @Test
    fun aNewItemIsVisibleAtTheTopOfALongList() {
        val container = TestApp.freshContainer()
        runBlocking {
            container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD)
            val uid = container.authRepository.currentUser.value!!.uid
            container.database.itemDao().insertAll((1..ITEMS).map { seeded(uid, it) })
        }
        showList()
        waitForNode(hasTestTag(TestTags.ITEM_ROW) and hasText(title(ITEMS)))

        // Another screen covers the list while the item is saved, as with New item.
        compose.onNode(hasContentDescription(TestApp.context.getString(R.string.add_item))).performClick()
        waitForNode(hasTestTag(TestTags.FIELD_TITLE))
        runBlocking {
            container.itemRepository.add(
                ItemFields("Just reported", "LF-NEW", "", "", LocalDate.of(2026, 12, 22), LocalTime.of(11, 0)),
            )
        }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        waitForNode(hasTestTag(TestTags.ITEM_ROW) and hasText("Just reported"))
        compose.onNode(hasTestTag(TestTags.ITEM_ROW) and hasText("Just reported")).assertIsDisplayed()
    }

    private fun title(n: Int) = "Seeded item %03d".format(n)

    private fun seeded(uid: String, n: Int) = ItemEntity(
        remoteId = "seeded-$n",
        ownerUid = uid,
        visibleId = "LF-S%03d".format(n),
        title = title(n),
        phone = "",
        location = "",
        reportDate = "2026-12-01",
        reportTime = "10:00",
        isReturned = false,
        pictureLocalPath = null,
        pictureUrl = null,
        createdAt = n.toLong(),
        updatedAt = n.toLong(),
        needsSync = false,
        pictureNeedsUpload = false,
    )

    private companion object {
        const val TIMEOUT = 10_000L
        const val ITEMS = 100
        const val MAX_SWIPES = 60
    }
}
