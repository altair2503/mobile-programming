package kbtu.hw2.bookshelf.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
import kbtu.hw2.bookshelf.domain.SessionState
import kbtu.hw2.bookshelf.ui.AppViewModelFactory
import kbtu.hw2.bookshelf.ui.auth.AuthScreen
import kbtu.hw2.bookshelf.ui.auth.AuthViewModel
import kbtu.hw2.bookshelf.ui.browse.BrowseScreen
import kbtu.hw2.bookshelf.ui.browse.BrowseViewModel
import kbtu.hw2.bookshelf.ui.common.SignInPrompts
import kbtu.hw2.bookshelf.ui.detail.BookDetailScreen
import kbtu.hw2.bookshelf.ui.detail.BookDetailViewModel
import kbtu.hw2.bookshelf.ui.discover.DiscoverScreen
import kbtu.hw2.bookshelf.ui.discover.DiscoverViewModel
import kbtu.hw2.bookshelf.ui.form.BookFormScreen
import kbtu.hw2.bookshelf.ui.form.BookFormViewModel
import kbtu.hw2.bookshelf.ui.profile.ProfileScreen
import kbtu.hw2.bookshelf.ui.profile.ProfileViewModel
import kbtu.hw2.bookshelf.ui.session.SessionViewModel
import kbtu.hw2.bookshelf.ui.shelf.ShelfScreen
import kbtu.hw2.bookshelf.ui.shelf.ShelfViewModel

@Composable
fun BookshelfNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val bookIdArgument = listOf(navArgument(Routes.ARG_BOOK_ID) { type = NavType.StringType })
    val sessionViewModel: SessionViewModel = viewModel(factory = AppViewModelFactory.Factory)
    val session by sessionViewModel.state.collectAsStateWithLifecycle()
    // The collector below is started once, so it must read the latest session, not the first one.
    val currentSession by rememberUpdatedState(session)

    // A guest tried a restricted action (shelf, review, add or edit a book): open sign-in.
    // After signing in, the user returns to the screen they came from.
    LaunchedEffect(Unit) {
        SignInPrompts.requests.collect {
            if (currentSession !is SessionState.SignedIn) {
                navController.navigate(Routes.SIGN_IN) { launchSingleTop = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.BROWSE,
        modifier = modifier,
    ) {
        composable(Routes.BROWSE) {
            val viewModel: BrowseViewModel = viewModel(factory = AppViewModelFactory.Factory)
            BrowseScreen(
                viewModel = viewModel,
                onOpenBook = { id -> navController.navigate(Routes.book(id)) },
                onAddBook = { navController.navigate(Routes.NEW_BOOK) },
                onOpenShelf = { navController.navigate(Routes.SHELF) },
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

        composable(Routes.SHELF) {
            RequireSignedIn(session, navController, Routes.SHELF) {
                val viewModel: ShelfViewModel = viewModel(factory = AppViewModelFactory.Factory)
                ShelfScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenBook = { id -> navController.navigate(Routes.book(id)) },
                )
            }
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
