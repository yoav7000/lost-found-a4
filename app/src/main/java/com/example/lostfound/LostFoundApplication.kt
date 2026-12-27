package com.example.lostfound

import android.app.Application
import android.content.Context
import com.example.lostfound.data.AuthRepository
import com.example.lostfound.data.ItemRemoteSource
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.OfflineFirstItemRepository
import com.example.lostfound.data.PictureRemoteStore
import com.example.lostfound.data.PictureStore
import com.example.lostfound.data.firebase.FirebaseAuthRepository
import com.example.lostfound.data.firebase.FirebasePictureRemoteStore
import com.example.lostfound.data.firebase.FirestoreItemRemoteSource
import com.example.lostfound.data.local.AppDatabase
import com.example.lostfound.data.local.FilePictureStore
import com.example.lostfound.data.offline.InMemoryAuthRepository
import com.example.lostfound.data.offline.InMemoryItemRemoteSource
import com.example.lostfound.data.offline.InMemoryPictureRemoteStore
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * The app's one container of shared objects (manual constructor injection). ViewModel factories take what
 * they need from here.
 *
 * With [firebaseApp] (the default app that google-services.json sets up) it uses Firebase Auth, Firestore
 * and Storage; without it, the in-memory stand-ins (offline mode). Room and the picture files are used in
 * both cases.
 */
class AppContainer(
    context: Context,
    firebaseApp: FirebaseApp? = defaultFirebaseApp(context),
    databaseName: String = AppDatabase.NAME,
    offlineAuthDelayMillis: Long = 400,
) {
    private val appContext = context.applicationContext

    /** False in offline mode. */
    val usesFirebase: Boolean = firebaseApp != null

    /** Lives as long as the container: the repository's background syncs run here. */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: AppDatabase = AppDatabase.create(appContext, databaseName)

    val pictureStore: PictureStore = FilePictureStore(appContext)

    val authRepository: AuthRepository =
        if (firebaseApp != null) {
            FirebaseAuthRepository(FirebaseAuth.getInstance(firebaseApp))
        } else {
            InMemoryAuthRepository(offlineAuthDelayMillis)
        }

    val itemRemoteSource: ItemRemoteSource =
        if (firebaseApp != null) FirestoreItemRemoteSource(FirebaseFirestore.getInstance(firebaseApp)) else InMemoryItemRemoteSource()

    val pictureRemoteStore: PictureRemoteStore =
        if (firebaseApp != null) FirebasePictureRemoteStore(FirebaseStorage.getInstance(firebaseApp)) else InMemoryPictureRemoteStore()

    val itemRepository: ItemRepository = OfflineFirstItemRepository(
        dao = database.itemDao(),
        remote = itemRemoteSource,
        pictureRemote = pictureRemoteStore,
        pictures = pictureStore,
        currentUser = authRepository.currentUser,
        scope = applicationScope,
    )

    /** Stops the background work and closes the database (tests, which build a container per test). */
    fun close() {
        applicationScope.cancel()
        database.close()
    }

    companion object {
        /** The default Firebase app, if google-services.json was in the build and Firebase started. */
        fun defaultFirebaseApp(context: Context): FirebaseApp? =
            if (BuildConfig.FIREBASE_CONFIGURED) {
                FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            } else {
                null
            }
    }
}

/** Creates the [AppContainer] once per process. Named in the manifest's `android:name`. */
class LostFoundApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** Swaps in another container, for the instrumented tests. The old one is closed. */
    fun replaceContainer(newContainer: AppContainer) {
        if (::container.isInitialized) container.close()
        container = newContainer
    }
}
