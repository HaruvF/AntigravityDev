package com.antigravity.ironlog.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.antigravity.ironlog.data.local.ExerciseCatalogEntity
import com.antigravity.ironlog.data.model.MuscleGroup
import com.antigravity.ironlog.util.ExerciseSearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberCatalogResults(
    catalog: List<ExerciseCatalogEntity>,
    performedKeys: Set<String>,
    query: String,
    group: MuscleGroup?
): List<ExerciseCatalogEntity> {
    val index by produceState<ExerciseSearchEngine.Index?>(null, catalog, performedKeys) {
        value = withContext(Dispatchers.Default) { ExerciseSearchEngine.Index(catalog, performedKeys) }
    }
    val current = index
    val results by produceState<List<ExerciseCatalogEntity>>(emptyList(), current, query, group) {
        value = withContext(Dispatchers.Default) { current?.search(query, group).orEmpty() }
    }
    return results
}
