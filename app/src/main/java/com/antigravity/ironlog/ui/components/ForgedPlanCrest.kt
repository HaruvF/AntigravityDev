package com.antigravity.ironlog.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Mirrored ram horns and a cast-iron skull between two tapered scrolls. */
@Composable
internal fun ForgedPlanCrest() {
    Box(Modifier.fillMaxWidth().height(32.dp).drawWithCache {
        val center = size.width / 2
        val unit = minOf(1.dp.toPx(), center / 54f)
        val relief = Path()
        val sockets = Path()
        val scroll = Path()
        for (side in listOf(-1f, 1f)) {
            fun x(v: Int) = center + side * v * unit
            fun y(v: Int) = unit * v
            relief.apply {
                moveTo(center, y(7))
                quadraticTo(x(4), y(6), x(7), y(9))
                cubicTo(x(12), y(1), x(19), y(11), x(25), y(1))
                cubicTo(x(23), y(13), x(13), y(7), x(10), y(15))
                quadraticTo(x(11), y(20), x(5), y(20))
                quadraticTo(x(5), y(26), center, y(27))
            }
            sockets.apply {
                moveTo(x(2), y(16))
                quadraticTo(x(5), y(15), x(8), y(12))
                quadraticTo(x(7), y(19), x(2), y(16))
                moveTo(center, y(17))
                lineTo(x(2), y(21))
                lineTo(center, y(20))
                close()
            }
            scroll.apply {
                moveTo(x(12), y(18))
                cubicTo(x(29), y(0), x(32), y(23), x(49), y(12))
                moveTo(x(16), y(18))
                cubicTo(x(25), y(12), x(29), y(25), x(35), y(20))
                moveTo(x(39), y(12))
                quadraticTo(x(52), y(8), center + side * center, y(14))
                moveTo(x(2), y(24))
                lineTo(x(2), y(26))
            }
        }
        val ore = Brush.verticalGradient(listOf(Color(0xFFFBA966), Color(0xFF743321), Color(0xFFC08559)))
        val etching = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFCA7041), Color.Transparent))
        val halo = Brush.radialGradient(listOf(Color(0x883F0B02), Color.Transparent), Offset(center, 14 * unit), 31 * unit)
        val bevel = Stroke(unit, cap = StrokeCap.Round, join = StrokeJoin.Round)
        onDrawBehind {
            drawRect(halo)
            drawPath(relief, Color(0xFF1E1110))
            drawPath(relief, ore, style = bevel)
            drawPath(scroll, etching, style = bevel)
            drawPath(sockets, Color(0xFFFF762E))
        }
    })
}
