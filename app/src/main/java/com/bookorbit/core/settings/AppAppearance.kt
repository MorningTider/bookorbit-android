package com.bookorbit.core.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

enum class AppFinish {
    ORBIT,
    PAPER,
    FOREST,
    MIDNIGHT,
}

enum class AppIcon {
    CLASSIC,
    SILVER,
    FOREST,
    NIGHT,
}

class LauncherIcons(private val context: Context) {
    private fun component(icon: AppIcon) =
        ComponentName(
            context.packageName,
            "com.bookorbit.app.Launcher" + icon.name.lowercase().replaceFirstChar { it.uppercase() },
        )

    fun current(): AppIcon =
        AppIcon.entries.firstOrNull {
            context.packageManager.getComponentEnabledSetting(component(it)) ==
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } ?: AppIcon.CLASSIC

    fun select(icon: AppIcon) {
        val pm = context.packageManager
        val states =
            AppIcon.entries
                .sortedBy { it != icon }
                .map {
                    Triple(
                        component(it),
                        if (it == icon) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
        if (Build.VERSION.SDK_INT >= 33)
            pm.setComponentEnabledSettings(
                states.map { PackageManager.ComponentEnabledSetting(it.first, it.second, it.third) }
            )
        else states.forEach { pm.setComponentEnabledSetting(it.first, it.second, it.third) }
    }
}
