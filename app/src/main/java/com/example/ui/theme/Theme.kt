package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.model.WidgetThemePreset
import com.example.widget.WidgetPalettes

private val DefaultDarkScheme = darkColorScheme(
  primary = MintPrimaryDark,
  onPrimary = MintOnPrimaryDark,
  primaryContainer = MintPrimaryContainerDark,
  onPrimaryContainer = MintOnPrimaryContainerDark,
  secondary = MintSecondaryDark,
  onSecondary = MintOnSecondaryDark,
  secondaryContainer = MintSecondaryContainerDark,
  onSecondaryContainer = MintOnSecondaryContainerDark,
  tertiary = MintTertiaryDark,
  onTertiary = MintOnTertiaryDark,
  tertiaryContainer = MintTertiaryContainerDark,
  onTertiaryContainer = MintOnTertiaryContainerDark,
  background = ObsidianBgDark,
  onBackground = ObsidianOnSurfaceDark,
  surface = ObsidianSurfaceDark,
  onSurface = ObsidianOnSurfaceDark,
  surfaceVariant = ObsidianSurfaceHighDark,
  onSurfaceVariant = ObsidianOnSurfaceVariantDark,
  surfaceContainerLowest = Color(0xFF060C0B),
  surfaceContainerLow = ObsidianSurfaceLowDark,
  surfaceContainer = ObsidianSurfaceContainerDark,
  surfaceContainerHigh = ObsidianSurfaceHighDark,
  surfaceContainerHighest = ObsidianSurfaceHighestDark,
  outline = ObsidianOutlineDark,
  outlineVariant = ObsidianOutlineVariantDark,
)

private val DefaultLightScheme = lightColorScheme(
  primary = MintPrimaryLight,
  onPrimary = MintOnPrimaryLight,
  primaryContainer = MintPrimaryContainerLight,
  onPrimaryContainer = MintOnPrimaryContainerLight,
  secondary = MintSecondaryLight,
  onSecondary = MintOnSecondaryLight,
  secondaryContainer = MintSecondaryContainerLight,
  onSecondaryContainer = MintOnSecondaryContainerLight,
  tertiary = MintTertiaryLight,
  onTertiary = MintOnTertiaryLight,
  tertiaryContainer = MintTertiaryContainerLight,
  onTertiaryContainer = MintOnTertiaryContainerLight,
  background = SoftBgLight,
  onBackground = SoftOnSurfaceLight,
  surface = SoftSurfaceLight,
  onSurface = SoftOnSurfaceLight,
  surfaceVariant = SoftSurfaceHighLight,
  onSurfaceVariant = SoftOnSurfaceVariantLight,
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = SoftSurfaceLowLight,
  surfaceContainer = SoftSurfaceContainerLight,
  surfaceContainerHigh = SoftSurfaceHighLight,
  surfaceContainerHighest = SoftSurfaceHighestLight,
  outline = SoftOutlineLight,
  outlineVariant = SoftOutlineVariantLight,
)

@Composable
fun SolsticeTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  preset: WidgetThemePreset = WidgetThemePreset.OBSIDIAN_MINT,
  content: @Composable () -> Unit,
) {
  val context = LocalContext.current
  val colorScheme: ColorScheme = when {
    preset == WidgetThemePreset.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    }
    preset == WidgetThemePreset.OBSIDIAN_MINT || preset == WidgetThemePreset.DYNAMIC -> {
      if (darkTheme) DefaultDarkScheme else DefaultLightScheme
    }
    else -> {
      val p = WidgetPalettes.staticPalette(preset, darkTheme)
      val base = if (darkTheme) DefaultDarkScheme else DefaultLightScheme
      base.copy(
        primary = Color(p.primary),
        onPrimary = Color(p.onPrimary),
        primaryContainer = Color(p.primaryContainer),
        onPrimaryContainer = Color(p.onPrimaryContainer),
        secondaryContainer = Color(p.secondaryContainer),
        onSecondaryContainer = Color(p.onSecondaryContainer),
        tertiary = Color(p.tertiary),
        tertiaryContainer = Color(p.tertiaryContainer),
        onTertiaryContainer = Color(p.onTertiaryContainer),
        background = Color(p.surfaceContainerLowest),
        surface = Color(p.surfaceContainerLowest),
        surfaceContainerLowest = Color(p.surfaceContainerLowest),
        surfaceContainerLow = Color(p.surfaceContainerLow),
        surfaceContainer = Color(p.surfaceContainerLow),
        surfaceContainerHigh = Color(p.surfaceContainerHighest),
        surfaceContainerHighest = Color(p.surfaceContainerHighest),
        onSurface = Color(p.onSurface),
        onBackground = Color(p.onSurface),
        onSurfaceVariant = Color(p.onSurfaceVariant),
        outlineVariant = Color(p.outlineVariant),
      )
    }
  }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = SolsticeTypography,
    content = content,
  )
}
