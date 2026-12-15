package com.memento.app.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.memento.app.R
import com.memento.presentation.common.PlaceholderScreen
import com.memento.presentation.home.HomeScreen

private const val ENTER_DURATION_MS = 300
private const val EXIT_DURATION_MS = 180
private const val POP_ENTER_DURATION_MS = 240
private const val POP_EXIT_DURATION_MS = 260
private const val SLIDE_FRACTION = 12

/**
 * Application navigation graph.
 *
 * Lightweight fade + short horizontal slide transitions keep page changes calm and smooth.
 * Only Home is fully implemented in Phase 0; the remaining destinations are explicit
 * placeholders until their real modules land in later phases.
 */
@Composable
fun MementoNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = MementoDestination.Home.route,
        modifier = modifier,
        enterTransition = {
            fadeIn(tween(ENTER_DURATION_MS, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(ENTER_DURATION_MS, easing = FastOutSlowInEasing)) { fullWidth ->
                    fullWidth / SLIDE_FRACTION
                }
        },
        exitTransition = {
            fadeOut(tween(EXIT_DURATION_MS, easing = LinearOutSlowInEasing))
        },
        popEnterTransition = {
            fadeIn(tween(POP_ENTER_DURATION_MS, easing = FastOutSlowInEasing))
        },
        popExitTransition = {
            fadeOut(tween(EXIT_DURATION_MS, easing = LinearOutSlowInEasing)) +
                slideOutHorizontally(tween(POP_EXIT_DURATION_MS, easing = FastOutSlowInEasing)) { fullWidth ->
                    fullWidth / SLIDE_FRACTION
                }
        },
    ) {
        composable(MementoDestination.Home.route) {
            HomeScreen(
                onStartRecording = { navController.navigate(MementoDestination.Recording.route) },
                onOpenHistory = { navController.navigate(MementoDestination.History.route) },
                onOpenSearch = { navController.navigate(MementoDestination.Search.route) },
                onOpenSettings = { navController.navigate(MementoDestination.Settings.route) },
            )
        }

        composable(MementoDestination.Recording.route) {
            PlaceholderScreen(
                titleRes = R.string.placeholder_recording_title,
                descriptionRes = R.string.placeholder_recording_desc,
                onBack = { navController.popBackStack() },
            )
        }

        composable(MementoDestination.History.route) {
            PlaceholderScreen(
                titleRes = R.string.placeholder_history_title,
                descriptionRes = R.string.placeholder_history_desc,
                onBack = { navController.popBackStack() },
            )
        }

        composable(MementoDestination.Search.route) {
            PlaceholderScreen(
                titleRes = R.string.placeholder_search_title,
                descriptionRes = R.string.placeholder_search_desc,
                onBack = { navController.popBackStack() },
            )
        }

        composable(MementoDestination.Settings.route) {
            PlaceholderScreen(
                titleRes = R.string.placeholder_settings_title,
                descriptionRes = R.string.placeholder_settings_desc,
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = MementoDestination.NoteDetail.route,
            arguments = listOf(
                navArgument(MementoDestination.NoteDetail.ARG_NOTE_ID) {
                    type = NavType.LongType
                },
            ),
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments
                ?.getLong(MementoDestination.NoteDetail.ARG_NOTE_ID)
                ?: -1L
            PlaceholderScreen(
                titleRes = R.string.placeholder_note_title,
                descriptionRes = R.string.placeholder_note_desc,
                onBack = { navController.popBackStack() },
                noteId = noteId,
            )
        }
    }
}
