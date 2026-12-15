package com.memento.app.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.presentation.common.PlaceholderScreen
import com.memento.presentation.home.HomeScreen

private const val ENTER_SLIDE_FRACTION = 14
private const val POP_ENTER_SLIDE_FRACTION = 18
private const val ENTER_SCALE = 0.985f

/**
 * Application navigation graph.
 *
 * Page transitions pair a short horizontal slide with a fade and a barely perceptible scale
 * change, using the emphasized decelerate curve from [MementoMotion]. Only Home is fully
 * implemented in Phase 0; the remaining destinations are explicit placeholders until their real
 * modules land in later phases.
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
            fadeIn(
                animationSpec = tween(
                    durationMillis = MementoMotion.ENTER_MS,
                    easing = MementoMotion.Emphasized,
                ),
            ) +
                slideInHorizontally(
                    animationSpec = tween(
                        durationMillis = MementoMotion.ENTER_MS,
                        easing = MementoMotion.Emphasized,
                    ),
                ) { fullWidth -> fullWidth / ENTER_SLIDE_FRACTION } +
                scaleIn(
                    animationSpec = tween(
                        durationMillis = MementoMotion.ENTER_MS,
                        easing = MementoMotion.Emphasized,
                    ),
                    initialScale = ENTER_SCALE,
                )
        },
        exitTransition = {
            fadeOut(
                animationSpec = tween(
                    durationMillis = MementoMotion.EXIT_MS,
                    easing = MementoMotion.Standard,
                ),
            )
        },
        popEnterTransition = {
            fadeIn(
                animationSpec = tween(
                    durationMillis = MementoMotion.ENTER_MS - 40,
                    easing = MementoMotion.Emphasized,
                ),
            ) +
                slideInHorizontally(
                    animationSpec = tween(
                        durationMillis = MementoMotion.ENTER_MS,
                        easing = MementoMotion.Emphasized,
                    ),
                ) { fullWidth -> -fullWidth / POP_ENTER_SLIDE_FRACTION } +
                scaleIn(
                    animationSpec = tween(
                        durationMillis = MementoMotion.ENTER_MS,
                        easing = MementoMotion.Emphasized,
                    ),
                    initialScale = ENTER_SCALE,
                )
        },
        popExitTransition = {
            fadeOut(
                animationSpec = tween(
                    durationMillis = MementoMotion.EXIT_MS,
                    easing = MementoMotion.Standard,
                ),
            ) +
                slideOutHorizontally(
                    animationSpec = tween(
                        durationMillis = MementoMotion.ENTER_MS - 40,
                        easing = MementoMotion.Emphasized,
                    ),
                ) { fullWidth -> fullWidth / ENTER_SLIDE_FRACTION }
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
