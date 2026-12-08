package com.example.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalAppStrings
import kotlinx.coroutines.CancellationException

@Composable
internal fun ModelListDialog(load: suspend () -> List<String>, select: (String) -> Unit, dismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    var models by remember { mutableStateOf<List<String>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            models = load()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(strings.modelSetup.fetchModels) },
        text = {
            val loaded = models
            when {
                failed -> Text(strings.modelSetup.modelListFailure)
                loaded == null -> CircularProgressIndicator()
                loaded.isEmpty() -> Text(strings.modelSetup.modelListEmpty)
                else -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(loaded, key = { it }) { id ->
                        TextButton(onClick = { select(id) }, modifier = Modifier.fillMaxWidth()) { Text(id) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text(strings.cancel) } }
    )
}
