package com.example.lostfound.ui.list

import androidx.paging.testing.asSnapshot
import com.example.lostfound.data.SampleItems
import com.example.lostfound.data.SyncError
import com.example.lostfound.data.SyncStatus
import com.example.lostfound.data.offline.InMemoryAuthRepository
import com.example.lostfound.testing.FakeItemRepository
import com.example.lostfound.ui.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ItemListViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = FakeItemRepository(SampleItems.fields)
    private val auth = InMemoryAuthRepository(delayMillis = 0)

    private suspend fun TestScope.signedInViewModel(): ItemListViewModel {
        auth.signUp("test@example.com", "secret123")
        val viewModel = ItemListViewModel(repository, auth)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        return viewModel
    }

    @Test
    fun aSignedInUserSeesTheirListWithTheOfflineNotice() = runTest {
        val viewModel = signedInViewModel()
        assertEquals(
            ItemListUiState.Content(email = "test@example.com", offlineMode = true),
            viewModel.uiState.value,
        )
    }

    @Test
    fun theItemsComeFromTheRepositoryInPages() = runTest {
        val viewModel = signedInViewModel()
        assertEquals(SampleItems.items, viewModel.pagedItems.asSnapshot())
    }

    @Test
    fun withNobodySignedInTheStateIsSignedOut() = runTest {
        val viewModel = ItemListViewModel(repository, auth)
        assertEquals(ItemListUiState.SignedOut, viewModel.uiState.value)
    }

    @Test
    fun signOutSignsOutAndTheStateSaysSoSoTheScreenLeaves() = runTest {
        val viewModel = signedInViewModel()
        viewModel.onEvent(ItemListEvent.SignOut)
        assertEquals(null, auth.currentUser.value)
        assertEquals(ItemListUiState.SignedOut, viewModel.uiState.value)
    }

    @Test
    fun returnedChangedUpdatesTheRepository() = runTest {
        val viewModel = signedInViewModel()
        val umbrella = SampleItems.items[0]
        viewModel.onEvent(ItemListEvent.ReturnedChanged(umbrella.key, true))
        assertTrue(repository.items.first()[0].isReturned)
        assertEquals(SampleItems.items.drop(1), repository.items.first().drop(1))
    }

    @Test
    fun theSyncStatusShowsInTheState() = runTest {
        val viewModel = signedInViewModel()
        repository.setSyncStatus(SyncStatus(isSyncing = true))
        assertEquals(true, (viewModel.uiState.value as ItemListUiState.Content).isSyncing)

        repository.setSyncStatus(SyncStatus(error = SyncError.Network))
        val state = viewModel.uiState.value as ItemListUiState.Content
        assertEquals(false, state.isSyncing)
        assertEquals(SyncError.Network, state.syncError)
    }

    @Test
    fun dismissClearsTheSyncErrorAndRefreshRetries() = runTest {
        val viewModel = signedInViewModel()
        repository.setSyncStatus(SyncStatus(error = SyncError.PermissionDenied))

        viewModel.onEvent(ItemListEvent.SyncErrorDismissed)
        assertEquals(null, (viewModel.uiState.value as ItemListUiState.Content).syncError)

        repository.setSyncStatus(SyncStatus(error = SyncError.Network))
        viewModel.onEvent(ItemListEvent.Refresh)
        assertEquals(1, repository.refreshCount)
        assertEquals(null, (viewModel.uiState.value as ItemListUiState.Content).syncError)
    }
}
