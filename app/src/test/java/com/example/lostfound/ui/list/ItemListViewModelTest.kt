package com.example.lostfound.ui.list

import com.example.lostfound.data.InMemoryItemRepository
import com.example.lostfound.data.SampleItems
import com.example.lostfound.ui.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class ItemListViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = InMemoryItemRepository(SampleItems.fields)

    @Test
    fun startsLoadingThenShowsEveryItem() = runTest {
        val viewModel = ItemListViewModel(repository)
        assertEquals(ItemListUiState.Loading, viewModel.uiState.value)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        assertEquals(ItemListUiState.Content(SampleItems.items), viewModel.uiState.value)
    }

    @Test
    fun anEmptyRepositoryGivesAnEmptyContent() = runTest {
        val viewModel = ItemListViewModel(InMemoryItemRepository())
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertEquals(ItemListUiState.Content(emptyList()), viewModel.uiState.value)
    }

    @Test
    fun returnedChangedUpdatesTheRepositoryAndTheState() = runTest {
        val viewModel = ItemListViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        val umbrella = SampleItems.items[0]

        viewModel.onEvent(ItemListEvent.ReturnedChanged(umbrella.key, true))

        assertTrue(repository.items.first()[0].isReturned)
        val state = viewModel.uiState.value as ItemListUiState.Content
        assertTrue(state.items[0].isReturned)
        assertEquals(SampleItems.items.drop(1), state.items.drop(1))
    }

    @Test
    fun theListFollowsChangesMadeElsewhere() = runTest {
        val viewModel = ItemListViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        val added = repository.add(
            SampleItems.fields[0].copy(title = "Keys", id = "LF-2000", date = LocalDate.of(2026, 12, 1), time = LocalTime.NOON),
        )

        val state = viewModel.uiState.value as ItemListUiState.Content
        assertEquals(4, state.items.size)
        assertEquals(added, state.items.last())
    }
}
