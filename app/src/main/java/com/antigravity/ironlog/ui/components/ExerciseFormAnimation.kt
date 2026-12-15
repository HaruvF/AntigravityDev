@file:Suppress("DEPRECATION") // Movie supports GIF playback on Android 8 (API 26–27).

package com.antigravity.ironlog.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import com.antigravity.ironlog.data.model.MuscleGroup
import android.graphics.Canvas
import android.graphics.Movie
import android.os.SystemClock
import android.view.View
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Exact matches only. A different variant may use different equipment or mechanics.
private fun Context.demo(name: String): Movie? {
    val index = assets.open("forms.json").bufferedReader().use { JSONObject(it.readText()) }
    val key = when (val input = name.trim().lowercase()) {
        "bench", "bench press", "barbell bench press" -> "barbell bench press - medium grip"
        "squat", "back squat" -> "barbell squat"
        "deadlift", "conventional deadlift" -> "barbell deadlift"
        "pull-up", "pull up" -> "pullups"
        "push-up", "push up" -> "pushups"
        "overhead press" -> "standing military press"
        "arnold press" -> "arnold dumbbell press"
        "leg extension" -> "leg extensions"
        "lat pulldown" -> "wide-grip lat pulldown"
        else -> input
    }
    val file = index.optString(key).ifBlank { return null }
    val bytes = assets.open("forms/$file").use { it.readBytes() }
    return Movie.decodeByteArray(bytes, 0, bytes.size)
}

@Composable
fun ExerciseFormAnimation(exerciseName: String, group: MuscleGroup) {
    val context = LocalContext.current
    key(exerciseName, group) {
        val result by produceState<Movie?>(null) {
            value = withContext(Dispatchers.IO) { runCatching { context.demo(exerciseName) }.getOrNull() }
        }
        val movie = result
        if (movie == null) {
            val focus by produceState<android.graphics.Bitmap?>(null, group) {
                value = withContext(Dispatchers.IO) {
                    runCatching { context.assets.open("forms/${if (group == MuscleGroup.FULL_BODY) "CARDIO" else group.name}.png").use { BitmapFactory.decodeStream(it) } }.getOrNull()
                }
            }
            focus?.let { Image(it.asImageBitmap(), "${group.displayName} muscle focus", Modifier.fillMaxWidth().aspectRatio(400f / 260)) }
        } else Surface(Modifier.padding(top = 12.dp), shape = LocalRpeThemeTokens.current.cardShape,
            color = MaterialTheme.colorScheme.surfaceContainer) {
            AndroidView(factory = { FormView(it, movie, exerciseName) },
                modifier = Modifier.fillMaxWidth().aspectRatio(movie.width().toFloat() / movie.height()))
        }
    }
}

private class FormView(context: Context, private val movie: Movie, name: String) : View(context) {
    private val start = SystemClock.uptimeMillis()
    init {
        contentDescription = "$name · movement demonstration"
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        val duration = movie.duration().coerceAtLeast(2)
        val time = ((SystemClock.uptimeMillis() - start) % duration).toInt()
        movie.setTime(time)
        canvas.save()
        canvas.scale(width.toFloat() / movie.width(), height.toFloat() / movie.height())
        movie.draw(canvas, 0f, 0f)
        canvas.restore()
        postInvalidateDelayed(40L)
    }
}
