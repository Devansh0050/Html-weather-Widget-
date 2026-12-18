package com.example.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.toArgb
import com.example.model.AppearanceMode
import com.example.model.WidgetThemePreset

data class WidgetPalette(
  val primary: Int,
  val onPrimary: Int,
  val primaryContainer: Int,
  val onPrimaryContainer: Int,
  val secondaryContainer: Int,
  val onSecondaryContainer: Int,
  val tertiary: Int,
  val tertiaryContainer: Int,
  val onTertiaryContainer: Int,
  val surfaceContainerLowest: Int,
  val surfaceContainerLow: Int,
  val surfaceContainerHighest: Int,
  val onSurface: Int,
  val onSurfaceVariant: Int,
  val outlineVariant: Int,
  val error: Int,
  val errorContainer: Int,
  val onErrorContainer: Int,
  val isDark: Boolean,
)

object WidgetPalettes {
  fun resolveIsDark(context: Context, mode: AppearanceMode): Boolean = when (mode) {
    AppearanceMode.DARK -> true
    AppearanceMode.LIGHT -> false
    AppearanceMode.AUTO -> {
      val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
      nightMask == Configuration.UI_MODE_NIGHT_YES
    }
  }

  fun resolve(context: Context, preset: WidgetThemePreset, isDark: Boolean): WidgetPalette {
    if (preset == WidgetThemePreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val scheme = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      return WidgetPalette(
        primary = scheme.primary.toArgb(),
        onPrimary = scheme.onPrimary.toArgb(),
        primaryContainer = scheme.primaryContainer.toArgb(),
        onPrimaryContainer = scheme.onPrimaryContainer.toArgb(),
        secondaryContainer = scheme.secondaryContainer.toArgb(),
        onSecondaryContainer = scheme.onSecondaryContainer.toArgb(),
        tertiary = scheme.tertiary.toArgb(),
        tertiaryContainer = scheme.tertiaryContainer.toArgb(),
        onTertiaryContainer = scheme.onTertiaryContainer.toArgb(),
        surfaceContainerLowest = scheme.surfaceContainerLowest.toArgb(),
        surfaceContainerLow = scheme.surfaceContainerLow.toArgb(),
        surfaceContainerHighest = scheme.surfaceContainerHighest.toArgb(),
        onSurface = scheme.onSurface.toArgb(),
        onSurfaceVariant = scheme.onSurfaceVariant.toArgb(),
        outlineVariant = scheme.outlineVariant.toArgb(),
        error = scheme.error.toArgb(),
        errorContainer = scheme.errorContainer.toArgb(),
        onErrorContainer = scheme.onErrorContainer.toArgb(),
        isDark = isDark,
      )
    }
    return staticPalette(preset, isDark)
  }

  fun staticPalette(preset: WidgetThemePreset, isDark: Boolean): WidgetPalette = when (preset) {
    WidgetThemePreset.DYNAMIC,
    WidgetThemePreset.OBSIDIAN_MINT -> if (isDark) obsidianMintDark else obsidianMintLight
    WidgetThemePreset.SOLAR_AMBER -> if (isDark) solarAmberDark else solarAmberLight
    WidgetThemePreset.NORDIC_FROST -> if (isDark) nordicFrostDark else nordicFrostLight
    WidgetThemePreset.ROSE_QUARTZ -> if (isDark) roseQuartzDark else roseQuartzLight
    WidgetThemePreset.SAGE_MIST -> if (isDark) sageMistDark else sageMistLight
    WidgetThemePreset.COBALT_INDIGO -> if (isDark) cobaltIndigoDark else cobaltIndigoLight
    WidgetThemePreset.MONOCHROME -> if (isDark) monochromeDark else monochromeLight
  }

  private fun hex(value: Long): Int = value.toInt()

  private val obsidianMintDark = WidgetPalette(
    primary = hex(0xFF72E6D5),
    onPrimary = hex(0xFF003731),
    primaryContainer = hex(0xFF0D4F48),
    onPrimaryContainer = hex(0xFF9FF2E4),
    secondaryContainer = hex(0xFF334B47),
    onSecondaryContainer = hex(0xFFCCE8E3),
    tertiary = hex(0xFFFFD28A),
    tertiaryContainer = hex(0xFF5E4200),
    onTertiaryContainer = hex(0xFFFFDEA6),
    surfaceContainerLowest = hex(0xFF060D0C),
    surfaceContainerLow = hex(0xFF131C1A),
    surfaceContainerHighest = hex(0xFF2C3634),
    onSurface = hex(0xFFF2F7F6),
    onSurfaceVariant = hex(0xBDE2EEEB),
    outlineVariant = hex(0x29E2EEEB),
    error = hex(0xFFFFB4AB),
    errorContainer = hex(0xFF93000A),
    onErrorContainer = hex(0xFFFFDAD6),
    isDark = true,
  )

  private val obsidianMintLight = WidgetPalette(
    primary = hex(0xFF006B5E),
    onPrimary = hex(0xFFFFFFFF),
    primaryContainer = hex(0xFFBFF4E9),
    onPrimaryContainer = hex(0xFF00201B),
    secondaryContainer = hex(0xFFD5E6E1),
    onSecondaryContainer = hex(0xFF11201D),
    tertiary = hex(0xFF8C5A00),
    tertiaryContainer = hex(0xFFFFE0A8),
    onTertiaryContainer = hex(0xFF2C1900),
    surfaceContainerLowest = hex(0xFFFFFFFF),
    surfaceContainerLow = hex(0xFFEEF3F0),
    surfaceContainerHighest = hex(0xFFD7E0DC),
    onSurface = hex(0xFF141D1B),
    onSurfaceVariant = hex(0xFF3E4B48),
    outlineVariant = hex(0x2E141D1B),
    error = hex(0xFFBA1A1A),
    errorContainer = hex(0xFFFFDAD6),
    onErrorContainer = hex(0xFF410002),
    isDark = false,
  )

  private val solarAmberDark = WidgetPalette(
    primary = hex(0xFFFFBD59),
    onPrimary = hex(0xFF432900),
    primaryContainer = hex(0xFF603C00),
    onPrimaryContainer = hex(0xFFFFDEA8),
    secondaryContainer = hex(0xFF4E3E30),
    onSecondaryContainer = hex(0xFFF4DFCC),
    tertiary = hex(0xFFFF8F70),
    tertiaryContainer = hex(0xFF6A2413),
    onTertiaryContainer = hex(0xFFFFDBD1),
    surfaceContainerLowest = hex(0xFF100A07),
    surfaceContainerLow = hex(0xFF1C1410),
    surfaceContainerHighest = hex(0xFF362B24),
    onSurface = hex(0xFFFAF1EB),
    onSurfaceVariant = hex(0xC4EEDFD4),
    outlineVariant = hex(0x29F4DFCC),
    error = hex(0xFFFFB4AB),
    errorContainer = hex(0xFF93000A),
    onErrorContainer = hex(0xFFFFDAD6),
    isDark = true,
  )

  private val solarAmberLight = WidgetPalette(
    primary = hex(0xFF9B5B00),
    onPrimary = hex(0xFFFFFFFF),
    primaryContainer = hex(0xFFFFE0B2),
    onPrimaryContainer = hex(0xFF301A00),
    secondaryContainer = hex(0xFFF2E0CE),
    onSecondaryContainer = hex(0xFF281A0E),
    tertiary = hex(0xFF9E3A1F),
    tertiaryContainer = hex(0xFFFFDBD1),
    onTertiaryContainer = hex(0xFF3B0B02),
    surfaceContainerLowest = hex(0xFFFFFFFF),
    surfaceContainerLow = hex(0xFFF8F1EA),
    surfaceContainerHighest = hex(0xFFE7DCD1),
    onSurface = hex(0xFF211812),
    onSurfaceVariant = hex(0xFF534338),
    outlineVariant = hex(0x2E211812),
    error = hex(0xFFBA1A1A),
    errorContainer = hex(0xFFFFDAD6),
    onErrorContainer = hex(0xFF410002),
    isDark = false,
  )

  private val nordicFrostDark = WidgetPalette(
    primary = hex(0xFF82D2FF),
    onPrimary = hex(0xFF00344C),
    primaryContainer = hex(0xFF004C6D),
    onPrimaryContainer = hex(0xFFC6E8FF),
    secondaryContainer = hex(0xFF334957),
    onSecondaryContainer = hex(0xFFCFE4F2),
    tertiary = hex(0xFFFFD89C),
    tertiaryContainer = hex(0xFF5C4212),
    onTertiaryContainer = hex(0xFFFFE4BA),
    surfaceContainerLowest = hex(0xFF070E14),
    surfaceContainerLow = hex(0xFF101922),
    surfaceContainerHighest = hex(0xFF273440),
    onSurface = hex(0xFFF0F6FB),
    onSurfaceVariant = hex(0xC2D5E6F2),
    outlineVariant = hex(0x29D5E6F2),
    error = hex(0xFFFFB4AB),
    errorContainer = hex(0xFF93000A),
    onErrorContainer = hex(0xFFFFDAD6),
    isDark = true,
  )

  private val nordicFrostLight = WidgetPalette(
    primary = hex(0xFF006491),
    onPrimary = hex(0xFFFFFFFF),
    primaryContainer = hex(0xFFCBE7FF),
    onPrimaryContainer = hex(0xFF001E2E),
    secondaryContainer = hex(0xFFD6E4EE),
    onSecondaryContainer = hex(0xFF12202A),
    tertiary = hex(0xFF80560A),
    tertiaryContainer = hex(0xFFFFE3B5),
    onTertiaryContainer = hex(0xFF291800),
    surfaceContainerLowest = hex(0xFFFFFFFF),
    surfaceContainerLow = hex(0xFFEDF3F8),
    surfaceContainerHighest = hex(0xFFD6E0E8),
    onSurface = hex(0xFF131C23),
    onSurfaceVariant = hex(0xFF3F4C57),
    outlineVariant = hex(0x2E131C23),
    error = hex(0xFFBA1A1A),
    errorContainer = hex(0xFFFFDAD6),
    onErrorContainer = hex(0xFF410002),
    isDark = false,
  )

  private val roseQuartzDark = WidgetPalette(
    primary = hex(0xFFFFB0C9),
    onPrimary = hex(0xFF531930),
    primaryContainer = hex(0xFF6F2F47),
    onPrimaryContainer = hex(0xFFFFD9E3),
    secondaryContainer = hex(0xFF4F3B43),
    onSecondaryContainer = hex(0xFFF4D9E2),
    tertiary = hex(0xFFFFCFA3),
    tertiaryContainer = hex(0xFF613B19),
    onTertiaryContainer = hex(0xFFFFE2C9),
    surfaceContainerLowest = hex(0xFF120A0E),
    surfaceContainerLow = hex(0xFF1E1318),
    surfaceContainerHighest = hex(0xFF382930),
    onSurface = hex(0xFFFAF0F4),
    onSurfaceVariant = hex(0xC2F0DAE3),
    outlineVariant = hex(0x29F0DAE3),
    error = hex(0xFFFFB4AB),
    errorContainer = hex(0xFF93000A),
    onErrorContainer = hex(0xFFFFDAD6),
    isDark = true,
  )

  private val roseQuartzLight = WidgetPalette(
    primary = hex(0xFF963B5B),
    onPrimary = hex(0xFFFFFFFF),
    primaryContainer = hex(0xFFFFD9E4),
    onPrimaryContainer = hex(0xFF3B071B),
    secondaryContainer = hex(0xFFF2DBE2),
    onSecondaryContainer = hex(0xFF28171D),
    tertiary = hex(0xFF8B511E),
    tertiaryContainer = hex(0xFFFFDFC4),
    onTertiaryContainer = hex(0xFF301400),
    surfaceContainerLowest = hex(0xFFFFFFFF),
    surfaceContainerLow = hex(0xFFF8EEF2),
    surfaceContainerHighest = hex(0xFFE7D8DE),
    onSurface = hex(0xFF22171B),
    onSurfaceVariant = hex(0xFF544149),
    outlineVariant = hex(0x2E22171B),
    error = hex(0xFFBA1A1A),
    errorContainer = hex(0xFFFFDAD6),
    onErrorContainer = hex(0xFF410002),
    isDark = false,
  )

  private val sageMistDark = WidgetPalette(
    primary = hex(0xFFA6E3A1),
    onPrimary = hex(0xFF133915),
    primaryContainer = hex(0xFF265127),
    onPrimaryContainer = hex(0xFFC8F7C4),
    secondaryContainer = hex(0xFF384B37),
    onSecondaryContainer = hex(0xFFD5E9D3),
    tertiary = hex(0xFFE9DF8A),
    tertiaryContainer = hex(0xFF514B0F),
    onTertiaryContainer = hex(0xFFFBF2AA),
    surfaceContainerLowest = hex(0xFF080E08),
    surfaceContainerLow = hex(0xFF121B12),
    surfaceContainerHighest = hex(0xFF2A362A),
    onSurface = hex(0xFFF1F7F1),
    onSurfaceVariant = hex(0xC2DAE8D9),
    outlineVariant = hex(0x29DAE8D9),
    error = hex(0xFFFFB4AB),
    errorContainer = hex(0xFF93000A),
    onErrorContainer = hex(0xFFFFDAD6),
    isDark = true,
  )

  private val sageMistLight = WidgetPalette(
    primary = hex(0xFF2F6B30),
    onPrimary = hex(0xFFFFFFFF),
    primaryContainer = hex(0xFFC6F4C3),
    onPrimaryContainer = hex(0xFF052107),
    secondaryContainer = hex(0xFFD7E8D5),
    onSecondaryContainer = hex(0xFF132013),
    tertiary = hex(0xFF6B6214),
    tertiaryContainer = hex(0xFFF5EC9D),
    onTertiaryContainer = hex(0xFF221E00),
    surfaceContainerLowest = hex(0xFFFFFFFF),
    surfaceContainerLow = hex(0xFFEEF4EE),
    surfaceContainerHighest = hex(0xFFD8E2D8),
    onSurface = hex(0xFF151D15),
    onSurfaceVariant = hex(0xFF404D40),
    outlineVariant = hex(0x2E151D15),
    error = hex(0xFFBA1A1A),
    errorContainer = hex(0xFFFFDAD6),
    onErrorContainer = hex(0xFF410002),
    isDark = false,
  )

  private val cobaltIndigoDark = WidgetPalette(
    primary = hex(0xFFA0BEFF),
    onPrimary = hex(0xFF0C2B67),
    primaryContainer = hex(0xFF224285),
    onPrimaryContainer = hex(0xFFD4E2FF),
    secondaryContainer = hex(0xFF36415C),
    onSecondaryContainer = hex(0xFFD7E1FA),
    tertiary = hex(0xFFFFE082),
    tertiaryContainer = hex(0xFF5A4500),
    onTertiaryContainer = hex(0xFFFFECB3),
    surfaceContainerLowest = hex(0xFF080B14),
    surfaceContainerLow = hex(0xFF111624),
    surfaceContainerHighest = hex(0xFF283044),
    onSurface = hex(0xFFF1F4FC),
    onSurfaceVariant = hex(0xC2D9E0F2),
    outlineVariant = hex(0x29D9E0F2),
    error = hex(0xFFFFB4AB),
    errorContainer = hex(0xFF93000A),
    onErrorContainer = hex(0xFFFFDAD6),
    isDark = true,
  )

  private val cobaltIndigoLight = WidgetPalette(
    primary = hex(0xFF2D55A8),
    onPrimary = hex(0xFFFFFFFF),
    primaryContainer = hex(0xFFD8E4FF),
    onPrimaryContainer = hex(0xFF001847),
    secondaryContainer = hex(0xFFDCE2F4),
    onSecondaryContainer = hex(0xFF161D2E),
    tertiary = hex(0xFF7D5C00),
    tertiaryContainer = hex(0xFFFFE49E),
    onTertiaryContainer = hex(0xFF281B00),
    surfaceContainerLowest = hex(0xFFFFFFFF),
    surfaceContainerLow = hex(0xFFEEF1F8),
    surfaceContainerHighest = hex(0xFFD8DFEC),
    onSurface = hex(0xFF151924),
    onSurfaceVariant = hex(0xFF42485A),
    outlineVariant = hex(0x2E151924),
    error = hex(0xFFBA1A1A),
    errorContainer = hex(0xFFFFDAD6),
    onErrorContainer = hex(0xFF410002),
    isDark = false,
  )

  private val monochromeDark = WidgetPalette(
    primary = hex(0xFFF4F6F8),
    onPrimary = hex(0xFF181A1D),
    primaryContainer = hex(0xFF34383E),
    onPrimaryContainer = hex(0xFFF2F4F7),
    secondaryContainer = hex(0xFF2A2D32),
    onSecondaryContainer = hex(0xFFE2E5EA),
    tertiary = hex(0xFFC8CDD4),
    tertiaryContainer = hex(0xFF393D44),
    onTertiaryContainer = hex(0xFFEBEEF2),
    surfaceContainerLowest = hex(0xFF0A0B0D),
    surfaceContainerLow = hex(0xFF141619),
    surfaceContainerHighest = hex(0xFF2E3238),
    onSurface = hex(0xFFF7F8FA),
    onSurfaceVariant = hex(0xC2D8DCE2),
    outlineVariant = hex(0x2EFFFFFF),
    error = hex(0xFFFFB4AB),
    errorContainer = hex(0xFF93000A),
    onErrorContainer = hex(0xFFFFDAD6),
    isDark = true,
  )

  private val monochromeLight = WidgetPalette(
    primary = hex(0xFF1B1D21),
    onPrimary = hex(0xFFFFFFFF),
    primaryContainer = hex(0xFFDDE0E5),
    onPrimaryContainer = hex(0xFF121417),
    secondaryContainer = hex(0xFFE4E6EA),
    onSecondaryContainer = hex(0xFF1D2024),
    tertiary = hex(0xFF4A4F57),
    tertiaryContainer = hex(0xFFDCE0E6),
    onTertiaryContainer = hex(0xFF1B1E22),
    surfaceContainerLowest = hex(0xFFFFFFFF),
    surfaceContainerLow = hex(0xFFF1F2F4),
    surfaceContainerHighest = hex(0xFFDADDE2),
    onSurface = hex(0xFF14161A),
    onSurfaceVariant = hex(0xFF454A52),
    outlineVariant = hex(0x2E14161A),
    error = hex(0xFFBA1A1A),
    errorContainer = hex(0xFFFFDAD6),
    onErrorContainer = hex(0xFF410002),
    isDark = false,
  )
}

fun Int.withAlphaFactor(factor: Float): Int {
  val baseAlpha = Color.alpha(this)
  val nextAlpha = (baseAlpha * factor.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
  return Color.argb(nextAlpha, Color.red(this), Color.green(this), Color.blue(this))
}

fun Int.withAlphaFraction(fraction: Float): Int {
  val nextAlpha = (255f * fraction.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
  return Color.argb(nextAlpha, Color.red(this), Color.green(this), Color.blue(this))
}

fun blendArgb(from: Int, to: Int, ratio: Float): Int {
  val t = ratio.coerceIn(0f, 1f)
  val inv = 1f - t
  val a = (Color.alpha(from) * inv + Color.alpha(to) * t).toInt().coerceIn(0, 255)
  val r = (Color.red(from) * inv + Color.red(to) * t).toInt().coerceIn(0, 255)
  val g = (Color.green(from) * inv + Color.green(to) * t).toInt().coerceIn(0, 255)
  val b = (Color.blue(from) * inv + Color.blue(to) * t).toInt().coerceIn(0, 255)
  return Color.argb(a, r, g, b)
}
