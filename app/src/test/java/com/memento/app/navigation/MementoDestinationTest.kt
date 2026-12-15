package com.memento.app.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class MementoDestinationTest {

    @Test
    fun noteDetailRouteEmbedsTheNoteId() {
        assertEquals("note/42", MementoDestination.NoteDetail.createRoute(42L))
        assertEquals("note/0", MementoDestination.NoteDetail.createRoute(0L))
    }

    @Test
    fun noteDetailRouteDeclaresItsArgument() {
        assertEquals("note/{${MementoDestination.NoteDetail.ARG_NOTE_ID}}", MementoDestination.NoteDetail.route)
    }

    @Test
    fun allRoutesAreUnique() {
        val routes = listOf(
            MementoDestination.Home.route,
            MementoDestination.Recording.route,
            MementoDestination.History.route,
            MementoDestination.Search.route,
            MementoDestination.Settings.route,
            MementoDestination.NoteDetail.route,
        )

        assertEquals(routes.size, routes.toSet().size)
    }

    @Test
    fun primaryRoutesContainEveryEntryPage() {
        assertEquals(
            setOf("home", "recording", "history", "search", "settings"),
            MementoDestination.primaryRoutes,
        )
    }
}
