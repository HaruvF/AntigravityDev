package com.antigravity.ironlog.data.backup

import android.content.Context
import android.graphics.BitmapFactory
import com.antigravity.ironlog.data.preferences.UserPreferencesRepository
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.Base64

/** Portable user data outside Room. No content URIs, credentials or OS permission grants. */
internal class PersonalArchive(private val context: Context) {
    private val preferences = UserPreferencesRepository(context)
    private val stores = listOf("lift_goals", "next_workout_notes", "training_views", "session_rest")
    private val photo = File(context.filesDir, "profile.jpg")

    suspend fun snapshot(): JSONObject {
        val data = JSONObject().put("preferences", preferences.snapshot())
        for (name in stores) {
            data.put(name, JSONObject(context.getSharedPreferences(name, 0).all))
        }
        return data.put("photo", if (photo.exists()) Base64.getEncoder().encodeToString(photo.readBytes()) else JSONObject.NULL)
    }

    suspend fun restore(data: JSONObject) {
        val bytes = if (data.get("photo") == JSONObject.NULL) null else {
            val decoded = Base64.getDecoder().decode(data.getString("photo"))
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(decoded, 0, decoded.size, bounds)
            require(bounds.outWidth in 1..4096 && bounds.outHeight in 1..4096)
            decoded
        }
        val edits = stores.filter { it !in listOf("session_rest","training_views") || data.has(it) }.map { name ->
            val values = data.getJSONObject(name)
            val edit = context.getSharedPreferences(name, 0).edit().clear()
            for (key in values.keys()) {
                val value = values.get(key)
                if(name=="session_rest"){
                    if(key=="session") edit.putLong(key,values.getLong(key))
                    else {
                        require(key.matches(Regex("[0-9]+:[0-9]+")))
                        edit.putInt(key,values.getInt(key).also { require(it in 0..600) })
                    }
                } else if (name == "lift_goals" && key == "months") {
                    require(value == 1 || value == 12)
                    edit.putInt(key, value as Int)
                } else {
                    require(value is String)
                    if (name == "lift_goals") {
                        if (key.endsWith(".due")) LocalDate.parse(value)
                        if (".kg." in key) require(value.toDouble().isFinite() && value.toDouble() >= 0)
                    } else if(name=="next_workout_notes") require(key.toLongOrNull() != null)
                    if(name=="training_views" && key=="rotation") com.antigravity.ironlog.util.Rotation.decode(value)
                    edit.putString(key, value)
                }
            }
            edit
        }
        preferences.restore(data.getJSONObject("preferences"))
        edits.forEach { check(it.commit()) }
        if (bytes == null) check(!photo.exists() || photo.delete())
        else {
            val tmp = File.createTempFile("restore", ".jpg", context.filesDir)
            try {
                tmp.writeBytes(bytes)
                check(tmp.renameTo(photo))
            } finally { tmp.delete() }
        }
    }
}
