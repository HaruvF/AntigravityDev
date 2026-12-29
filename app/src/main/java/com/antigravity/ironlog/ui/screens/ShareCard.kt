package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.widget.Toast
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.antigravity.ironlog.IronLogApplication
import com.antigravity.ironlog.R
import com.antigravity.ironlog.data.local.WorkoutWithSets
import com.antigravity.ironlog.data.model.ThemeMode
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.ShareRow
import com.antigravity.ironlog.util.ShareSummary
import com.antigravity.ironlog.util.StatsCalculator
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*

private data class Palette(val mode: ThemeMode, val bg: Int, val panel: Int, val ink: Int, val accent: Int, val muted: Int)

@Composable
internal fun ShareCardButton(session: WorkoutWithSets, unit: WeightUnit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val colors = Palette(LocalRpeThemeTokens.current.mode, scheme.background.toArgb(), scheme.surfaceContainerHigh.toArgb(),
        scheme.onSurface.toArgb(), scheme.primary.toArgb(), scheme.onSurfaceVariant.toArgb())
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var preview by remember(session){mutableStateOf(false)}
    var full by remember(session){mutableStateOf(false)}
    var page by remember(session){mutableIntStateOf(0)}
    val highlights=remember(session,unit){
        val rows=ShareSummary.rows(session,unit)
        listOf(rows.sortedByDescending { "PR" in it.detail }.take(7))
    }
    val pages=if(full) ShareSummary.rows(session,unit).chunked(7).ifEmpty { listOf(emptyList()) } else highlights
    val label=if(full) "Session" else "Highlights"
    OutlinedButton(onClick={preview=true}) { Text("Share workout card") }
    if(!preview) return
    val current=page.coerceIn(pages.indices)
    val image by produceState<Bitmap?>(null,session,colors,unit,full,current){
        value=withContext(Dispatchers.Default){
            renderCard(context,colors,session,unit,label,pages[current],"${current+1} / ${pages.size}")
        }
    }
    AlertDialog(onDismissRequest={preview=false},text={
        Column{
            image?.let{Image(it.asImageBitmap(),"Workout image preview",Modifier.fillMaxWidth().weight(1f,false))}
            Row {
                TextButton(onClick={page=0;full=!full}){Text(if(full)"Highlights" else "All pages")}
                if(page>0) TextButton(onClick={page--}){Text("Prev")}
                if(current<pages.lastIndex) TextButton(onClick={page++}){Text("Next")}
            }
        }
    },dismissButton={TextButton(onClick={preview=false}){Text("Close")}}, confirmButton={
    OutlinedButton(enabled = !busy && image!=null, onClick = {
        busy = true
        scope.launch {
            try {
                val files = withContext(Dispatchers.IO) {
                    val stamp = System.currentTimeMillis()
                    pages.mapIndexed { i, rows ->
                        val file = context.exportFile("RPE11-$stamp-${i+1}.png")
                        val bitmap = renderCard(context, colors, session, unit, label, rows, "${i+1} / ${pages.size}")
                        try { file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
                        finally { bitmap.recycle() }
                        file
                    }
                }
                if (files.size == 1) context.share(files.first(), "image/png")
                else context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/png"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files.map {
                        FileProvider.getUriForFile(context, "${context.packageName}.files", it)
                    }))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, "Share workout"))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Toast.makeText(context, "Could not share workout", Toast.LENGTH_SHORT).show()
            } finally { busy = false }
        }
    }) { Text(if (busy) "Preparing card…" else "Share PNG") }
    })
}

private fun renderCard(context: Context, palette: Palette, session: WorkoutWithSets, unit: WeightUnit,
    rotation: String, rows: List<ShareRow>, page: String): Bitmap {
    val image = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val pastel = palette.mode == ThemeMode.PASTEL_POP
    val metal = palette.mode == ThemeMode.ABYSSAL_METAL
    val radius = if (pastel) 54f else if (metal) 32f else 6f
    val family = if (metal) "serif" else if (pastel) "sans-serif" else "sans-serif-condensed"
    fun text(value: String, x: Float, y: Float, size: Float, width: Float, color: Int, end: Boolean = false) {
        paint.color = color
        paint.textAlign = if (end) Paint.Align.RIGHT else Paint.Align.LEFT
        paint.typeface = Typeface.create(family, Typeface.BOLD)
        paint.textSize = size
        if (paint.measureText(value) > width) paint.textSize = (size * width / paint.measureText(value)).coerceAtLeast(22f)
        val count = paint.breakText(value, true, width, null)
        canvas.drawText(if (count == value.length) value else value.take((count-1).coerceAtLeast(0)) + "…", x, y, paint)
    }
    canvas.drawColor(palette.bg)
    paint.color = palette.panel
    canvas.drawRoundRect(40f,40f,1040f,1310f,radius,radius,paint)
    paint.color = palette.accent
    paint.alpha = 38
    if (pastel) {
        canvas.drawCircle(926f, 182f, 180f, paint)
        canvas.drawCircle(745f, 98f, 55f, paint)
    } else if (metal) {
        paint.shader = RadialGradient(900f,180f,490f,palette.accent,Color.TRANSPARENT,Shader.TileMode.CLAMP)
        canvas.drawCircle(900f,180f,490f,paint)
        paint.shader = null
        val random = kotlin.random.Random(11)
        repeat(650) { canvas.drawCircle(random.nextFloat()*1080,random.nextFloat()*1350,random.nextFloat()*3f,paint) }
    } else {
        for (x in 600..930 step 30) canvas.drawLine(x.toFloat(),250f,x+100f,50f,paint)
    }
    if(palette.mode.dataThemeId=="forge"){
        paint.alpha=17
        for(y in 56..1290 step 5) canvas.drawLine(60f,y.toFloat(),1020f,y.toFloat(),paint)
    }
    val logo = BitmapFactory.decodeResource(context.resources,R.drawable.rpe11_logo)
    canvas.drawBitmap(logo,null,Rect(792,72,1004,284),Paint(Paint.FILTER_BITMAP_FLAG))
    val date = Instant.ofEpochMilli(session.workout.startedAtEpochMs).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
    text("RPE 11     /     TRAINING LOG",84f,122f,30f,676f,palette.accent)
    text(session.workout.name,84f,204f,65f,676f,palette.ink)
    text("$date   ·   $rotation",84f,261f,30f,690f,palette.muted)
    val stats = listOf("TONNAGE" to unit.format(session.totalVolumeKg), "DURATION" to StatsCalculator.formatDuration(session.workout.durationSeconds),
        "PR SETS" to session.completedSets.count { it.isPr }.toString())
    stats.forEachIndexed { index, (label, value) ->
        val x = 84f + index * 316f
        text(label,x,360f,25f,296f,palette.muted)
        text(value,x,424f,50f,296f,palette.accent)
    }
    val firstRecord=session.completedSets.firstOrNull { it.isPr }
    text(if(firstRecord==null) "TOP SETS" else "PR    /    "+firstRecord.exerciseName,84f,510f,26f,910f,palette.muted)
    rows.forEachIndexed { i,row ->
        val y = 538f + i*99
        paint.color = palette.muted
        paint.alpha = 55
        paint.strokeWidth = 2f
        canvas.drawLine(84f,y,996f,y,paint)
        text(row.title,84f,y+43,36f,590f,palette.ink)
        text(row.load,996f,y+43,36f,305f,palette.ink,true)
        text(row.detail,84f,y+80,26f,910f,palette.accent)
    }
    if (rows.isEmpty()) text("No working sets logged",84f,600f,34f,910f,palette.ink)
    text("${session.completedSets.size} WORKING SETS",84f,1270f,26f,680f,palette.muted)
    text(page,996f,1270f,26f,180f,palette.muted,true)
    return image
}
