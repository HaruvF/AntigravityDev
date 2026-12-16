package com.antigravity.ironlog

import com.antigravity.ironlog.ui.screens.ExerciseDrag
import com.antigravity.ironlog.ui.theme.cyberAccents
import com.antigravity.ironlog.ui.theme.cyberScheme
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

    @Test fun everyCyberColorHasDistinctSurfacesAndControls() {
        val schemes = cyberAccents.keys.map { cyberScheme(it) }
        assertEquals(cyberAccents.values.toList(), schemes.map { it.primary })
        assertEquals(5, schemes.map { it.background }.distinct().size)
        assertEquals(5, schemes.map { it.surfaceContainer }.distinct().size)
        assertEquals(5, schemes.map { it.secondaryContainer }.distinct().size)
        assertEquals(5, schemes.map { it.outline }.distinct().size)
    }
}
