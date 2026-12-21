package com.memento.core.designsystem.looseleaf

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parity checks for the Kotlin port of Looseleaf's ink engine (MIT, kevintngo/looseleaf).
 * Reference vectors were produced by running the library's own TypeScript `rng.ts` with Node,
 * so the port is verified against the original implementation rather than against itself.
 */
class LooseleafPortTest {

    @Test
    fun hashSeedMatchesReference() {
        // Node: hashSeed('home-hero') === 3748447352 (unsigned 32-bit, Int bit pattern below)
        assertEquals(3748447352L, Rng.hashSeed("home-hero").toLong() and 0xFFFFFFFFL)
    }

    @Test
    fun rngSequenceMatchesReference() {
        // Node: makeRng('home-hero') first 8 draws, toFixed(6).
        val expected = listOf("0.688936", "0.362585", "0.290457", "0.757792", "0.463239", "0.065197", "0.568382", "0.642965")
        val rng = Rng.make("home-hero")
        val actual = List(8) { String.format("%.6f", rng.next().toDouble()) }
        assertEquals(expected, actual)
    }

    @Test
    fun tiltForMatchesReference() {
        // Node: makeRng('tilt:home-hero'): sign()=1, next()=0.169177 → 1.6*(0.25+0.75*0.169177)=0.6030
        assertEquals(0.6030f, tiltFor("home-hero", 1.6f), 1e-3f)
        // Node: makeRng('tilt:home-note-1'): sign()=-1 → -1.5347
        assertEquals(-1.5347f, tiltFor("home-note-1", 1.6f), 1e-3f)
    }

    @Test
    fun forkIsDeterministicAndIndependent() {
        val a = Rng.make("seed")
        val b = Rng.make("seed")
        val fa = a.fork("child").next()
        val fb = b.fork("child").next()
        assertEquals(fa, fb, 0f)
        // Forking the parent does not advance it.
        assertEquals(Rng.make("seed").next(), a.next(), 0f)
    }

    @Test
    fun geometryHelpersProduceExpectedShapes() {
        val rect = Geo.roundRectPoly(0f, 0f, 100f, 40f, 10f, per = 4)
        assertTrue("rounded rect has corner samples", rect.size >= 16)
        val pill = Geo.pillPoly(0f, 0f, 80f, 24f, per = 4)
        assertTrue("pill is wider than tall", pill.maxOf { it.x } - pill.minOf { it.x } > pill.maxOf { it.y } - pill.minOf { it.y })
        val wobbled = Geo.wobblePoly(rect, Rng.make("wobble"), 0.8f, 18f)
        assertEquals(rect.size, wobbled.size)
    }

    @Test
    fun iconDslParsesCirclesAndPaths() {
        val subs = Dsl.parse("O 10.4 10.4 6.7", 0.6f, Rng.make("icon"))
        assertEquals(1, subs.size)
        assertTrue(subs[0].closed)
        assertEquals("x", Dsl.parse("M4.4 4.5 L19 19", 0.6f, Rng.make("icon")).single().pts.first().x, 4.4f, 0f)
    }

    @Test
    fun iconSetContainsAllLibraryIconsUsedByTheApp() {
        val needed = listOf(
            "mic", "search", "settings-2", "rotate-ccw-clock", "arrow-left", "copy", "trash",
            "circle-play", "square", "check", "x", "plus", "sparkles", "loader-circle", "clock",
            "audio-lines", "audio-waveform", "file-text", "circle-check", "circle-x", "square-check",
            "circle-dot",
        )
        for (name in needed) {
            assertTrue("icon $name should be ported", LooseleafIcons.defs.containsKey(name))
        }
    }
}
