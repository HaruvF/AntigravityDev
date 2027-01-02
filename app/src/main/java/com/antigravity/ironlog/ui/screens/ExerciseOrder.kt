package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

internal class ExerciseDrag(val pitch: Float) {
    var top = 0f
    var height = 0f
    var source by mutableIntStateOf(-1)
    var destination by mutableIntStateOf(-1)
    var generation by mutableIntStateOf(0)
    var finger by mutableFloatStateOf(0f)
    var offset by mutableFloatStateOf(0f)
    var count = 0
    private var startY = 0f
    var commit: (Int, Int) -> Unit = { _, _ -> }

    fun begin(index: Int, size: Int, y: Float) {
        count = size
        startY = y
        source = index
        destination = index
        finger = y
        // Keep the lifted row under the touch even when the expanded rows above were tall.
        offset = y - (index + .5f) * pitch
    }

    fun move(y: Float) {
        finger = y
        destination = ((y - offset) / pitch).toInt().coerceIn(0, count - 1)
    }

    fun scroll(seconds: Float) {
        val edge = minOf(pitch, height / 4f)
        if (edge <= 0f || kotlin.math.abs(finger - startY) < pitch * .08f) return
        val speed = when {
            finger < edge -> ((edge - finger) / edge).coerceIn(0f, 1f)
            finger > height - edge -> -((finger - height + edge) / edge).coerceIn(0f, 1f)
            else -> 0f
        }
        val step = seconds * pitch * 8 * speed
        if (step > 0 && offset < 0) offset = minOf(0f, offset + step)
        if (step < 0 && offset + count * pitch > height) offset = maxOf(height - count * pitch, offset + step)
        move(finger)
    }

    fun finish(drop: Boolean) {
        val from = source
        source = -1
        if (drop && from >= 0) {
            generation++
            if (destination != from) commit(from, destination)
        }
    }
}

@Composable
internal fun dragHandle(drag: ExerciseDrag, index: Int, size: Int): Modifier {
    if (size < 2) return Modifier
    val pulse=viewPreference("haptics","Standard").first
    val haptic = LocalHapticFeedback.current
    val grip = MaterialTheme.colorScheme.primary
    val origin = remember { FloatArray(1) }
    return Modifier.onGloballyPositioned { origin[0] = it.positionInWindow().y }
        .pointerInput(drag, index, size) {
            try {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        drag.begin(index, size, origin[0] + it.y - drag.top)
                        if(pulse!="Off")haptic.performHapticFeedback(if(pulse=="Light")HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        drag.move(origin[0] + change.position.y - drag.top)
                    },
                    onDragCancel = { drag.finish(false) },
                    onDragEnd = { drag.finish(true) }
                )
            } finally {
                if (drag.source == index) drag.finish(false)
            }
        }
        .drawBehind {
            for (x in listOf(3, 8)) for (y in -1..1) {
                drawCircle(grip, 1.4.dp.toPx(), Offset(x.dp.toPx(), this.size.height / 2f + y * 5.dp.toPx()))
            }
        }
        .padding(start = 16.dp)
}

// Leave the original LazyColumn mounted so the same pointer owns the whole gesture.
@Composable
internal fun ExerciseOrderArea(
    names: List<String>,
    completed: Set<String>,
    headerCount: Int,
    modifier: Modifier,
    onMove: (Int, Int) -> Unit,
    content: @Composable (ExerciseDrag, LazyListState) -> Unit
) {
    val pitch = with(LocalDensity.current) { 62.dp.toPx() }
    val drag = remember(pitch) { ExerciseDrag(pitch) }
    val list = rememberLazyListState()
    var pending by remember { mutableStateOf<List<String>?>(null) }
    SideEffect {
        drag.commit = { from, to ->
            pending = names.toMutableList().apply { add(to, removeAt(from)) }
            onMove(from, to)
        }
    }
    LaunchedEffect(names, pending) {
        if (pending == names) {
            pending = null
            list.scrollToItem(headerCount + drag.destination)
        }
    }
    Box(modifier.onGloballyPositioned {
        drag.top = it.positionInWindow().y
        drag.height = it.size.height.toFloat()
    }) {
        content(drag, list)
        if (drag.source in names.indices && names.size == drag.count) {
            CompactOrder(drag, names, completed)
        }
    }
}

@Composable
private fun CompactOrder(drag: ExerciseDrag, names: List<String>, completed: Set<String>) {
    val from = drag.source
    val to = drag.destination
    val palette = MaterialTheme.colorScheme
    LaunchedEffect(drag, from) {
        var last = withFrameNanos { it }
        while (drag.source == from && from >= 0) {
            withFrameNanos { now ->
                if (drag.source == from) drag.scroll(((now - last) / 1e9f).coerceAtMost(.05f))
                last = now
            }
        }
    }
    Box(Modifier.fillMaxSize().clipToBounds().background(palette.background).padding(horizontal = 12.dp)) {
        val order = names.indices.toMutableList().apply { add(to, removeAt(from)) }
        for ((slot, i) in order.withIndex()) {
            val position = Modifier.offset { IntOffset(0, (drag.offset + slot * drag.pitch).roundToInt()) }
                .fillMaxWidth().height(62.dp).padding(vertical = 4.dp)
            if (i == from) {
                Box(position.border(2.dp, palette.primary, MaterialTheme.shapes.medium))
            } else {
                CompactLift(position, names[i], names[i] in completed, slot, false)
            }
        }
        CompactLift(Modifier.offset {
            IntOffset(0, (drag.finger - drag.pitch / 2).coerceIn(0f, (drag.height - drag.pitch).coerceAtLeast(0f)).roundToInt())
        }.fillMaxWidth().height(62.dp).padding(vertical = 4.dp), names[from], names[from] in completed, to, true)
    }
}

@Composable
private fun CompactLift(modifier: Modifier, name: String, done: Boolean, slot: Int, held: Boolean) {
    val palette = MaterialTheme.colorScheme
    Surface(modifier, shape = MaterialTheme.shapes.medium,
        color = if (held) palette.primary else palette.surfaceContainerHigh,
        contentColor = if (held) palette.onPrimary else palette.onSurface,
        shadowElevation = if (held) 8.dp else 0.dp) {
        Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text((slot + 1).toString(), Modifier.width(32.dp))
            Text(name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (done) "✓" else "≡", style = MaterialTheme.typography.titleLarge)
        }
    }
}
