package com.example.lostfound

import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.lostfound.ui.common.TestTags
import com.example.lostfound.ui.navigation.ItemList
import com.example.lostfound.ui.navigation.Login
import com.example.lostfound.ui.navigation.LostFoundNavHost
import com.example.lostfound.ui.navigation.SignUp
import com.example.lostfound.ui.theme.LostFoundTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Login, sign up and sign out on the real [LostFoundNavHost], with the in-memory accounts of offline mode
 * (the same screens and ViewModels that Firebase Authentication uses).
 */
@RunWith(AndroidJUnit4::class)
class AuthFlowTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var container: AppContainer
    private lateinit var navController: NavHostController

    private fun str(@StringRes id: Int, vararg args: Any): String = TestApp.context.getString(id, *args)

    @Before
    fun setUp() {
        container = TestApp.freshContainer()
    }

    private fun start(signedIn: Boolean) {
        compose.setContent {
            navController = rememberNavController()
            LostFoundTheme { LostFoundNavHost(signedIn = signedIn, navController = navController) }
        }
    }

    private fun createAccountAndSignOut() = runBlocking {
        container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD)
        container.authRepository.signOut()
    }

    @Test
    fun theItemScreensAreBehindLogin() {
        start(signedIn = false)
        waitForTag(TestTags.FIELD_EMAIL)
        assertTrue(currentRouteIs<Login>())
        compose.onNode(hasTestTag(TestTags.OFFLINE_NOTICE)).assertIsDisplayed()
        compose.onNode(hasContentDescription(str(R.string.add_item))).assertDoesNotExist()
    }

    @Test
    fun signUpCreatesTheAccountAndOpensTheEmptyListWithNothingUnderIt() {
        start(signedIn = false)
        waitForTag(TestTags.FIELD_EMAIL)
        compose.onNode(hasText(str(R.string.go_to_sign_up)) and hasClickAction()).performClick()
        waitForText(R.string.sign_up_heading)
        assertTrue(currentRouteIs<SignUp>())

        field(TestTags.FIELD_EMAIL).performTextReplacement(TestApp.EMAIL)
        field(TestTags.FIELD_PASSWORD).performTextReplacement(TestApp.PASSWORD)
        field(TestTags.FIELD_CONFIRM_PASSWORD).performTextReplacement(TestApp.PASSWORD)
        compose.onNode(hasTestTag(TestTags.AUTH_SUBMIT)).performScrollTo().performClick()

        waitForText(R.string.list_empty)
        assertTrue(currentRouteIs<ItemList>())
        compose.runOnIdle { assertNull(navController.previousBackStackEntry) }
        assertEquals(TestApp.EMAIL, container.authRepository.currentUser.value?.email)
    }

    @Test
    fun signUpShowsErrorsForBadInputAndForAnEmailThatIsTaken() {
        createAccountAndSignOut()
        start(signedIn = false)
        waitForTag(TestTags.FIELD_EMAIL)
        compose.onNode(hasText(str(R.string.go_to_sign_up)) and hasClickAction()).performClick()
        waitForText(R.string.sign_up_heading)

        field(TestTags.FIELD_EMAIL).performTextReplacement("not-an-email")
        field(TestTags.FIELD_PASSWORD).performTextReplacement("12345")
        field(TestTags.FIELD_CONFIRM_PASSWORD).performTextReplacement("12346")
        compose.onNode(hasTestTag(TestTags.AUTH_SUBMIT)).performScrollTo().performClick()
        waitForText(R.string.error_invalid_email)
        compose.onNode(hasText(str(R.string.error_password_too_short))).assertIsDisplayed()
        compose.onNode(hasText(str(R.string.error_password_mismatch))).performScrollTo().assertIsDisplayed()
        assertTrue(currentRouteIs<SignUp>())

        field(TestTags.FIELD_EMAIL).performTextReplacement(TestApp.EMAIL)
        field(TestTags.FIELD_PASSWORD).performTextReplacement("another123")
        field(TestTags.FIELD_CONFIRM_PASSWORD).performTextReplacement("another123")
        compose.onNode(hasTestTag(TestTags.AUTH_SUBMIT)).performScrollTo().performClick()
        waitForTag(TestTags.AUTH_ERROR)
        compose.onNode(hasTestTag(TestTags.AUTH_ERROR)).assertTextEquals(str(R.string.auth_error_email_in_use))
        assertTrue(currentRouteIs<SignUp>())
        assertNull(container.authRepository.currentUser.value)
    }

    @Test
    fun loginWithAWrongPasswordFailsAndWithTheRightOneOpensTheList() {
        createAccountAndSignOut()
        start(signedIn = false)
        waitForTag(TestTags.FIELD_EMAIL)

        field(TestTags.FIELD_EMAIL).performTextReplacement(TestApp.EMAIL)
        field(TestTags.FIELD_PASSWORD).performTextReplacement("wrong-password")
        compose.onNode(hasTestTag(TestTags.AUTH_SUBMIT)).performScrollTo().performClick()
        waitForTag(TestTags.AUTH_ERROR)
        compose.onNode(hasTestTag(TestTags.AUTH_ERROR)).assertTextEquals(str(R.string.auth_error_wrong_credentials))
        assertTrue(currentRouteIs<Login>())
        assertNull(container.authRepository.currentUser.value)

        field(TestTags.FIELD_PASSWORD).performTextReplacement(TestApp.PASSWORD)
        compose.onNode(hasTestTag(TestTags.AUTH_ERROR)).assertDoesNotExist()
        compose.onNode(hasTestTag(TestTags.AUTH_SUBMIT)).performScrollTo().performClick()

        waitForText(R.string.list_empty)
        assertTrue(currentRouteIs<ItemList>())
        compose.runOnIdle { assertNull(navController.previousBackStackEntry) }
    }

    @Test
    fun signOutReturnsToLoginAndLeavesNothingUnderIt() {
        runBlocking { container.authRepository.signUp(TestApp.EMAIL, TestApp.PASSWORD) }
        start(signedIn = true)
        waitForText(R.string.list_empty)

        compose.onNode(hasContentDescription(str(R.string.sign_out))).performClick()

        waitForTag(TestTags.FIELD_EMAIL)
        assertTrue(currentRouteIs<Login>())
        compose.runOnIdle { assertNull(navController.previousBackStackEntry) }
        assertNull(container.authRepository.currentUser.value)
    }

    // ---- Helpers ----

    private inline fun <reified T : Any> currentRouteIs(): Boolean = compose.runOnIdle {
        navController.currentBackStackEntry?.destination?.hasRoute<T>() == true
    }

    private fun field(tag: String) = compose.onNode(hasTestTag(tag)).performScrollTo()

    private fun waitForTag(tag: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(@StringRes id: Int) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasText(str(id))).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
