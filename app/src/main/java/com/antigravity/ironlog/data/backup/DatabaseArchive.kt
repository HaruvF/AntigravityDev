package com.antigravity.ironlog.data.backup

import com.antigravity.ironlog.blocks.decode
import com.antigravity.ironlog.data.local.BlockRecord
import android.content.Context
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import com.antigravity.ironlog.data.local.IronLogDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Copies logical rows so WAL contents are included and the live Room connection stays open. */
class DatabaseArchive(private val room: IronLogDatabase, private val context: Context) {
    private val status = context.getSharedPreferences("backup_check",0)
    fun verification() = status.getString("latest",null)
    private val personal = PersonalArchive(context)
    private companion object { val lock = Mutex() }

    private val tables = listOf("training_blocks", "workouts", "exercise_catalog", "workout_templates", "equipment",
        "body_measurements", "weight_logs", "scheduled_workouts", "template_exercises", "exercise_sets")
    private val db get() = room.openHelper.writableDatabase

    private fun rows(cursor: Cursor) = cursor.use {
        val result = JSONArray()
        while (it.moveToNext()) {
            val row = JSONObject()
            it.columnNames.forEachIndexed { i, key ->
                row.put(key, when (it.getType(i)) {
                    Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                    Cursor.FIELD_TYPE_INTEGER -> it.getLong(i)
                    Cursor.FIELD_TYPE_FLOAT -> it.getDouble(i)
                    else -> it.getString(i)
                })
            }
            result.put(row)
        }
        result
    }

    suspend fun snapshot(): JSONObject = withContext(Dispatchers.IO) {
        lock.withLock {
            val data = room.withTransaction {
                JSONObject().apply {
                    put("schema", db.version)
                    put("archiveVersion", 2)
                    tables.forEach { put(it, rows(db.query("SELECT * FROM $it"))) }
                }
            }
            data.put("personal", personal.snapshot())
        }
    }

    // Schema 12 archives do not contain the original prescription. Never guess it.
    private fun upgrade(data: JSONObject): JSONObject {
        val schema = data.getInt("schema")
        require(schema in 12..db.version) { "Unsupported database schema" }
        if(schema<16) {
            data.put("training_blocks",JSONArray())
            val rows=data.getJSONArray("exercise_sets")
            for(i in 0 until rows.length())rows.getJSONObject(i).put("blockTarget",JSONObject.NULL)
            data.put("schema",db.version)
        }
        if (schema < 15) {
            IronLogDatabase.additions.forEach { (table, fields) ->
                val records = data.getJSONArray(table)
                for (i in 0 until records.length()) fields.forEach { records.getJSONObject(i).put(it,JSONObject.NULL) }
            }
            data.put("schema",db.version)
        }
        if (schema < 14) {
            val sets = data.getJSONArray("exercise_sets")
            for (i in 0 until sets.length()) {
                val row = sets.getJSONObject(i)
                if (schema == 12) row.put("targetReps", JSONObject.NULL)
                row.put("manualTarget", JSONObject.NULL)
            }
            data.put("schema", db.version)
        }
        if (data.has("archiveVersion")) {
            require(data.getInt("archiveVersion") == 2)
            data.getJSONObject("personal")
        } else require(!data.has("personal"))
        return data
    }

    private fun fields(table: String) = db.query("SELECT * FROM $table LIMIT 0").use { it.columnNames.toList() }

    private fun validateSettings(data: JSONObject) {
        val settings = data.getJSONArray("equipment")
        require(settings.length() <= 1)
        if (settings.length() == 0) return
        val row = settings.getJSONObject(0)
        require(row.getInt("id") == 1 && row.getInt("cycleLength") in 1..100)
        require(row.getDouble("incrementKg") in 0.001..500.0 && row.getDouble("barKg") in 0.001..500.0)
        val plates = row.getString("plates").split(",")
        require(plates.size <= 30)
        for (pair in plates) {
            require(pair.substringBefore(":").toDouble() in 0.001..500.0 && pair.substringAfter(":").toInt() in 2..100)
        }
    }

    private fun insert(data: JSONObject, execute: (String, Array<Any?>) -> Unit) {
        require(data.getInt("schema") == db.version) { "Backup schema differs from this app" }
        for (table in tables) {
            val columns = fields(table)
            val sql = "INSERT INTO $table (${columns.joinToString()}) VALUES (${columns.joinToString { "?" }})"
            val records = data.getJSONArray(table)
            for (i in 0 until records.length()) {
                val row = records.getJSONObject(i)
                require(row.length() == columns.size && columns.all { row.has(it) })
                execute(sql, columns.map { if (row.isNull(it)) null else row.get(it) }.toTypedArray())
            }
        }
    }

    private fun writeCopy(file: File, data: JSONObject) {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { target ->
            target.beginTransaction()
            try {
                db.query("SELECT tbl_name,sql FROM sqlite_master WHERE type IN ('table','index') AND sql IS NOT NULL ORDER BY type DESC").use {
                    while (it.moveToNext()) if (it.getString(0) in tables) target.execSQL(it.getString(1))
                }
                insert(data) { sql, values -> target.execSQL(sql, values) }
                if (data.has("personal")) target.execSQL("CREATE TABLE portable_data (payload TEXT NOT NULL)")
                if (data.has("personal")) target.execSQL("INSERT INTO portable_data VALUES (?)", arrayOf(data.getJSONObject("personal").toString()))
                target.version = db.version
                target.setTransactionSuccessful()
            } finally { target.endTransaction() }
        }
    }

    private fun checkMedia(data: JSONObject) {
        val info=data.optJSONObject("personal") ?: return
        if (!info.isNull("photo")) {
            val bytes=android.util.Base64.decode(info.getString("photo"),android.util.Base64.DEFAULT)
            val bounds=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
            android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
            require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096)
            requireNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size,
                android.graphics.BitmapFactory.Options().apply { inSampleSize=8 })).recycle()
        }
    }

    private suspend fun verifyCopy(file: File, data: JSONObject) {
        writeCopy(file,data)
        val copy=validate(file)
        for (table in tables) require(copy.getJSONArray(table).length()==data.getJSONArray(table).length())
        val sessions=copy.getJSONArray("workouts")
        require((0 until sessions.length()).count { sessions.getJSONObject(it).isNull("finishedAtEpochMs") }<=1)
        val blocks=copy.getJSONArray("training_blocks")
        var running=0
        for (i in 0 until blocks.length()) {
            val row=blocks.getJSONObject(i)
            val b=BlockRecord(row.getString("id"),row.getString("status"),row.getString("payload")).decode().checked()
            if(b.status=="active" || b.status=="paused")running++
        }
        require(running<=1)
        checkMedia(copy)
    }

    suspend fun exportDb(file: File) = withContext(Dispatchers.IO) {
        val tmp=File.createTempFile("check",".sqlite",file.parentFile)
        try {
            verifyCopy(tmp,snapshot())
            check(tmp.renameTo(file))
        } finally { tmp.delete() }
    }

    suspend fun validate(file: File): JSONObject = withContext(Dispatchers.IO) {
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { source ->
            require(source.version in 12..db.version && source.isDatabaseIntegrityOk) { "Invalid database or schema version" }
            source.rawQuery("PRAGMA foreign_key_check", null).use { require(!it.moveToFirst()) }
            val result = JSONObject().put("schema", source.version)
            for (table in tables) {
                if(table=="training_blocks" && source.version<16) continue
                val expected = rows(db.query("PRAGMA table_info($table)"))
                val actual = rows(source.rawQuery("PRAGMA table_info($table)", null))
                fun signature(info: JSONArray) = (0 until info.length()).map {
                    val col = info.getJSONObject(it)
                    listOf("name", "type", "notnull", "pk").map { key -> col.getString(key) }
                }.sortedBy { it.first() }
                val columns = signature(expected).filterNot { (source.version<15 && it.first() in IronLogDatabase.additions[table].orEmpty()) || table == "exercise_sets" &&
                    ((source.version<16 && it.first()=="blockTarget") || (source.version == 12 && it.first() == "targetReps") ||
                        (source.version < 14 && it.first() == "manualTarget")) }
                require(signature(actual) == columns) { "Incompatible $table" }
                result.put(table, rows(source.rawQuery("SELECT * FROM $table", null)))
            }
            source.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='portable_data'", null).use { tables ->
                if (tables.moveToFirst()) source.rawQuery("SELECT payload FROM portable_data", null).use {
                    require(it.count == 1 && it.moveToFirst())
                    result.put("archiveVersion", 2).put("personal", JSONObject(it.getString(0)))
                }
            }
            validateSettings(result)
            upgrade(result)
        }
    }

    suspend fun restore(raw: JSONObject) = withContext(Dispatchers.IO) {
        lock.withLock {
            val data = upgrade(raw)
            validateSettings(data)
            val stage=File.createTempFile("restore",".sqlite",context.cacheDir)
            try { verifyCopy(stage,data) } finally { stage.delete() }
            val incoming = data.optJSONObject("personal")
            val before = if (incoming != null) personal.snapshot() else null
            var touched = false
            try {
                room.withTransaction {
                    tables.asReversed().forEach { db.execSQL("DELETE FROM $it") }
                    insert(data) { sql, values -> db.execSQL(sql, values) }
                    db.query("PRAGMA foreign_key_check").use { require(!it.moveToFirst()) }
                    db.query("SELECT count(*) FROM workouts WHERE finishedAtEpochMs IS NULL").use {
                        require(it.moveToFirst() && it.getInt(0) <= 1)
                    }
                    if (incoming != null) {
                        touched = true
                        personal.restore(incoming)
                    }
                }
            } catch (failure: Throwable) {
                if (touched && before != null) withContext(NonCancellable) {
                    personal.restore(before)
                }
                throw failure
            }
        }
    }

    suspend fun verifiedJson():String=withContext(Dispatchers.IO){
        val payload=snapshot().toString()
        val temp=File.createTempFile("verify",".sqlite",context.cacheDir)
        try { verifyCopy(temp, JSONObject(payload)) } finally { temp.delete() }
        payload
    }

    suspend fun roll(folder: File) = withContext(Dispatchers.IO) {
        folder.mkdirs()
        val tmp = File.createTempFile("snapshot", ".tmp", folder)
        try {
            val data=snapshot()
            val payload=data.toString()
            tmp.writeText(payload)
            val read=tmp.readText()
            check(read==payload)
            val checkFile=File.createTempFile("verify",".sqlite",folder)
            try { verifyCopy(checkFile,JSONObject(read)) } finally { checkFile.delete() }
            check(tmp.renameTo(File(folder, "workout-${System.currentTimeMillis()}.json")))
            status.edit().putString("latest","Verified local backup · "+java.time.LocalDate.now()).apply()
            folder.listFiles().orEmpty().filter { it.extension == "json" }
                .sortedByDescending { it.name }.drop(5).forEach { it.delete() }
        } catch(failure:Exception) {
            status.edit().putString("latest","Backup failed · previous copies retained").apply()
            throw failure
        } finally { tmp.delete() }
    }
}
