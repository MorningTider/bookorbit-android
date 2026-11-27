package com.bookorbit.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bookorbit.R
import com.bookorbit.core.settings.*
import com.bookorbit.ui.theme.appFinishPreview

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceOptions(vm: SettingsViewModel) {
    val selected by vm.appFinish.collectAsState()
    val icon by vm.selectedIcon.collectAsState()
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.appearance_finishes),
            style = MaterialTheme.typography.titleMedium,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppFinish.entries.forEach { finish ->
                val colors =
                    appFinishPreview(finish, MaterialTheme.colorScheme.background.luminance() < .5f)
                OutlinedCard(
                    onClick = { vm.setFinish(finish) },
                    modifier = Modifier.width(132.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth()
                            .height(40.dp)
                            .background(colors.background)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            Modifier.size(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.primary)
                        )
                        Box(
                            Modifier.weight(1f)
                                .height(20.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.surfaceContainer)
                        )
                    }
                    Text(
                        (if (selected == finish) "✓ " else "") + finishLabel(finish),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }
        Text(
            stringResource(R.string.appearance_icons),
            style = MaterialTheme.typography.titleMedium,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcon.entries.forEach { choice ->
                FilterChip(
                    selected = icon == choice,
                    onClick = { vm.setIcon(choice) },
                    label = { Text(iconLabel(choice)) },
                )
            }
        }
        Text(
            stringResource(R.string.appearance_icon_hint),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun finishLabel(value: AppFinish) =
    stringResource(
        when (value) {
            AppFinish.ORBIT -> R.string.finish_orbit
            AppFinish.PAPER -> R.string.finish_paper
            AppFinish.FOREST -> R.string.finish_forest
            AppFinish.MIDNIGHT -> R.string.finish_midnight
        }
    )

@Composable
private fun iconLabel(value: AppIcon) =
    stringResource(
        when (value) {
            AppIcon.CLASSIC -> R.string.icon_classic
            AppIcon.SILVER -> R.string.icon_silver
            AppIcon.FOREST -> R.string.finish_forest
            AppIcon.NIGHT -> R.string.finish_midnight
        }
    )
