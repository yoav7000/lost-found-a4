package com.example.lostfound

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/**
 * Gives each UI test a clean app: a new [AppContainer] with the in-memory auth and remote stand-ins and a
 * Room file of its own (so a test never touches the app's real data on a phone).
 */
object TestApp {
    const val DATABASE = "lost-found-test.db"
    const val EMAIL = "test@example.com"
    const val PASSWORD = "secret123"

    val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val app: LostFoundApplication get() = context.applicationContext as LostFoundApplication

    /**
     * Swaps in a new container. With [keepData] the new container opens the same Room file again, which is
     * what an app restart does; the in-memory accounts start empty, as after a restart.
     */
    fun freshContainer(keepData: Boolean = false): AppContainer {
        app.container.close()
        if (!keepData) context.deleteDatabase(DATABASE)
        val container = AppContainer(context, firebaseApp = null, databaseName = DATABASE, offlineAuthDelayMillis = 200)
        app.replaceContainer(container)
        return container
    }

    /** A small PNG of one colour in the app's cache, as a file:// uri, to stand in for a picked photo. */
    fun testPicture(name: String, color: Int): Uri {
        val file = File(context.cacheDir, "$name.png")
        val bitmap = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }
}
