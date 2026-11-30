package com.bookorbit.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bookorbit.R

private val DURATION_PRESETS_MIN = listOf(5, 10, 15, 30, 45, 60)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    remainingSec: Long?,
    endOfChapter: Boolean,
    chapters: List<ResolvedChapter>,
    positionSec: Double,
    totalDurationSec: Double,
    targetChapterTitle: String?,
    onSetMinutes: (Int) -> Unit,
    onSetEndOfChapter: () -> Unit,
    onSetChapter: (Int) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    var custom by rememberSaveable { mutableStateOf("") }
    val minutes = custom.toIntOrNull()?.takeIf { it in 1..720 }
    val current = PlaybackQueue.currentChapterIndex(chapters, positionSec).coerceAtLeast(0)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            Modifier.fillMaxWidth().fillMaxHeight(.85f).imePadding().testTag("sleep-timer-list"),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.sleep_timer),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
            if (remainingSec != null)
                item {
                    Text(
                        if (endOfChapter && targetChapterTitle != null)
                            stringResource(R.string.sleep_target_chapter, targetChapterTitle)
                        else if (endOfChapter) stringResource(R.string.sleep_pausing_end_of_chapter)
                        else
                            stringResource(
                                R.string.sleep_pausing_in,
                                formatTime(remainingSec.toDouble()),
                            )
                    )
                    OutlinedButton({
                        onCancel()
                        onDismiss()
                    }) {
                        Text(stringResource(R.string.cancel_timer))
                    }
                }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DURATION_PRESETS_MIN.forEach { value ->
                        FilterChip(
                            false,
                            {
                                onSetMinutes(value)
                                onDismiss()
                            },
                            label = { Text(stringResource(R.string.min, value)) },
                        )
                    }
                    FilterChip(
                        endOfChapter,
                        {
                            onSetEndOfChapter()
                            onDismiss()
                        },
                        enabled = chapters.isNotEmpty(),
                        label = { Text(stringResource(R.string.end_of_chapter)) },
                    )
                }
            }
            item {
                OutlinedTextField(
                    custom,
                    { custom = it.filter { c -> c in '0'..'9' } },
                    label = { Text(stringResource(R.string.sleep_custom_minutes)) },
                    supportingText = { Text(stringResource(R.string.sleep_custom_range)) },
                    singleLine = true,
                    isError = custom.isNotEmpty() && minutes == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    {
                        minutes?.let(onSetMinutes)
                        onDismiss()
                    },
                    enabled = minutes != null,
                ) {
                    Text(stringResource(R.string.sleep_apply_custom))
                }
            }
            if (chapters.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.sleep_choose_chapter),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(count = (chapters.size - current).coerceAtLeast(0), key = { it + current }) {
                    offset ->
                    val index = current + offset
                    val end = chapters.getOrNull(index + 1)?.startSec ?: totalDurationSec
                    val enabled = end.isFinite() && end > positionSec
                    ListItem(
                        headlineContent = { Text(chapters[index].title) },
                        modifier =
                            Modifier.testTag("sleep-chapter-$index").clickable(enabled = enabled) {
                                onSetChapter(index)
                                onDismiss()
                            },
                    )
                }
            }
        }
    }
}
