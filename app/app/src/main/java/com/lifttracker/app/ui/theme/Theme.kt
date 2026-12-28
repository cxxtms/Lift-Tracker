package com.lifttracker.app.ui.theme

import androidx.annotation.StringRes
import com.lifttracker.app.R
import com.lifttracker.app.l10n.str
import android.app.Activity
import android.content.SharedPreferences
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(@StringRes private val labelRes: Int) {
    SYSTEM(R.string.theme_mode_system),
    DARK(R.string.theme_mode_dark),
    LIGHT(R.string.theme_mode_light);

    val label: String get() = str(labelRes)
}

enum class ThemePreset(
    @StringRes private val titleRes: Int,
    @StringRes private val subtitleRes: Int,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
) {
    GLASS_SPECTRUM(
        titleRes = R.string.theme_preset_glass_spectrum,
        subtitleRes = R.string.theme_preset_electric_cyan_neon_magenta_ember_gold,
        primary = GlassCyan,
        secondary = NeonMagenta,
        tertiary = EmberAmber,
    ),
    COBALT_OVERLOAD(
        titleRes = R.string.theme_preset_cobalt_overload,
        subtitleRes = R.string.theme_preset_power_blue_electric_cyan_emerald,
        primary = CobaltLift,
        secondary = GlassCyan,
        tertiary = LiftGreen,
    ),
    RUNNER_TEAL(
        titleRes = R.string.theme_preset_runner_teal,
        subtitleRes = R.string.theme_preset_endurance_teal_coral_pulse_ai_purple,
        primary = RunnerTeal,
        secondary = PulseCoral,
        tertiary = AiPurple,
    ),
    GARMIN_BLUE(
        titleRes = R.string.theme_preset_garmin_connect,
        subtitleRes = R.string.theme_preset_telemetry_blue_cyan_indigo,
        primary = GarminBlue,
        secondary = RunnerTeal,
        tertiary = Color(0xFF7C4DFF),
    ),
    SAMSUNG_GREEN(
        titleRes = R.string.theme_preset_galaxy_emerald,
        subtitleRes = R.string.theme_preset_vitality_green_mint_sky_blue,
        primary = SamsungGreen,
        secondary = Color(0xFF00E676),
        tertiary = Color(0xFF29B6F6),
    ),
    TRACKSIDE_BLAZE(
        titleRes = R.string.theme_preset_trackside_blaze,
        subtitleRes = R.string.theme_preset_racing_orange_warm_gold_neon_rose,
        primary = Color(0xFFFF5722),
        secondary = Color(0xFFFFC107),
        tertiary = Color(0xFFFF4081),
    ),
    CYBER_NEON(
        titleRes = R.string.theme_preset_cyber_neon,
        subtitleRes = R.string.theme_preset_electric_violet_neon_cyan_coral,
        primary = AiPurple,
        secondary = Color(0xFF00E5FF),
        tertiary = PulseCoral,
    ),
    CARDIO_CRIMSON(
        titleRes = R.string.theme_preset_cardio_crimson,
        subtitleRes = R.string.theme_preset_high_intensity_red_amber_deep_violet,
        primary = Color(0xFFFF3B5C),
        secondary = Color(0xFFFF9800),
        tertiary = Color(0xFF8C52FF),
    ),
    CHAMPIONSHIP_GOLD(
        titleRes = R.string.theme_preset_championship_gold,
        subtitleRes = R.string.theme_preset_podium_amber_forest_emerald_indigo,
        primary = Color(0xFFF59E0B),
        secondary = Color(0xFF10B981),
        tertiary = Color(0xFF6366F1),
    ),
    CUSTOM(
        titleRes = R.string.theme_preset_custom_palette,
        subtitleRes = R.string.theme_preset_personalized_primary_secondary_tertiary_colo,
        primary = GlassCyan,
        secondary = NeonMagenta,
        tertiary = EmberAmber,
    );

    val title: String get() = str(titleRes)
    val subtitle: String get() = str(subtitleRes)

    companion object {
        val selectablePresets: List<ThemePreset> = entries.filter { it != CUSTOM }
    }
}

data class ThemeConfig(
    val mode: ThemeMode = ThemeMode.DARK,
    val preset: ThemePreset = ThemePreset.GLASS_SPECTRUM,
    val amoledBlack: Boolean = false,
    val customPrimaryArgb: Int = GlassCyan.toArgb(),
    val customSecondaryArgb: Int = NeonMagenta.toArgb(),
    val customTertiaryArgb: Int = EmberAmber.toArgb(),
) {
    val activePrimary: Color
        get() = if (preset == ThemePreset.CUSTOM) Color(customPrimaryArgb) else preset.primary

    val activeSecondary: Color
        get() = if (preset == ThemePreset.CUSTOM) Color(customSecondaryArgb) else preset.secondary

    val activeTertiary: Color
        get() = if (preset == ThemePreset.CUSTOM) Color(customTertiaryArgb) else preset.tertiary

    companion object {
        private const val KEY_MODE = "theme_mode"
        private const val KEY_PRESET = "theme_preset"
        private const val KEY_AMOLED = "theme_amoled"
        private const val KEY_PRIMARY = "theme_custom_primary"
        private const val KEY_SECONDARY = "theme_custom_secondary"
        private const val KEY_TERTIARY = "theme_custom_tertiary"

        fun fromPrefs(sp: SharedPreferences): ThemeConfig {
            val mode = sp.getString(KEY_MODE, null)?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK
            val preset = sp.getString(KEY_PRESET, null)?.let {
                runCatching { ThemePreset.valueOf(it) }.getOrNull()
            } ?: ThemePreset.GLASS_SPECTRUM
            val amoled = sp.getBoolean(KEY_AMOLED, false)
            val primary = sp.getInt(KEY_PRIMARY, preset.primary.toArgb())
            val secondary = sp.getInt(KEY_SECONDARY, preset.secondary.toArgb())
            val tertiary = sp.getInt(KEY_TERTIARY, preset.tertiary.toArgb())
            return ThemeConfig(
                mode = mode,
                preset = preset,
                amoledBlack = amoled,
                customPrimaryArgb = primary,
                customSecondaryArgb = secondary,
                customTertiaryArgb = tertiary,
            )
        }

        fun saveToPrefs(editor: SharedPreferences.Editor, config: ThemeConfig) {
            editor.putString(KEY_MODE, config.mode.name)
            editor.putString(KEY_PRESET, config.preset.name)
            editor.putBoolean(KEY_AMOLED, config.amoledBlack)
            editor.putInt(KEY_PRIMARY, config.customPrimaryArgb)
            editor.putInt(KEY_SECONDARY, config.customSecondaryArgb)
            editor.putInt(KEY_TERTIARY, config.customTertiaryArgb)
        }

        fun toHex(color: Color): String {
            val argb = color.toArgb()
            return String.format("#%06X", 0xFFFFFF and argb)
        }

        fun parseHex(input: String): Color? {
            val clean = input.trim().removePrefix("#")
            if (clean.length != 6) return null
            val rgb = clean.toLongOrNull(16) ?: return null
            return Color((0xFF000000L or rgb).toInt())
        }
    }
}

private fun blend(a: Color, b: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    return Color(
        red = a.red * (1f - t) + b.red * t,
        green = a.green * (1f - t) + b.green * t,
        blue = a.blue * (1f - t) + b.blue * t,
        alpha = 1f,
    )
}

private fun buildDarkColorScheme(config: ThemeConfig): ColorScheme {
    val p = config.activePrimary
    val s = config.activeSecondary
    val t = config.activeTertiary

    val bg = if (config.amoledBlack) Color(0xFF000000) else DarkBackground
    val surface = if (config.amoledBlack) Color(0xFF070A10) else DarkSurface
    val surfaceVariant = if (config.amoledBlack) Color(0xFF121824) else DarkSurfaceVariant
    val surfaceContainer = if (config.amoledBlack) Color(0xFF0C1018) else DarkSurfaceContainer
    val surfaceContainerHigh = if (config.amoledBlack) Color(0xFF161D2B) else DarkSurfaceContainerHigh
    val surfaceContainerHighest = if (config.amoledBlack) Color(0xFF20293C) else Color(0xFF2B364C)

    return darkColorScheme(
        primary = p,
        onPrimary = if (p.luminance() > 0.35f) blend(p, Color.Black, 0.82f) else Color.White,
        primaryContainer = blend(p, bg, 0.72f),
        onPrimaryContainer = blend(p, Color.White, 0.42f),
        secondary = s,
        onSecondary = if (s.luminance() > 0.35f) blend(s, Color.Black, 0.82f) else Color.White,
        secondaryContainer = blend(s, bg, 0.72f),
        onSecondaryContainer = blend(s, Color.White, 0.42f),
        tertiary = t,
        onTertiary = if (t.luminance() > 0.35f) blend(t, Color.Black, 0.82f) else Color.White,
        tertiaryContainer = blend(t, bg, 0.72f),
        onTertiaryContainer = blend(t, Color.White, 0.42f),
        background = bg,
        onBackground = DarkOnBackground,
        surface = surface,
        onSurface = DarkOnSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
    )
}

private fun buildLightColorScheme(config: ThemeConfig): ColorScheme {
    val rawP = config.activePrimary
    val rawS = config.activeSecondary
    val rawT = config.activeTertiary

    // Ensure enough contrast on white cards in light mode
    val p = if (rawP.luminance() > 0.45f) blend(rawP, Color.Black, 0.25f) else rawP
    val s = if (rawS.luminance() > 0.45f) blend(rawS, Color.Black, 0.22f) else rawS
    val t = if (rawT.luminance() > 0.45f) blend(rawT, Color.Black, 0.22f) else rawT

    return lightColorScheme(
        primary = p,
        onPrimary = Color.White,
        primaryContainer = blend(rawP, Color.White, 0.80f),
        onPrimaryContainer = blend(rawP, Color.Black, 0.68f),
        secondary = s,
        onSecondary = Color.White,
        secondaryContainer = blend(rawS, Color.White, 0.82f),
        onSecondaryContainer = blend(rawS, Color.Black, 0.68f),
        tertiary = t,
        onTertiary = Color.White,
        tertiaryContainer = blend(rawT, Color.White, 0.82f),
        onTertiaryContainer = blend(rawT, Color.Black, 0.68f),
        background = LightBackground,
        onBackground = LightOnBackground,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceVariant,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = Color(0xFFCBD5E1),
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
    )
}

@Composable
fun LiftTrackerTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeConfig.mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (useDark) buildDarkColorScheme(themeConfig) else buildLightColorScheme(themeConfig)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
