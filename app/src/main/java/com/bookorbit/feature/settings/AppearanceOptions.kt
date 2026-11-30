package com.bookorbit.feature.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bookorbit.R
import com.bookorbit.core.settings.*
import com.bookorbit.ui.theme.appFinishPreview

@Composable
internal fun AppearanceOptions(vm: SettingsViewModel, onOpen: () -> Unit) {
    val selected by vm.appFinish.collectAsStateWithLifecycle()
    OutlinedCard(
        onClick = onOpen,
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("appearance-settings-entry"),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.appearance_manage),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(selected.titleResource),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Default.ChevronRight, null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(vm: SettingsViewModel = hiltViewModel()) {
    val selected by vm.appFinish.collectAsStateWithLifecycle()
    val icon by vm.selectedIcon.collectAsStateWithLifecycle()
    val mode by vm.themeMode.collectAsStateWithLifecycle()
    val dynamic by vm.dynamicColor.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(2) }
    val tabs =
        listOf(R.string.appearance_theme, R.string.appearance_icons, R.string.appearance_finishes)
    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                SegmentedButton(
                    selected = tab == index,
                    onClick = { tab = index },
                    shape = SegmentedButtonDefaults.itemShape(index, tabs.size),
                ) {
                    Text(stringResource(title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        when (tab) {
            0 ->
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ThemeMode.entries.forEach { choice ->
                        OutlinedButton(
                            onClick = { vm.setThemeMode(choice) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                (if (choice == mode) "✓ " else "") +
                                    stringResource(
                                        when (choice) {
                                            ThemeMode.SYSTEM -> R.string.theme_system
                                            ThemeMode.LIGHT -> R.string.theme_light
                                            ThemeMode.DARK -> R.string.theme_dark
                                        }
                                    )
                            )
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                        SettingsRow(
                            stringResource(R.string.settings_material_you),
                            stringResource(R.string.settings_material_you_desc),
                            trailing = {
                                Switch(checked = dynamic, onCheckedChange = vm::setDynamicColor)
                            },
                        )
                }
            1 ->
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(108.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(AppIcon.entries, key = { it.name }) { choice ->
                        OutlinedCard(
                            onClick = { vm.setIcon(choice) },
                            modifier = Modifier.semantics { this.selected = icon == choice },
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AndroidView(
                                    factory = { context -> android.widget.ImageView(context) },
                                    update = { view ->
                                        view.setImageResource(
                                            when (choice) {
                                                AppIcon.CLASSIC -> R.mipmap.ic_launcher
                                                AppIcon.SILVER -> R.mipmap.ic_launcher_silver
                                                AppIcon.FOREST -> R.mipmap.ic_launcher_forest
                                                AppIcon.NIGHT -> R.mipmap.ic_launcher_night
                                            }
                                        )
                                    },
                                    modifier = Modifier.size(64.dp),
                                )
                                Text(
                                    (if (icon == choice) "✓ " else "") + iconLabel(choice),
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            stringResource(R.string.appearance_icon_hint),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            else ->
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("appearance-finish-grid"),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        OutlinedCard(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Outlined.MenuBook,
                                    null,
                                    Modifier.size(64.dp).padding(end = 16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column {
                                    Text(
                                        stringResource(R.string.appearance_current_finish),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        stringResource(selected.titleResource),
                                        style = MaterialTheme.typography.headlineSmall,
                                    )
                                    Text(
                                        stringResource(
                                            if (dark) R.string.appearance_on_ink
                                            else R.string.appearance_on_paper
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    items(AppFinish.entries.filter { it.isReferenceFinish }, key = { it.name }) {
                        finish ->
                        FinishCard(finish, selected, dark) { vm.setFinish(finish) }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            stringResource(R.string.appearance_custom_finishes),
                            modifier = Modifier.padding(vertical = 12.dp),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(AppFinish.entries.filter { !it.isReferenceFinish }, key = { it.name }) {
                        finish ->
                        FinishCard(finish, selected, dark) { vm.setFinish(finish) }
                    }
                }
        }
    }
}

@Composable
private fun FinishCard(finish: AppFinish, selected: AppFinish, dark: Boolean, onClick: () -> Unit) {
    val colors = appFinishPreview(finish, dark)
    val active = selected == finish
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics { this.selected = active },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = colors.background),
        border =
            BorderStroke(
                if (active) 2.dp else 1.dp,
                if (active) colors.primary else colors.outlineVariant,
            ),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Aa",
                    color = colors.primary,
                    fontSize = 26.sp,
                    fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic,
                )
                Text(
                    stringResource(finish.titleResource),
                    color = colors.onBackground,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier.fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(listOf(colors.primary, colors.background))
                        )
                )
            }
            if (active)
                Icon(
                    Icons.Default.CheckCircle,
                    null,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(15.dp),
                    tint = colors.primary,
                )
            else
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                )
        }
    }
}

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
