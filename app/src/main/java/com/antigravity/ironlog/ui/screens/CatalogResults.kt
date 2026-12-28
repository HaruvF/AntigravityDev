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
    val index by rememberResult<ExerciseSearchEngine.Index?>(null, catalog, performedKeys) {
        ExerciseSearchEngine.Index(catalog, performedKeys)
    }
    val current = index
    val results by rememberResult<List<ExerciseCatalogEntity>>(emptyList(), current, query, group) {
        current?.search(query, group).orEmpty()
    }
    return results
}
