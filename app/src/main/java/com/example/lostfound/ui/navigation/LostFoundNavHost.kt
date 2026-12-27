package com.example.lostfound.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.lostfound.ui.details.ItemDetailsRoute
import com.example.lostfound.ui.details.ItemDetailsViewModel
import com.example.lostfound.ui.edit.EditItemRoute
import com.example.lostfound.ui.edit.EditItemViewModel
import com.example.lostfound.ui.list.ItemListRoute
import com.example.lostfound.ui.list.ItemListViewModel
import com.example.lostfound.ui.newitem.NewItemRoute
import com.example.lostfound.ui.newitem.NewItemViewModel

/**
 * The app's navigation graph. Each destination gets its own ViewModel, scoped to its back stack entry, so
 * the ViewModel's SavedStateHandle holds that route's arguments (the item's key).
 *
 * Navigation happens only here. Screens report "the user wants to go there" through lambdas, and they call
 * onDone/onSaved/onDeleted only when their ViewModel's state says that the work finished.
 */
@Composable
fun LostFoundNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(navController = navController, startDestination = ItemList, modifier = modifier) {
        composable<ItemList> { entry ->
            ItemListRoute(
                viewModel = viewModel(factory = ItemListViewModel.Factory),
                onItemClick = { key -> entry.ifResumed { navController.navigate(ItemDetails(key)) } },
                onAddClick = { entry.ifResumed { navController.navigate(NewItem) } },
            )
        }
        composable<NewItem> { entry ->
            NewItemRoute(
                viewModel = viewModel(factory = NewItemViewModel.Factory),
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onDone = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable<ItemDetails> { entry ->
            ItemDetailsRoute(
                viewModel = viewModel(factory = ItemDetailsViewModel.Factory),
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onEdit = { key -> entry.ifResumed { navController.navigate(EditItem(key)) } },
            )
        }
        composable<EditItem> { entry ->
            EditItemRoute(
                viewModel = viewModel(factory = EditItemViewModel.Factory),
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onSaved = { entry.ifResumed { navController.popBackStack() } },
                // Details of a deleted item has nothing to show, so go straight back to the list.
                onDeleted = { entry.ifResumed { navController.popBackStack(ItemList, inclusive = false) } },
            )
        }
    }
}

/**
 * Runs [block] only while this destination is the resumed one. A second tap during the screen change (for
 * example a double tap on back) would otherwise pop one screen too many.
 */
private inline fun NavBackStackEntry.ifResumed(block: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) block()
}
