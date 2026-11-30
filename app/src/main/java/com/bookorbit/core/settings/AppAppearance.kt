package com.bookorbit.core.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

enum class AppFinish(val titleResource: Int) {
    ORBIT(com.bookorbit.R.string.finish_orbit),
    PAPER(com.bookorbit.R.string.finish_paper),
    FOREST(com.bookorbit.R.string.finish_forest),
    MIDNIGHT(com.bookorbit.R.string.finish_midnight),
    BRASS(com.bookorbit.R.string.finish_brass),
    GOLD(com.bookorbit.R.string.finish_gold),
    VELLUM(com.bookorbit.R.string.finish_vellum),
    ELECTRUM(com.bookorbit.R.string.finish_electrum),
    COPPER(com.bookorbit.R.string.finish_copper),
    ROSE_GOLD(com.bookorbit.R.string.finish_rose_gold),
    GARNET(com.bookorbit.R.string.finish_garnet),
    VERDIGRIS(com.bookorbit.R.string.finish_verdigris),
    MALACHITE(com.bookorbit.R.string.finish_malachite),
    STEEL_BLUE(com.bookorbit.R.string.finish_steel_blue),
    LAPIS(com.bookorbit.R.string.finish_lapis),
    TITANIUM(com.bookorbit.R.string.finish_titanium),
    AMETHYST(com.bookorbit.R.string.finish_amethyst),
    SILVER(com.bookorbit.R.string.finish_silver),
    PEWTER(com.bookorbit.R.string.finish_pewter),
    GUNMETAL(com.bookorbit.R.string.finish_gunmetal),
    NIELLO(com.bookorbit.R.string.finish_niello),
    IRON_GALL(com.bookorbit.R.string.finish_iron_gall),
    OBSIDIAN(com.bookorbit.R.string.finish_obsidian);

    val isReferenceFinish: Boolean
        get() = this !in setOf(ORBIT, PAPER, FOREST, MIDNIGHT)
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
