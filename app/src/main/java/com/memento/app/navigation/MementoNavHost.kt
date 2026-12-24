package com.memento.app.navigation

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.memento.core.designsystem.component.CompanionSceneState
import com.memento.core.designsystem.component.CompanionStage
import com.memento.core.designsystem.component.LocalScene
import com.memento.core.designsystem.component.skyline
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

private const val FROM_RECORDING = "fromRecording"

/** The city stays in place. Only the portrait and the foreground panels change routes. */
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
            val immersive = route == null || recording || route == MementoDestination.Home.route
            Box(Modifier.fillMaxSize().skyline(immersive)) {
                AnimatedVisibility(
                    visible = immersive,
                    enter = fadeIn(tween(260, easing = MementoMotion.Emphasized)),
                    exit = fadeOut(tween(180)),
                ) {
                    CompanionStage(recording)
                }
                Pages(navController, dataContainer)
            }
        }
    }
}

@Composable
private fun Modifier.recordingPaperMotion(scope: SharedTransitionScope, page: AnimatedVisibilityScope) = with(scope) {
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
    val openKeyword: (String) -> Unit = { term ->
        // A result may lead to more notes. Collapse that path back to its original search
        // before changing the filter, keeping the first source page and its scroll position.
        if (navController.currentDestination?.route != MementoDestination.Search.pattern) {
            if (navController.popBackStack(MementoDestination.Search.pattern, inclusive = false)) {
                checkNotNull(navController.currentBackStackEntry).searchModel(dataContainer).filterKeyword(term)
            } else {
                navController.navigate(MementoDestination.Search.route + "?keyword=" + android.net.Uri.encode(term))
            }
        }
    }
    NavHost(
        navController = navController,
        startDestination = MementoDestination.Home.route,
        // Search lifts from the content. Other pages glide across a shallower outgoing layer.
        // Keep the edges stationary on recording -> note, where sharedBounds moves the paper.
        enterTransition = {
            val fade = fadeIn(tween(185, delayMillis = 48))
            when {
                initialState.destination.route == MementoDestination.Recording.route -> fade
                targetState.destination.route == MementoDestination.Search.pattern ->
                    fade + slideInVertically(tween(MementoMotion.ENTER_MS, easing = MementoMotion.Emphasized)) { it / 15 }
                else -> fade + slideInHorizontally(tween(MementoMotion.ENTER_MS, easing = MementoMotion.Emphasized)) { it / 6 }
            }
        },
        exitTransition = {
            val fade = fadeOut(tween(MementoMotion.EXIT_MS))
            when {
                initialState.destination.route == MementoDestination.Recording.route -> fade
                targetState.destination.route == MementoDestination.Search.pattern ->
                    fade + slideOutVertically(tween(230)) { -it / 32 }
                else -> fade + slideOutHorizontally(tween(230)) { -it / 14 }
            }
        },
        popEnterTransition = {
            val fade = fadeIn(tween(180, delayMillis = 36))
            if (initialState.destination.route == MementoDestination.Search.pattern) {
                fade + slideInVertically(tween(290, easing = MementoMotion.Emphasized)) { -it / 32 }
            } else {
                fade + slideInHorizontally(tween(290, easing = MementoMotion.Emphasized)) { -it / 14 }
            }
        },
        popExitTransition = {
            val fade = fadeOut(tween(175))
            if (initialState.destination.route == MementoDestination.Search.pattern) {
                fade + slideOutVertically(tween(220)) { it / 15 }
            } else {
                fade + slideOutHorizontally(tween(220)) { it / 6 }
            }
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
                paperMotion = Modifier.recordingPaperMotion(this@Pages, this),
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onSaved = { noteId ->
                    navController.navigate(MementoDestination.NoteDetail.createRoute(noteId)) {
                        popUpTo(MementoDestination.Recording.route) { inclusive = true }
                    }
                    navController.currentBackStackEntry?.savedStateHandle?.set(FROM_RECORDING, true)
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
            MementoDestination.Search.pattern,
            arguments = listOf(navArgument("keyword") {
                type = NavType.StringType
                nullable = true
                defaultValue = null
            }),
        ) { entry ->
            val viewModel = remember(entry) { entry.searchModel(dataContainer) }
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
                paperMotion = if (backStackEntry.savedStateHandle.get<Boolean>(FROM_RECORDING) == true) {
                    Modifier.recordingPaperMotion(this@Pages, this)
                } else Modifier,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun NavBackStackEntry.searchModel(data: AppDataContainer): SearchViewModel {
    val factory = viewModelFactory {
        initializer { SearchViewModel(data.noteRepository, arguments?.getString("keyword")) }
    }
    return ViewModelProvider(this, factory)[SearchViewModel::class.java]
}
