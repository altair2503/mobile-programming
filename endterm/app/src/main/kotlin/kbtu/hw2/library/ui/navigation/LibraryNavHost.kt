package kbtu.hw2.library.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kbtu.hw2.library.domain.SessionState
import kbtu.hw2.library.ui.AppViewModelFactory
import kbtu.hw2.library.ui.auth.AuthScreen
import kbtu.hw2.library.ui.auth.AuthViewModel
import kbtu.hw2.library.ui.common.SignInPrompts
import kbtu.hw2.library.ui.detail.BookDetailScreen
import kbtu.hw2.library.ui.detail.BookDetailViewModel
import kbtu.hw2.library.ui.discover.DiscoverScreen
import kbtu.hw2.library.ui.discover.DiscoverViewModel
import kbtu.hw2.library.ui.form.BookFormScreen
import kbtu.hw2.library.ui.form.BookFormViewModel
import kbtu.hw2.library.ui.library.LibraryScreen
import kbtu.hw2.library.ui.library.LibraryViewModel
import kbtu.hw2.library.ui.loans.LoansScreen
import kbtu.hw2.library.ui.loans.LoansViewModel
import kbtu.hw2.library.ui.profile.ProfileScreen
import kbtu.hw2.library.ui.profile.ProfileViewModel
import kbtu.hw2.library.ui.session.SessionViewModel

@Composable
fun LibraryNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val bookIdArgument = listOf(navArgument(Routes.ARG_BOOK_ID) { type = NavType.StringType })
    val sessionViewModel: SessionViewModel = viewModel(factory = AppViewModelFactory.Factory)
    val session by sessionViewModel.state.collectAsStateWithLifecycle()

    // A guest tried a restricted action (Borrow, Return, Delete, ...): open sign-in.
    // After signing in, the user returns to the screen they came from.
    LaunchedEffect(Unit) {
        SignInPrompts.requests.collect {
            if (session !is SessionState.SignedIn) {
                navController.navigate(Routes.SIGN_IN) { launchSingleTop = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        modifier = modifier,
    ) {
        composable(Routes.LIBRARY) {
            val viewModel: LibraryViewModel = viewModel(factory = AppViewModelFactory.Factory)
            LibraryScreen(
                viewModel = viewModel,
                onOpenBook = { id -> navController.navigate(Routes.book(id)) },
                onAddBook = { navController.navigate(Routes.NEW_BOOK) },
                onOpenLoans = { navController.navigate(Routes.LOANS) },
                onOpenDiscover = { navController.navigate(Routes.DISCOVER) },
                onOpenAccount = {
                    navController.navigate(
                        if (session is SessionState.SignedIn) Routes.PROFILE else Routes.SIGN_IN,
                    )
                },
            )
        }

        composable(Routes.DISCOVER) {
            val viewModel: DiscoverViewModel = viewModel(factory = AppViewModelFactory.Factory)
            DiscoverScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.LOANS) {
            val viewModel: LoansViewModel = viewModel(factory = AppViewModelFactory.Factory)
            LoansScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.BOOK, arguments = bookIdArgument) {
            val viewModel: BookDetailViewModel = viewModel(factory = AppViewModelFactory.Factory)
            BookDetailScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(Routes.editBook(id)) },
            )
        }

        composable(Routes.NEW_BOOK) {
            RequireSignedIn(session, navController, Routes.NEW_BOOK) {
                val viewModel: BookFormViewModel = viewModel(factory = AppViewModelFactory.Factory)
                BookFormScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.EDIT_BOOK, arguments = bookIdArgument) {
            RequireSignedIn(session, navController, Routes.EDIT_BOOK) {
                val viewModel: BookFormViewModel = viewModel(factory = AppViewModelFactory.Factory)
                BookFormScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable(Routes.SIGN_IN) {
            val viewModel: AuthViewModel = viewModel(factory = AppViewModelFactory.Factory)
            AuthScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onSignedIn = { navController.popBackStack() },
            )
        }

        composable(Routes.PROFILE) {
            // If the session ends while this screen is open (sign-out or expired token), leave it.
            LaunchedEffect(session) {
                if (session == SessionState.Guest) navController.popBackStack()
            }
            val viewModel: ProfileViewModel = viewModel(factory = AppViewModelFactory.Factory)
            ProfileScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

/**
 * Role guard for restricted screens. Guests are sent to sign-in and the
 * restricted screen is removed from the back stack.
 */
@Composable
private fun RequireSignedIn(
    state: SessionState,
    navController: NavHostController,
    restrictedRoute: String,
    content: @Composable () -> Unit,
) {
    when (state) {
        SessionState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        SessionState.Guest -> LaunchedEffect(Unit) {
            navController.navigate(Routes.SIGN_IN) {
                popUpTo(restrictedRoute) { inclusive = true }
            }
        }

        is SessionState.SignedIn -> content()
    }
}
