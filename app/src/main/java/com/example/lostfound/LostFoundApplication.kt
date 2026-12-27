package com.example.lostfound

import android.app.Application
import com.example.lostfound.data.InMemoryItemRepository
import com.example.lostfound.data.ItemRepository
import com.example.lostfound.data.SampleItems

/** The app's one container of shared objects. ViewModel factories take what they need from here. */
class AppContainer {
    /** The one repository that every screen shares. It starts with the sample items. */
    val itemRepository: ItemRepository = InMemoryItemRepository(SampleItems.fields)
}

/** Creates the [AppContainer] once per process. Named in the manifest's `android:name`. */
class LostFoundApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer()
    }
}
