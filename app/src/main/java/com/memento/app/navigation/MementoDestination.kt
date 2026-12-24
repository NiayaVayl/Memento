package com.memento.app.navigation

/**
 * Every navigation destination in Memento.
 *
 * Routes are kept as plain strings so the navigation layer has no serialization dependency.
 * The graph itself is assembled in [MementoNavHost].
 */
sealed interface MementoDestination {
    val route: String

    data object Home : MementoDestination {
        override val route: String = "home"
    }

    data object Recording : MementoDestination {
        override val route: String = "recording"
    }

    data object History : MementoDestination {
        override val route: String = "history"
    }

    data object Search : MementoDestination {
        override val route: String = "search"
        val pattern = "$route?keyword={keyword}"
    }

    data object Settings : MementoDestination {
        override val route: String = "settings"
    }

    data object NoteDetail : MementoDestination {
        const val ARG_NOTE_ID: String = "noteId"
        override val route: String = "note/{$ARG_NOTE_ID}"

        fun createRoute(noteId: Long): String = "note/$noteId"
    }

    companion object {
        /** Routes reachable directly as primary destinations (not detail pages). */
        val primaryRoutes: Set<String> = setOf(
            Home.route,
            Recording.route,
            History.route,
            Search.route,
            Settings.route,
        )
    }
}
