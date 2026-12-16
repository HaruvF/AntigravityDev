package com.antigravity.ironlog

import com.antigravity.ironlog.ui.screens.ExerciseDrag
import com.antigravity.ironlog.ui.theme.cyberAccents
import com.antigravity.ironlog.ui.theme.cyberScheme
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.*
import org.junit.Test

class ExerciseOrderTest {
    @Test fun oneContinuousGestureCommitsOnce() {
        val drag = ExerciseDrag(60f)
        val moves = mutableListOf<Pair<Int, Int>>()
        drag.commit = { from, to -> moves.add(from to to) }
        drag.begin(1, 5, 245f)
        drag.move(308f)
        drag.move(370f)
        assertTrue(moves.isEmpty())
        drag.finish(true)
        drag.finish(true)
        assertEquals(listOf(1 to 3), moves)
        assertEquals(1, drag.generation)
        drag.begin(4, 5, 295f)
        drag.move(10f)
        drag.finish(false)
        assertEquals(1, moves.size)
        assertEquals(1, drag.generation)
    }

    @Test fun edgeScrollingReachesBothEnds() {
        val drag = ExerciseDrag(60f)
        drag.height = 300f
        drag.begin(4, 30, 150f)
        drag.move(299f)
        repeat(100) { drag.scroll(.05f) }
        assertEquals(29, drag.destination)
        drag.move(0f)
        repeat(100) { drag.scroll(.05f) }
        assertEquals(0, drag.destination)
    }

    @Test fun whiteUsesLightSurfacesAndReadableText() {
        val theme = cyberScheme("White")
        assertTrue(theme.background.luminance() > .85f)
        assertTrue(theme.surfaceContainer.luminance() > .95f)
        listOf(
            theme.onSurface to theme.surface, theme.onBackground to theme.background,
            theme.onSurfaceVariant to theme.surfaceContainerHighest, theme.primary to theme.surface,
            theme.onPrimary to theme.primary, theme.secondary to theme.background,
            theme.onSecondary to theme.secondary, theme.onTertiary to theme.tertiary,
            theme.onSecondaryContainer to theme.secondaryContainer, theme.error to theme.surface
        ).forEach { (ink, background) ->
            val a = ink.luminance() + .05f
            val b = background.luminance() + .05f
            assertTrue(maxOf(a, b) / minOf(a, b) >= 4.5f)
        }
    }

    @Test fun everyCyberColorHasDistinctSurfacesAndControls() {
        val schemes = cyberAccents.keys.map { cyberScheme(it) }
        cyberAccents.filterKeys { it != "White" }.forEach { (name, color) ->
            assertEquals(color, cyberScheme(name).primary)
            assertTrue(cyberScheme(name).background.luminance() < .1f)
        }
        assertEquals(5, schemes.map { it.background }.distinct().size)
        assertEquals(5, schemes.map { it.surfaceContainer }.distinct().size)
        assertEquals(5, schemes.map { it.secondaryContainer }.distinct().size)
        assertEquals(5, schemes.map { it.outline }.distinct().size)
    }
}
