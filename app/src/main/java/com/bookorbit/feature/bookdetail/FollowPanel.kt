package com.bookorbit.feature.bookdetail

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.model.BookFollowSettings

@Composable
internal fun FollowPanel(ui: BookDetailViewModel.UiState, vm: BookDetailViewModel) {
    val response = ui.follow ?: return
    val follow = response.follow
    val active = response.job?.status in listOf("queued", "running")
    var fileId by remember(follow?.fileId, response.files) { mutableStateOf(follow?.fileId ?: response.files.firstOrNull()?.id) }
    var sourceId by remember(follow?.sourceBookId, response.candidates) { mutableStateOf(follow?.sourceBookId ?: response.candidates.firstOrNull()?.sourceBookId) }
    var status by remember(follow?.statusOverride) { mutableStateOf(follow?.statusOverride) }
    var automatic by remember(follow?.autoEnabled) { mutableStateOf(follow?.autoEnabled ?: false) }
    val ongoing = (status ?: follow?.sourceStatus) == "ongoing"
    val editable = vm.canManageFollow && !ui.followBusy && !active
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.follow_explanation))
        follow?.let {
            Text(stringResource(R.string.follow_chapters, it.chapterCount, it.availableChapters))
        }
        FollowChoice(stringResource(R.string.follow_source), sourceId.orEmpty(), editable,
            response.candidates.map { it.sourceBookId to it.sourceBookId }, { sourceId = it })
        FollowChoice(stringResource(R.string.follow_file), response.files.firstOrNull { it.id == fileId }?.name.orEmpty(), editable,
            response.files.map { it.id.toString() to it.name }, { fileId = it.toInt() })
        val statuses = listOf("source" to stringResource(R.string.follow_use_source),
            "ongoing" to stringResource(R.string.follow_ongoing), "completed" to stringResource(R.string.follow_completed),
            "unknown" to stringResource(R.string.follow_unknown))
        FollowChoice(stringResource(R.string.follow_status), statuses.first { it.first == (status ?: "source") }.second,
            editable, statuses, { status = it.takeUnless { key -> key == "source" }; if ((status ?: follow?.sourceStatus) != "ongoing") automatic = false })
        Row {
            Switch(checked = automatic, onCheckedChange = { automatic = it },
                enabled = editable && (automatic || response.downloadEnabled && ongoing))
            Text(stringResource(R.string.follow_auto), modifier = Modifier.padding(12.dp))
        }
        response.job?.let { job ->
            val statusLabel = stringResource(when (job.status) {
                "queued" -> R.string.sources_queued
                "running" -> R.string.sources_downloading
                "completed" -> R.string.sources_completed
                "failed" -> R.string.sources_failed
                "cancelled" -> R.string.sources_cancelled
                else -> R.string.sources_unknown
            })
            Text(stringResource(R.string.follow_job, statusLabel, job.done, job.total ?: 0))
            job.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        if (ui.followError) Text(stringResource(R.string.follow_error), color = MaterialTheme.colorScheme.error)
        if (vm.canManageFollow) {
            Button(onClick = { vm.saveFollow(BookFollowSettings(fileId!!, sourceId!!, automatic && ongoing, status)) },
                enabled = editable && fileId != null && sourceId != null) { Text(stringResource(R.string.follow_save)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = vm::checkFollow, enabled = editable && follow != null) { Text(stringResource(R.string.follow_check)) }
                Button(onClick = vm::updateFollow, enabled = editable && response.downloadEnabled && follow != null) { Text(stringResource(R.string.follow_update)) }
            }
        }
        OutlinedButton(onClick = vm::refreshFollow, enabled = !ui.followBusy) { Text(stringResource(R.string.follow_refresh)) }
    }
}

@Composable
private fun FollowChoice(label: String, value: String, enabled: Boolean, choices: List<Pair<String, String>>, onChoose: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { expanded = true }, enabled = enabled) { Text(value) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                choices.forEach { (key, name) ->
                    DropdownMenuItem(text = { Text(name) }, onClick = { onChoose(key); expanded = false })
                }
            }
        }
    }
}
