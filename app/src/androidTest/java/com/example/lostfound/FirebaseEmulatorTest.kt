package com.example.lostfound

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.lostfound.data.AuthError
import com.example.lostfound.data.AuthResult
import com.example.lostfound.data.ItemFields
import com.example.lostfound.data.RemoteException
import com.example.lostfound.data.RemoteItem
import com.example.lostfound.data.SyncError
import com.example.lostfound.data.firebase.FirebaseAuthRepository
import com.example.lostfound.data.firebase.FirebasePictureRemoteStore
import com.example.lostfound.data.firebase.FirestoreItemRemoteSource
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/**
 * The real Firebase classes of the app against the Firebase Local Emulator Suite (Auth, Firestore, Storage)
 * with the committed firestore.rules and storage.rules. No Firebase account is needed: the project id is a
 * "demo-" one, and every option below is a placeholder, not a secret.
 *
 * Runs only when the emulators are up and the instrumentation argument firebaseEmulator=true is given:
 *   firebase emulators:exec --project demo-lostfound --only auth,firestore,storage \
 *     "./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.firebaseEmulator=true"
 * Otherwise every test here is skipped.
 */
@RunWith(AndroidJUnit4::class)
class FirebaseEmulatorTest {

    private val containers = mutableListOf<AppContainer>()

    private val app: FirebaseApp get() = emulatorApp()
    private val auth get() = FirebaseAuth.getInstance(app)
    private val firestore get() = FirebaseFirestore.getInstance(app)
    private val storage get() = FirebaseStorage.getInstance(app)

    @Before
    fun onlyWithTheEmulators() {
        assumeTrue(
            "Firebase emulator tests run only with -Pandroid.testInstrumentationRunnerArguments.firebaseEmulator=true",
            InstrumentationRegistry.getArguments().getString("firebaseEmulator") == "true",
        )
        auth.signOut()
    }

    @After
    fun closeContainers() {
        containers.forEach { it.close() }
        containers.forEach { TestApp.context.deleteDatabase(it.database.openHelper.databaseName) }
    }

    /** A "phone": the app's container with the emulator's Firebase, and a Room file of its own. */
    private fun phone(name: String): AppContainer {
        val database = "emulator-$name-${System.nanoTime()}.db"
        return AppContainer(TestApp.context, firebaseApp = app, databaseName = database).also { containers += it }
    }

    private fun uniqueEmail(name: String) = "$name-${System.nanoTime()}@example.com"

    @Test
    fun firebaseAuthenticationSignsUpSignsOutAndChecksThePassword() = runBlocking {
        val repository = FirebaseAuthRepository(auth)
        val email = uniqueEmail("auth")

        assertEquals(AuthResult.Success, repository.signUp(email, PASSWORD))
        assertEquals(email, repository.currentUser.value?.email)
        repository.signOut()
        assertNull(repository.currentUser.value)

        assertEquals(AuthResult.Failure(AuthError.WrongCredentials), repository.signIn(email, "wrong-password"))
        assertNull(repository.currentUser.value)
        assertEquals(AuthResult.Failure(AuthError.EmailInUse), repository.signUp(email, PASSWORD))
        assertEquals(AuthResult.Failure(AuthError.WeakPassword), repository.signUp(uniqueEmail("weak"), "123"))

        assertEquals(AuthResult.Success, repository.signIn(email, PASSWORD))
        assertEquals(email, repository.currentUser.value?.email)
    }

    @Test
    fun anItemAndItsPictureGoThroughFirestoreAndStorageToASecondPhone() {
        val phoneA = phone("a")
        val email = uniqueEmail("sync")
        runBlocking { assertEquals(AuthResult.Success, phoneA.authRepository.signUp(email, PASSWORD)) }
        val uid = phoneA.authRepository.currentUser.value!!.uid

        // Phone A: a new item with a picture. Room first, then the background sync.
        val added = runBlocking {
            val picture = phoneA.itemRepository.importPicture(TestApp.testPicture("emulator", Color.CYAN).toString())
            phoneA.itemRepository.add(FIELDS.copy(picture = picture))
        }
        waitUntil("phone A sent the item") { pendingOn(phoneA, uid) == 0 }
        assertNull(phoneA.itemRepository.syncStatus.value.error)
        val row = runBlocking { phoneA.database.itemDao().get(added.key) }!!
        assertNotNull(row.pictureUrl)

        val doc = runBlocking { firestore.collection("users").document(uid).collection("items").document(row.remoteId).get().await() }
        assertEquals("Emulator umbrella", doc.getString("title"))
        assertEquals("LF-E001", doc.getString("id"))
        assertEquals("2026-12-23", doc.getString("date"))
        assertEquals("14:30", doc.getString("time"))
        assertEquals(row.pictureUrl, doc.getString("pictureUrl"))
        assertEquals(false, doc.getBoolean("isDeleted"))
        val metadata = runBlocking { pictureRef(uid, row.remoteId).metadata.await() }
        assertEquals("image/jpeg", metadata.contentType)

        // Phone B: the same user with an empty Room. Its first sync pulls the item and downloads the picture.
        val phoneB = phone("b")
        waitUntil("phone B pulled the item") { itemsOn(phoneB).any { it.id == "LF-E001" } }
        val onB = itemsOn(phoneB).first { it.id == "LF-E001" }
        assertEquals("Emulator umbrella", onB.title)
        assertEquals(row.pictureUrl, onB.pictureUrl)
        val localCopy = File(onB.pictureLocalPath!!)
        assertTrue(localCopy.exists() && localCopy.length() > 0)

        // Phone A changes the picture: it replaces the file in Storage, and phone B gets the new one.
        runBlocking {
            val newPicture = phoneA.itemRepository.importPicture(TestApp.testPicture("emulator2", Color.RED).toString())
            assertTrue(phoneA.itemRepository.update(added.key, FIELDS.copy(picture = newPicture)))
        }
        waitUntil("phone A sent the new picture") { pendingOn(phoneA, uid) == 0 }
        phoneB.itemRepository.refresh()
        waitUntil("phone B pulled the new picture") {
            itemsOn(phoneB).first { it.id == "LF-E001" }.pictureLocalPath != onB.pictureLocalPath
        }
        assertFalse(localCopy.exists()) // the old copy is gone

        // A delete on phone A becomes a tombstone, removes the picture, and reaches phone B.
        runBlocking { phoneA.itemRepository.delete(added.key) }
        waitUntil("phone A sent the delete") { pendingOn(phoneA, uid) == 0 }
        val tombstone = runBlocking { firestore.collection("users").document(uid).collection("items").document(row.remoteId).get().await() }
        assertEquals(true, tombstone.getBoolean("isDeleted"))
        try {
            runBlocking { pictureRef(uid, row.remoteId).metadata.await() }
            fail("The picture should be deleted from Storage")
        } catch (e: StorageException) {
            assertEquals(StorageException.ERROR_OBJECT_NOT_FOUND, e.errorCode)
        }
        phoneB.itemRepository.refresh()
        waitUntil("phone B applied the delete") { itemsOn(phoneB).none { it.id == "LF-E001" } }
    }

    @Test
    fun aChangeMadeEarlierButSentLaterIsStillFound() = runBlocking {
        val items = FirestoreItemRemoteSource(firestore)
        val repository = FirebaseAuthRepository(auth)
        repository.signUp(uniqueEmail("late"), PASSWORD)
        val uid = repository.currentUser.value!!.uid
        val keys = RemoteItem("first", "LF-1", "Keys", "", "", "2026-12-23", "09:00", false, null, 2_000, 2_000)
        items.upsert(uid, keys)
        val mark = items.changedSince(uid, 0).single().syncedAt
        assertEquals(emptyList<RemoteItem>(), items.changedSince(uid, mark))

        // Changed at 1000 on a phone without network, sent only now.
        items.upsert(uid, keys.copy(remoteId = "second", title = "Wallet", createdAt = 1_000, updatedAt = 1_000))

        assertEquals(listOf("Wallet"), items.changedSince(uid, mark).map { it.title })
    }

    @Test
    fun theSecurityRulesKeepEachUsersItemsAndPicturesToThemselves() = runBlocking {
        val items = FirestoreItemRemoteSource(firestore)
        val pictures = FirebasePictureRemoteStore(storage)
        val repository = FirebaseAuthRepository(auth)
        val picture = TestApp.testPicture("rules", Color.YELLOW).path!!

        repository.signUp(uniqueEmail("owner"), PASSWORD)
        val owner = repository.currentUser.value!!.uid
        val item = RemoteItem("rules-item", "LF-R1", "Owner's keys", "", "", "2026-12-23", "09:00", false, null, 1, 1)
        items.upsert(owner, item)
        assertEquals(listOf("Owner's keys"), items.changedSince(owner, 0).map { it.title })
        pictures.upload(owner, "rules-item", picture)

        repository.signOut()
        repository.signUp(uniqueEmail("other"), PASSWORD)
        val other = repository.currentUser.value!!.uid

        assertDenied { items.changedSince(owner, 0) }
        assertDenied { items.upsert(owner, item.copy(title = "Not yours")) }
        assertDenied { pictures.download(owner, "rules-item") }
        assertDenied { pictures.upload(owner, "rules-item", picture) }

        // Their own items are fine.
        items.upsert(other, item.copy(title = "Other's wallet"))
        assertEquals(listOf("Other's wallet"), items.changedSince(other, 0).map { it.title })
    }

    // ---- Helpers ----

    private suspend fun assertDenied(block: suspend () -> Unit) {
        try {
            block()
            fail("Expected the security rules to refuse this")
        } catch (e: RemoteException) {
            assertEquals(SyncError.PermissionDenied, e.error)
        }
    }

    private fun pictureRef(uid: String, remoteId: String) = storage.reference.child("users/$uid/items/$remoteId.jpg")

    private fun pendingOn(phone: AppContainer, uid: String): Int = runBlocking { phone.database.itemDao().pendingSync(uid).size }

    private fun itemsOn(phone: AppContainer) = runBlocking { phone.itemRepository.items.first() }

    private fun waitUntil(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (!condition()) {
            if (System.currentTimeMillis() > end) fail("Timed out: $what")
            Thread.sleep(200)
        }
    }

    companion object {
        private const val PASSWORD = "secret123"
        private const val TIMEOUT = 30_000L
        private const val EMULATOR_HOST = "10.0.2.2" // the computer, seen from an Android emulator

        private val FIELDS = ItemFields(
            title = "Emulator umbrella",
            id = "LF-E001",
            phone = "050-000-0000",
            location = "Main gate",
            date = LocalDate.of(2026, 12, 23),
            time = LocalTime.of(14, 30),
        )

        private var emulatorApp: FirebaseApp? = null

        /**
         * A Firebase app for the demo project, pointed at the emulators once (useEmulator must come before
         * any other call). The options are placeholders that the emulators accept; they are not secrets.
         */
        @Synchronized
        fun emulatorApp(): FirebaseApp {
            emulatorApp?.let { return it }
            val options = FirebaseOptions.Builder()
                .setProjectId("demo-lostfound")
                .setApplicationId("1:123456789012:android:0123456789abcdef")
                .setApiKey("demo-api-key-not-a-secret")
                .setStorageBucket("demo-lostfound.appspot.com")
                .build()
            val app = FirebaseApp.initializeApp(TestApp.context, options, "emulator")
            FirebaseAuth.getInstance(app).useEmulator(EMULATOR_HOST, 9099)
            FirebaseFirestore.getInstance(app).useEmulator(EMULATOR_HOST, 8080)
            FirebaseStorage.getInstance(app).useEmulator(EMULATOR_HOST, 9199)
            emulatorApp = app
            return app
        }
    }
}
