package com.memento.app.navigation

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.navigation.compose.currentBackStackEntryAsState
import com.memento.core.designsystem.component.CompanionSceneState
import com.memento.core.designsystem.component.CompanionStage
import com.memento.core.designsystem.component.LocalScene
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.memento.core.designsystem.theme.MementoMotion
import com.memento.data.AppDataContainer
import com.memento.domain.usecase.DeleteNoteUseCase
import com.memento.domain.usecase.EditNoteUseCase
import com.memento.presentation.history.HistoryScreen
import com.memento.presentation.history.HistoryViewModel
import com.memento.presentation.home.HomeScreen
import com.memento.presentation.home.HomeViewModel
import com.memento.presentation.note.NoteDetailScreen
import com.memento.presentation.note.NoteDetailViewModel
import com.memento.presentation.recording.RecordingScreen
import com.memento.presentation.recording.RecordingViewModel
import com.memento.presentation.search.SearchScreen
import com.memento.presentation.search.SearchViewModel
import com.memento.presentation.settings.SettingsScreen
import com.memento.presentation.settings.SettingsViewModel

private const val ENTER_SLIDE_FRACTION = 14
private const val POP_ENTER_SLIDE_FRACTION = 18
private const val ENTER_SCALE = 0.985f

/**
 * Application navigation graph.
 *
 * Page transitions pair a short horizontal slide with a fade and a barely perceptible scale
 * change, using the emphasized decelerate curve from [MementoMotion]. Every destination is now
 * backed by its real ViewModel/module: Room notes, local SenseVoice recording, history, search,
 * detail/edit, settings and model status.
 */
@Composable
fun MementoNavHost(
    navController: NavHostController,
    dataContainer: AppDataContainer,
    modifier: Modifier = Modifier,
) {
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val recording = route == MementoDestination.Recording.route
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val priority = entry?.arguments?.getLong(MementoDestination.NoteDetail.ARG_NOTE_ID) ?: 0L
    LaunchedEffect(lifecycle, recording, priority) {
        if (!recording) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            dataContainer.keywordIndexer.run(priority)
        }
    }
    val list = rememberLazyListState()
    val scene = remember(list) { CompanionSceneState(list) }
    CompositionLocalProvider(LocalScene provides scene) {
        SharedTransitionLayout(modifier) {
            Box(Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = route == null || recording || route == MementoDestination.Home.route,
                    enter = fadeIn(tween(250)), exit = fadeOut(tween(250)),
                ) {
                    CompanionStage(recording)
                }
                Pages(navController, dataContainer)
            }
        }
    }
}

@Composable
private fun Modifier.paperMotion(scope: SharedTransitionScope, page: AnimatedVisibilityScope) = with(scope) {
    sharedBounds(
        rememberSharedContentState("recording-page"),
        animatedVisibilityScope = page,
        boundsTransform = BoundsTransform { _, _ -> tween(420, easing = MementoMotion.Emphasized) },
        enter = fadeIn(tween(195, delayMillis = 25)),
        exit = fadeOut(tween(185, delayMillis = 120)),
    )
}

@Composable
private fun SharedTransitionScope.Pages(navController: NavHostController, dataContainer: AppDataContainer) {
    val openKeyword: (String) -> Unit = {
        navController.navigate(MementoDestination.Search.route + "?keyword=" + android.net.Uri.encode(it))
    }
    NavHost(
        navController = navController,
        startDestination = MementoDestination.Home.route,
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
        composable(
            MementoDestination.Home.route,
            exitTransition = {
                if (targetState.destination.route == MementoDestination.Recording.route) {
                    fadeOut(tween(200)) + slideOutVertically(tween(240)) { it / 24 }
                } else null
            },
            popEnterTransition = {
                if (initialState.destination.route == MementoDestination.Recording.route) fadeIn(tween(310)) else null
            },
        ) {
            val viewModel: HomeViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { HomeViewModel(dataContainer.noteRepository, dataContainer.audioDirectory) }
                },
            )
            val recentNotes by viewModel.recentNotes.collectAsStateWithLifecycle()
            val recovery by viewModel.recovery.collectAsStateWithLifecycle()
            LaunchedEffect(viewModel) { viewModel.checkForDrafts() }
            HomeScreen(
                recoveredNoteId = recovery.latestId,
                recoveryFailed = recovery.failed,
                onDismissRecovery = viewModel::dismissRecovery,
                onStartRecording = { navController.navigate(MementoDestination.Recording.route) },
                onOpenHistory = { navController.navigate(MementoDestination.History.route) },
                onOpenSearch = { navController.navigate(MementoDestination.Search.route) },
                onOpenSettings = { navController.navigate(MementoDestination.Settings.route) },
                recentNotes = recentNotes,
                onKeyword = openKeyword,
                onOpenNote = { noteId ->
                    navController.navigate(MementoDestination.NoteDetail.createRoute(noteId))
                },
            )
        }

        composable(
            MementoDestination.Recording.route,
            enterTransition = { fadeIn(tween(270, delayMillis = 65)) },
            popExitTransition = { fadeOut(tween(190)) },
        ) {
            val application = LocalContext.current.applicationContext as Application
            val viewModel: RecordingViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        RecordingViewModel(
                            application = application,
                            repository = dataContainer.noteRepository,
                            preferences = dataContainer.recognitionPreferences,
                            audioDirectory = dataContainer.audioDirectory,
                        )
                    }
                },
            )
            RecordingScreen(
                paperMotion = Modifier.paperMotion(this@Pages, this),
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onSaved = { noteId ->
                    navController.navigate(MementoDestination.NoteDetail.createRoute(noteId)) {
                        popUpTo(MementoDestination.Recording.route) { inclusive = true }
                    }
                },
            )
        }

        composable(MementoDestination.History.route) {
            val viewModel: HistoryViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { HistoryViewModel(dataContainer.noteRepository) }
                },
            )
            val groups by viewModel.groups.collectAsStateWithLifecycle()
            HistoryScreen(
                groups = groups,
                onKeyword = openKeyword,
                onNoteClick = { noteId ->
                    navController.navigate(MementoDestination.NoteDetail.createRoute(noteId))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            MementoDestination.Search.route + "?keyword={keyword}",
            arguments = listOf(navArgument("keyword") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }),
        ) { entry ->
            val viewModel: SearchViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { SearchViewModel(dataContainer.noteRepository, entry.arguments?.getString("keyword")) }
                },
            )
            val query by viewModel.query.collectAsStateWithLifecycle()
            val results by viewModel.results.collectAsStateWithLifecycle()
            SearchScreen(
                onKeyword = viewModel::filterKeyword,
                query = query,
                results = results,
                onQueryChange = viewModel::onQueryChange,
                onClearQuery = viewModel::clearQuery,
                onNoteClick = { noteId ->
                    navController.navigate(MementoDestination.NoteDetail.createRoute(noteId))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable(MementoDestination.Settings.route) {
            val application = LocalContext.current.applicationContext as Application
            val viewModel: SettingsViewModel = viewModel(
                factory = viewModelFactory {
                    initializer {
                        SettingsViewModel(
                            application = application,
                            repository = dataContainer.noteRepository,
                            preferences = dataContainer.recognitionPreferences,
                        )
                    }
                },
            )
            val language by viewModel.language.collectAsStateWithLifecycle()
            val saveAudio by viewModel.saveAudio.collectAsStateWithLifecycle()
            val deleteState by viewModel.deleteState.collectAsStateWithLifecycle()
            SettingsScreen(
                language = language,
                saveAudio = saveAudio,
                modelBundled = viewModel.modelBundled,
                versionName = viewModel.versionName,
                deleteState = deleteState,
                onLanguageChange = viewModel::setLanguage,
                onSaveAudioChange = viewModel::setSaveAudio,
                onDeleteAll = viewModel::deleteAllNotes,
                onConsumeDeleteState = viewModel::consumeDeleteState,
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
            val viewModel: NoteDetailViewModel = viewModel(
                key = "note-detail-$noteId",
                factory = viewModelFactory {
                    initializer {
                        NoteDetailViewModel(
                            noteId = noteId,
                            repository = dataContainer.noteRepository,
                            editNoteUseCase = EditNoteUseCase(dataContainer.noteRepository),
                            deleteNoteUseCase = DeleteNoteUseCase(dataContainer.noteRepository),
                        )
                    }
                },
            )
            NoteDetailScreen(
                onKeyword = openKeyword,
                onRelated = { navController.navigate(MementoDestination.NoteDetail.createRoute(it)) },
                paperMotion = Modifier.paperMotion(this@Pages, this),
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
