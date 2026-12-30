package io.github.arturosource.esde.ui

import android.net.Uri
import androidx.activity.BackEventCompat
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.arturosource.esde.Repository

private const val HOME = "home"
private const val ABOUT = "about"
private const val REVIEW = "review"
private const val MILLIS = 180 // the default of 700 ms makes any app feel slow
private const val BACK_MILLIS = 120

/** The previous screen is already there and the current one shrinks away on top of it, as in the system. */
private fun goBack(fromRight: Boolean = false): ExitTransition =
    scaleOut(tween(BACK_MILLIS, easing = LinearOutSlowInEasing), targetScale = 0.9f) +
        slideOutHorizontally(tween(BACK_MILLIS, easing = LinearOutSlowInEasing)) { if (fromRight) -it / 5 else it / 5 } +
        // Only in the second half: until then the finger may be holding it, and two texts on top of each other are a mess.
        fadeOut(tween(BACK_MILLIS / 2, delayMillis = BACK_MILLIS / 2, easing = LinearEasing))

@Composable
fun AppNavigation(repository: Repository, externalQuery: String?, onExternalQueryUsed: () -> Unit) {
    val nav = rememberNavController()
    val openEntry = remember(nav) { { id: Int, form: String? -> nav.openEntry(id, form) } }

    NavHost(
        navController = nav,
        startDestination = HOME,
        enterTransition = { slideInHorizontally(tween(MILLIS)) { it / 8 } + fadeIn(tween(MILLIS)) },
        exitTransition = { fadeOut(tween(MILLIS)) },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { goBack() },
        // The back gesture (Android 14) does not use the two above: its default is a long spring.
        predictivePopEnterTransition = { EnterTransition.None },
        predictivePopExitTransition = { edge -> goBack(fromRight = edge == BackEventCompat.EDGE_RIGHT) },
    ) {
        composable(HOME) {
            val model = viewModel { SearchViewModel(repository) }
            LaunchedEffect(externalQuery) {
                if (externalQuery != null) {
                    model.setQuery(externalQuery)
                    onExternalQueryUsed()
                }
            }
            SearchScreen(
                model,
                openEntry,
                openAbout = dropUnlessResumed { nav.navigate(ABOUT) },
                openReview = dropUnlessResumed { nav.navigate(REVIEW) },
            )
        }
        composable(
            "entry/{id}?form={form}",
            arguments = listOf(
                navArgument("id") { type = NavType.IntType },
                navArgument("form") { nullable = true },
            ),
        ) { entry ->
            val id = entry.arguments!!.getInt("id")
            val model = viewModel { EntryViewModel(repository, id) }
            EntryScreen(model, entry.arguments?.getString("form"), openEntry, back = dropUnlessResumed { nav.popBackStack() })
        }
        composable(REVIEW) {
            val model = viewModel { ReviewViewModel(repository) }
            ReviewScreen(model, back = dropUnlessResumed { nav.popBackStack() })
        }
        composable(ABOUT) { AboutScreen(repository, back = dropUnlessResumed { nav.popBackStack() }) }
    }

    // Text sent by another app always goes to the search screen.
    LaunchedEffect(externalQuery) {
        if (externalQuery != null) nav.popBackStack(HOME, inclusive = false)
    }
}

private fun NavHostController.openEntry(id: Int, form: String?) =
    navigate("entry/$id" + if (form != null) "?form=${Uri.encode(form)}" else "")
