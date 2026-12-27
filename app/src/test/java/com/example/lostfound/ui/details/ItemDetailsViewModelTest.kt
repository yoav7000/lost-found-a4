package com.example.lostfound.ui.details

import androidx.lifecycle.SavedStateHandle
import com.example.lostfound.data.InMemoryItemRepository
import com.example.lostfound.data.SampleItems
import com.example.lostfound.data.toFields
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

@OptIn(ExperimentalCoroutinesApi::class)
class ItemDetailsViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val repository = InMemoryItemRepository(SampleItems.fields)

    /** The SavedStateHandle that Navigation builds for the route ItemDetails(key). */
    private fun viewModelFor(key: Long) = ItemDetailsViewModel(SavedStateHandle(mapOf("key" to key)), repository)

    @Test
    fun readsTheKeyFromTheRouteAndShowsThatItem() = runTest {
        val card = SampleItems.items[1]
        val viewModel = viewModelFor(card.key)
        assertEquals(card.key, viewModel.key)
        assertEquals(ItemDetailsUiState.Loading, viewModel.uiState.value)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        assertEquals(ItemDetailsUiState.Content(card), viewModel.uiState.value)
    }

    @Test
    fun anUnknownKeyIsNotFound() = runTest {
        val viewModel = viewModelFor(999L)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        assertEquals(ItemDetailsUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun showsTheNewValuesAfterAnEditElsewhere() = runTest {
        val umbrella = SampleItems.items[0]
        val viewModel = viewModelFor(umbrella.key)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        repository.update(umbrella.key, umbrella.toFields().copy(title = "Red umbrella", id = "LF-5000"))

        val item = (viewModel.uiState.value as ItemDetailsUiState.Content).item
        assertEquals("Red umbrella", item.title)
        assertEquals("LF-5000", item.id)
        assertEquals(umbrella.key, item.key)
    }

    @Test
    fun becomesNotFoundWhenTheItemIsDeleted() = runTest {
        val umbrella = SampleItems.items[0]
        val viewModel = viewModelFor(umbrella.key)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        repository.delete(umbrella.key)

        assertEquals(ItemDetailsUiState.NotFound, viewModel.uiState.value)
    }

    @Test
    fun toggleReturnedFlipsTheStatusBothWays() = runTest {
        val umbrella = SampleItems.items[0] // not returned
        val viewModel = viewModelFor(umbrella.key)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.onEvent(ItemDetailsEvent.ToggleReturned)
        assertTrue((viewModel.uiState.value as ItemDetailsUiState.Content).item.isReturned)
        assertTrue(repository.item(umbrella.key).first()!!.isReturned)

        viewModel.onEvent(ItemDetailsEvent.ToggleReturned)
        assertEquals(false, (viewModel.uiState.value as ItemDetailsUiState.Content).item.isReturned)
    }
}
