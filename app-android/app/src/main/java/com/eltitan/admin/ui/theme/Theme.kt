package com.eltitan.admin.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import android.app.Activity
import androidx.core.view.WindowCompat

private val DarkColorScheme =
  darkColorScheme(
    primary = PrimaryCoral,
    secondary = AccentGold,
    tertiary = AccentViolet,
    background = InkBlack,
    surface = Color(0xFF121F3D),
    onPrimary = Color.White,
    onSecondary = InkBlack,
    onTertiary = Color.White,
    onBackground = Color(0xFFF6F8FC),
    onSurface = Color(0xFFF6F8FC),
    surfaceVariant = Color(0xFF1C2D52),
    onSurfaceVariant = Color(0xFFDCE5F4),
    outline = Color(0xFF334155)
  )

private val LightColorScheme =
  lightColorScheme(
    primary = PrimaryCoral,
    secondary = AccentGold,
    tertiary = AccentViolet,
    background = IvoryBackground,
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = InkBlack,
    onTertiary = Color.White,
    onBackground = InkBlack,
    onSurface = InkBlack,
    surfaceVariant = CreamFieldBg,
    onSurfaceVariant = SoftInk,
    outline = LineDivider
  )

@Composable
fun ElTitanTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Colores dinámicos apagados: la identidad coral/dorado/violeta de El Titán siempre se ve.
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
      }
    }
  }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
