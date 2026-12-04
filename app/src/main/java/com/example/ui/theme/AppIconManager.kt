package com.example.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.example.data.AccentColor
import com.example.data.MainThemeColor

object AppIconManager {

    const val DEFAULT_ALIAS = "com.example.LauncherDefault"

    val allAliases: List<String> = listOf(
        DEFAULT_ALIAS,
        "com.example.LauncherObsidianCoral",
        "com.example.LauncherObsidianTeal",
        "com.example.LauncherObsidianCobalt",
        "com.example.LauncherObsidianEmerald",
        "com.example.LauncherObsidianLavender",
        "com.example.LauncherMidnightAmber",
        "com.example.LauncherMidnightCoral",
        "com.example.LauncherMidnightTeal",
        "com.example.LauncherMidnightCobalt",
        "com.example.LauncherMidnightEmerald",
        "com.example.LauncherMidnightLavender",
        "com.example.LauncherForestAmber",
        "com.example.LauncherForestCoral",
        "com.example.LauncherForestTeal",
        "com.example.LauncherForestCobalt",
        "com.example.LauncherForestEmerald",
        "com.example.LauncherForestLavender",
        "com.example.LauncherPlumAmber",
        "com.example.LauncherPlumCoral",
        "com.example.LauncherPlumTeal",
        "com.example.LauncherPlumCobalt",
        "com.example.LauncherPlumEmerald",
        "com.example.LauncherPlumLavender",
        "com.example.LauncherAlabasterAmber",
        "com.example.LauncherAlabasterCoral",
        "com.example.LauncherAlabasterTeal",
        "com.example.LauncherAlabasterCobalt",
        "com.example.LauncherAlabasterEmerald",
        "com.example.LauncherAlabasterLavender"
    )

    fun aliasNameFor(
        mainThemeColor: MainThemeColor,
        accentColor: AccentColor
    ): String {
        val baseKey = when (mainThemeColor) {
            MainThemeColor.DEFAULT, MainThemeColor.OBSIDIAN -> "Obsidian"
            MainThemeColor.MIDNIGHT -> "Midnight"
            MainThemeColor.FOREST -> "Forest"
            MainThemeColor.PLUM -> "Plum"
            MainThemeColor.ALABASTER -> "Alabaster"
        }
        if (baseKey == "Obsidian" && accentColor == AccentColor.AMBER) {
            return DEFAULT_ALIAS
        }
        val accentKey = when (accentColor) {
            AccentColor.AMBER -> "Amber"
            AccentColor.CORAL -> "Coral"
            AccentColor.TEAL -> "Teal"
            AccentColor.COBALT -> "Cobalt"
            AccentColor.EMERALD -> "Emerald"
            AccentColor.LAVENDER -> "Lavender"
        }
        return "com.example.Launcher${baseKey}${accentKey}"
    }

    private fun isAliasCurrentlyActive(
        pm: PackageManager,
        packageName: String,
        alias: String
    ): Boolean {
        val state = pm.getComponentEnabledSetting(ComponentName(packageName, alias))
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (alias == DEFAULT_ALIAS && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
    }

    fun isSynced(
        context: Context,
        mainThemeColor: MainThemeColor,
        accentColor: AccentColor
    ): Boolean = runCatching {
        val pm = context.packageManager
        val targetAlias = aliasNameFor(mainThemeColor, accentColor)
        val targetActive = isAliasCurrentlyActive(pm, context.packageName, targetAlias)
        val anyOtherActive = allAliases.any { alias ->
            alias != targetAlias && isAliasCurrentlyActive(pm, context.packageName, alias)
        }
        targetActive && !anyOtherActive
    }.getOrDefault(true)

    fun syncLauncherIcon(
        context: Context,
        mainThemeColor: MainThemeColor,
        accentColor: AccentColor
    ) {
        val pm = context.packageManager
        val targetAlias = aliasNameFor(mainThemeColor, accentColor)

        runCatching {
            val targetActive = isAliasCurrentlyActive(pm, context.packageName, targetAlias)
            val otherActiveAliases = allAliases.filter { alias ->
                alias != targetAlias && isAliasCurrentlyActive(pm, context.packageName, alias)
            }

            if (targetActive && otherActiveAliases.isEmpty()) return

            if (!targetActive) {
                pm.setComponentEnabledSetting(
                    ComponentName(context.packageName, targetAlias),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }

            otherActiveAliases.forEach { alias ->
                pm.setComponentEnabledSetting(
                    ComponentName(context.packageName, alias),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
