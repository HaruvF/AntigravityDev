package com.antigravity.ironlog.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.antigravity.ironlog.IronLogApplication
import com.antigravity.ironlog.data.backup.DatabaseArchive
import com.antigravity.ironlog.data.local.Equipment
import com.antigravity.ironlog.data.model.WeightUnit
import com.antigravity.ironlog.ui.components.CyberCard
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File

internal fun Context.exportFile(name: String) = File(File(cacheDir, "exports").apply { mkdirs() }, name)

internal fun Context.share(file: File, mime: String) {
    val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, "Share RPE 11"))
}

@Composable
internal fun ConfirmRestore(cancel: () -> Unit, restore: () -> Unit) {
    AlertDialog(onDismissRequest = cancel, title = { Text("Replace local data?") },
        text = { Text("Restoring replaces saved records, including active workouts and any settings included in the backup. Export a copy first to keep them.") },
        confirmButton = { TextButton(onClick = restore) { Text("Replace data") } },
        dismissButton = { TextButton(onClick = cancel) { Text("Cancel") } })
}

@Composable
internal fun DatabaseTools(notify: (String) -> Unit, json: suspend () -> String, csv: suspend () -> String) {
    val context = LocalContext.current
    val archive = remember { DatabaseArchive((context.applicationContext as IronLogApplication).database, context.applicationContext) }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    fun runTask(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            try { action() } catch (e: Exception) { notify("Backup error: ${e.message}") }
            finally { busy = false }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runTask {
            pending = withContext(Dispatchers.IO) {
                val file = File.createTempFile("restore", ".db", context.cacheDir)
                try {
                    context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { input.copyTo(it) } }
                    archive.validate(file)
                } finally { file.delete() }
            }
        }
    }
    pending?.let { data ->
        ConfirmRestore({ pending = null }) {
            pending = null
            runTask { archive.restore(data); notify("Backup restored") }
        }
    }
    archive.verification()?.let { Text(it, style=MaterialTheme.typography.bodySmall) }
    Text("Share a copy", style = MaterialTheme.typography.titleSmall)
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        for ((extension, type) in listOf("json" to "application/json", "csv" to "text/csv", "db" to "application/vnd.sqlite3")) {
            TextButton(enabled = !busy, onClick = {
                runTask {
                    val file = context.exportFile("RPE11-${System.currentTimeMillis()}.$extension")
                    withContext(Dispatchers.IO) {
                        if (extension == "db") archive.exportDb(file)
                        else file.writeText(if (extension == "json") json() else csv())
                    }
                    context.share(file, type)
                }
            }) { Text(extension.uppercase()) }
        }
        TextButton(enabled = !busy, onClick = { open.launch(arrayOf("*/*")) }) { Text("Import .db") }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    var show by remember { mutableStateOf(false) }
    TextButton(onClick = { show = !show }) { Text("Local backups · last 5 sessions") }
    if (show) {
        val files by produceState<List<File>>(emptyList()) {
            value = withContext(Dispatchers.IO) {
                context.getDir("backups", 0).listFiles().orEmpty().filter { it.extension == "json" }.sortedByDescending { it.name }
            }
        }
        if (files.isEmpty()) Text("Finish a workout to create a backup.")
        for (file in files) TextButton(enabled = !busy, onClick = {
            runTask { pending = withContext(Dispatchers.IO) { JSONObject(file.readText()) } }
        }) { Text("Restore " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(file.lastModified()))) }
    }
    HorizontalDivider(Modifier.padding(vertical = 10.dp))
}

@Composable
internal fun EquipmentSettings(unit: WeightUnit, notify: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as IronLogApplication
    val dao = app.database.workoutDao()
    val stored by remember { dao.equipment() }.collectAsState(null)
    val prefs = stored ?: Equipment()
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    CyberCard {
        Text("EQUIPMENT & ROTATION", color = MaterialTheme.colorScheme.primary)
        Text("${unit.format(prefs.barKg)} bar · ${prefs.cycleLength} days · ${prefs.formula} e1RM")
        TextButton(onClick = { open = true }) { Text("Configure equipment") }
    }
    if (!open) return
    fun display(kg: Double) = java.math.BigDecimal.valueOf(unit.fromKg(kg))
        .setScale(4, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    val initialInventory=prefs.plates.split(",").joinToString(", "){ display(it.substringBefore(":").toDouble())+":"+it.substringAfter(":") }
    var inventory by remember { mutableStateOf(initialInventory) }
    var bar by remember { mutableStateOf(display(prefs.barKg)) }
    var step by remember { mutableStateOf(display(prefs.incrementKg)) }
    var days by remember { mutableStateOf(prefs.cycleLength.toString()) }
    var draft by remember { mutableStateOf(prefs) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("Equipment · ${unit.symbol}") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(bar, { bar = it }, label = { Text("Bar including collars · ${unit.symbol}") })
            OutlinedTextField(inventory,{inventory=it},label={Text("Plates · ${unit.symbol}:count (both sides)")})
            OutlinedTextField(step, { step = it }, label = { Text("Quick increment") })
            OutlinedTextField(days, { days = it }, label = { Text("Template days per cycle") })
            Text("Estimated max formula")
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                for (f in listOf("Auto", "Epley", "Wathan", "Brzycki")) {
                    FilterChip(draft.formula == f, { draft = draft.copy(formula = f) }, { Text(f) })
                }
            }
            Row {
                FilterChip(draft.female, { draft = draft.copy(female = !draft.female) }, { Text(if (draft.female) "Female" else "Male") })
                FilterChip(draft.equipped, { draft = draft.copy(equipped = !draft.equipped) }, { Text(if (draft.equipped) "Equipped" else "Classic") })
            }
            if (error) Text("Check positive weights and cycle length (1–100).", color = MaterialTheme.colorScheme.error)
        } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        confirmButton = { TextButton(onClick = {
            val value = runCatching {
                fun kg(raw: String) = unit.toKg(raw.trim().toDouble()).also { require(it in 0.001..500.0) }
                val stock=inventory.split(",").also { require(it.size<=30) }.map { entry ->
                    kg(entry.substringBefore(":")) to entry.substringAfter(":","").trim().toInt().also { require(it in 2..100) }
                }
                require(stock.distinctBy { it.first }.size==stock.size)
                draft.copy(plates=if(inventory==initialInventory)prefs.plates else stock.joinToString(","){ "${it.first}:${it.second}" },barKg = if(bar==display(prefs.barKg))prefs.barKg else kg(bar), incrementKg = if(step==display(prefs.incrementKg))prefs.incrementKg else kg(step),
                    cycleLength = days.toInt().also { require(it in 1..100) })
            }.getOrNull()
            if (value == null) error = true else scope.launch {
                dao.saveEquipment(value)
                open = false
                notify("Equipment saved")
            }
        }) { Text("Save") } })
}
