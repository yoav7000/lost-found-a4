package com.example.lostfound.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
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
import com.example.lostfound.ui.login.LoginRoute
import com.example.lostfound.ui.login.LoginViewModel
import com.example.lostfound.ui.newitem.NewItemRoute
import com.example.lostfound.ui.newitem.NewItemViewModel
import com.example.lostfound.ui.signup.SignUpRoute
import com.example.lostfound.ui.signup.SignUpViewModel

/**
 * The app's navigation graph. The start destination comes from the auth state: the list when [signedIn],
 * Login otherwise, so the item screens open only after login. Each destination gets its own ViewModel,
 * scoped to its back stack entry, so the ViewModel's SavedStateHandle holds that route's arguments.
 *
 * Navigation happens only here. Screens report "the user wants to go there" through lambdas, and they call
 * onSignedIn/onSignedOut/onDone/onSaved/onDeleted only when their ViewModel's state says so.
 *
 * [signedIn] is the auth state when the app started; [hasUser] is the auth state now.
 */
@Composable
fun LostFoundNavHost(
    signedIn: Boolean,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    hasUser: Boolean = signedIn,
) {
    // After login, sign up and sign out nothing is left under the new screen: back exits the app.
    fun goToClearingEverything(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.id) { inclusive = true }
        }
    }

    NavHost(navController = navController, startDestination = if (signedIn) ItemList else Login, modifier = modifier) {
        composable<Login> { entry ->
            LoginRoute(
                viewModel = viewModel(factory = LoginViewModel.Factory),
                onSignedIn = { goToClearingEverything(ItemList) },
                onSignUpClick = { entry.ifResumed { navController.navigate(SignUp) } },
            )
        }
        composable<SignUp> { entry ->
            SignUpRoute(
                viewModel = viewModel(factory = SignUpViewModel.Factory),
                onSignedUp = { goToClearingEverything(ItemList) },
                onBack = { entry.ifResumed { navController.popBackStack() } },
            )
        }
        composable<ItemList> { entry ->
            ItemListRoute(
                viewModel = viewModel(factory = ItemListViewModel.Factory),
                onItemClick = { key -> entry.ifResumed { navController.navigate(ItemDetails(key)) } },
                onAddClick = { entry.ifResumed { navController.navigate(NewItem) } },
                // Not only while resumed: the list may find nobody signed in while it is still opening.
                onSignedOut = { goToClearingEverything(Login) },
            )
        }
        composable<NewItem> { entry ->
            NewItemRoute(
                viewModel = viewModel(factory = NewItemViewModel.Factory),
                onBack = { entry.ifResumed { navController.popBackStack() } },
                onDone = { navController.popBackStack<NewItem>(inclusive = true) },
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
                onSaved = { navController.popBackStack<EditItem>(inclusive = true) },
                // Details of a deleted item has nothing to show, so go straight back to the list.
                onDeleted = { navController.popBackStack(ItemList, inclusive = false) },
            )
        }
    }

    // Nobody is signed in (any more) on New item, details or edit: the session ended, or Android restored the
    // screen after killing the process and the offline accounts are gone. The list leaves by itself.
    LaunchedEffect(hasUser) {
        val screen = navController.currentDestination
        val needsUser = screen != null && !screen.hasRoute<Login>() && !screen.hasRoute<SignUp>() && !screen.hasRoute<ItemList>()
        if (!hasUser && needsUser) goToClearingEverything(Login)
    }
}

/**
 * Runs [block] only while this destination is the resumed one. A second tap during the screen change (for
 * example a double tap on back) would otherwise pop one screen too many.
 *
 * Only for taps. What comes from the state (onSignedIn, onDone, onSaved, onDeleted) is sent once, so skipping it
 * would leave the user on a screen that can do nothing more. onDone and onSaved name the screen to pop, so they
 * never pop another.
 */
private inline fun NavBackStackEntry.ifResumed(block: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) block()
}
