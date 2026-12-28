package com.antigravity.ironlog.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Drop stale results immediately. A cancelled computation cannot publish to a new key. */
@Composable
internal fun <T> rememberResult(initial: T, vararg keys: Any?, compute: () -> T): State<T> {
    val result = remember(*keys) { mutableStateOf(initial) }
    LaunchedEffect(result) {
        result.value = withContext(Dispatchers.Default) { compute() }
    }
    return result
}
