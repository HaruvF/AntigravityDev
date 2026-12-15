package com.antigravity.ironlog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity

// Right half of each figure, mirrored at the body's midline. Paths use a shared 110 × 242 view box.
private fun region(name: String, data: String) = name to PathParser().parsePathString(data).toPath()
private val common = listOf(
    region("", "M0 4 Q14 3 11 19 L9 26 L3 31 L0 31 Z"),
    region("neck", "M0 32 L7 30 L9 39 L0 44 Z"),
    region("shoulders", "M22 44 Q38 42 39 64 L29 62 L22 55 Z"),
    region("forearms", "M34 88 L43 85 Q49 91 51 115 L45 117 Q36 105 34 88 Z"),
    region("", "M45 119 L52 117 L55 128 L52 136 L47 131 L46 125 L43 128 Z"),
    region("", "M12 167 L27 166 L26 177 L13 178 Z"),
    region("", "M14 220 L23 219 L30 230 Q31 235 13 233 Z")
)
private val front = common + listOf(
    region("chest", "M1 46 Q11 40 21 45 L28 60 Q21 72 2 65 Z"),
    region("biceps", "M30 64 L39 66 L43 84 L34 86 Q27 80 30 64 Z"),
    region("abdominals", "M1 68 L12 70 L11 105 L1 117 Z M14 70 L26 66 L20 100 L13 105 Z"),
    region("hip flexors", "M13 107 L21 102 L25 116 L9 127 L3 119 Z"),
    region("adductors", "M1 120 L10 129 L10 158 Q2 148 1 120 Z"),
    region("quadriceps", "M12 129 L25 117 Q34 136 27 164 L12 165 Z"),
    region("calves", "M13 180 L26 179 L23 217 L14 218 Q8 193 13 180 Z")
)
private val back = common + listOf(
    region("traps", "M1 45 L10 38 L23 43 L1 59 Z"),
    region("middle back", "M1 61 L21 46 L27 59 L5 75 L1 72 Z"),
    region("lats", "M6 76 L28 61 Q25 83 16 97 Z"),
    region("lower back", "M1 75 L5 77 L16 99 L19 108 L1 104 Z"),
    region("triceps", "M29 64 L39 66 L43 84 L34 86 Q28 79 29 64 Z"),
    region("glutes", "M1 106 Q22 106 23 125 Q20 136 1 129 Z"),
    region("abductors", "M18 98 L22 97 Q31 119 27 139 L22 132 Q29 120 18 105 Z"),
    region("hamstrings", "M3 132 L21 134 L28 142 L27 164 L12 165 Q5 154 3 132 Z"),
    region("calves", "M13 180 L26 179 Q32 192 24 207 L22 217 L15 218 Q14 207 10 200 Q7 188 13 180 Z")
)

@Composable
internal fun ExerciseAnatomy(exercise: ExerciseCatalogEntity) {
    val colors = MaterialTheme.colorScheme
    val primary = exercise.primaryMuscle.trim()
    val secondary = exercise.secondaryMuscles.split(',').map { it.trim() }
        .filter { it.isNotBlank() && !it.equals(primary, true) }.distinct()
    fun key(name: String) = name.lowercase().replace("upper back", "middle back")
    val targets = secondary.map(::key)
    val main = key(primary)
    Canvas(Modifier.fillMaxWidth().height(208.dp).semantics {
        contentDescription = listOf(exercise.name, primary).plus(secondary).joinToString(", ")
    }) {
        val factor = minOf(size.width / 265f, size.height / 242f)
        for ((i, paths) in listOf(front, back).withIndex()) {
            translate(center.x + (if (i == 0) -66 else 66) * factor, 0f) {
                for (side in listOf(-1f, 1f)) scale(side * factor, factor, Offset.Zero) {
                    for ((muscle, path) in paths) {
                        val color = when (muscle) {
                            main -> colors.primary
                            in targets -> colors.tertiary
                            else -> colors.onSurface.copy(alpha = .17f)
                        }
                        drawPath(path, color)
                        drawPath(path, colors.outline.copy(alpha = .45f), style = Stroke(.65f))
                    }
                }
            }
        }
    }
    Text("Primary · $primary", color = colors.primary, style = MaterialTheme.typography.labelLarge)
    if (secondary.isNotEmpty()) Text("Secondary · ${secondary.joinToString()}", color = colors.tertiary,
        style = MaterialTheme.typography.bodySmall)
}
