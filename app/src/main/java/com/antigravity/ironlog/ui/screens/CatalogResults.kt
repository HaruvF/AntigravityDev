package com.antigravity.ironlog.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.util.ExerciseSearchEngine

@Composable
internal fun rememberCatalogResults(
    catalog: List<ExerciseCatalogEntity>,
    performedKeys: Set<String>,
    query: String,
    group: MuscleGroup?
): List<ExerciseCatalogEntity> {
    val (aliasData,_) = viewPreference("aliases","{}")
    val index by rememberResult<ExerciseSearchEngine.Index?>(null, catalog, performedKeys,aliasData) {
        val aliases=runCatching { val obj=org.json.JSONObject(aliasData)
            obj.keys().asSequence().associateWith { obj.getString(it) } }.getOrDefault(emptyMap())
        ExerciseSearchEngine.Index(catalog, performedKeys,aliases)
    }
    val current = index
    val results by rememberResult<List<ExerciseCatalogEntity>>(emptyList(), current, query, group) {
        current?.search(query, group).orEmpty()
    }
    return results
}
