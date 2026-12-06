package com.snerksss.kochbuch.ui.theme

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalIsDarkTheme = staticCompositionLocalOf { false }

data class BadgeColors(
    val container: Color,
    val content: Color
)

@Composable
fun successBadgeColors(): BadgeColors = if (LocalIsDarkTheme.current) {
    BadgeColors(container = Emerald950, content = Emerald400)
} else {
    BadgeColors(container = Emerald100, content = Emerald800)
}

@Composable
fun warningBadgeColors(): BadgeColors = if (LocalIsDarkTheme.current) {
    BadgeColors(container = Amber950, content = Amber400)
} else {
    BadgeColors(container = Amber100, content = Amber800)
}

@Composable
fun dangerBadgeColors(): BadgeColors = if (LocalIsDarkTheme.current) {
    BadgeColors(container = Rose950, content = Rose400)
} else {
    BadgeColors(container = Rose100, content = Rose800)
}

@Composable
fun neutralBadgeColors(): BadgeColors = BadgeColors(
    container = MaterialTheme.colorScheme.surfaceVariant,
    content = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun difficultyBadgeColors(difficulty: String): BadgeColors = when (difficulty) {
    "easy" -> successBadgeColors()
    "hard" -> dangerBadgeColors()
    else -> warningBadgeColors()
}

private val DarkColorScheme = darkColorScheme(
    primary = OrangeDark,
    onPrimary = Stone950,
    primaryContainer = Color(0xFF7C2D12),
    onPrimaryContainer = Color(0xFFFED7AA),
    secondary = Amber400,
    onSecondary = Stone950,
    secondaryContainer = Stone800,
    onSecondaryContainer = Stone200,
    tertiary = Emerald400,
    onTertiary = Stone950,
    tertiaryContainer = Emerald950,
    onTertiaryContainer = Emerald100,
    background = Stone950,
    onBackground = Stone100,
    surface = Stone900,
    onSurface = Stone100,
    surfaceVariant = Stone800,
    onSurfaceVariant = Stone400,
    surfaceContainerLowest = Stone950,
    surfaceContainerLow = Stone900,
    surfaceContainer = Stone900,
    surfaceContainerHigh = Stone850,
    surfaceContainerHighest = Stone900,
    outline = Stone400,
    outlineVariant = Stone700,
    error = Rose400,
    onError = Stone950,
    errorContainer = Rose950,
    onErrorContainer = Rose100
)

private val LightColorScheme = lightColorScheme(
    primary = OrangePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = Color(0xFF9A3412),
    secondary = AmberAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = Emerald600,
    onTertiary = Color.White,
    tertiaryContainer = Emerald100,
    onTertiaryContainer = Emerald800,
    background = Stone100,
    onBackground = Stone900,
    surface = Color.White,
    onSurface = Stone900,
    surfaceVariant = Stone100,
    onSurfaceVariant = Stone600,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Stone50,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color.White,
    outline = Stone500,
    outlineVariant = Stone300,
    error = Rose600,
    onError = Color.White,
    errorContainer = Rose100,
    onErrorContainer = Rose800
)

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

@Composable
fun KochbuchTheme(
    darkModePref: String = "system",
    forceLightSystemBarIcons: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (darkModePref) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val useDarkSystemBarIcons = !darkTheme && !forceLightSystemBarIcons
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(useDarkSystemBarIcons) {
            val activity = view.context.findComponentActivity()
            if (activity != null) {
                val barStyle = if (useDarkSystemBarIcons) {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                } else {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                }
                activity.enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
                val insetsController = WindowCompat.getInsetsController(activity.window, view)
                insetsController.isAppearanceLightStatusBars = useDarkSystemBarIcons
                insetsController.isAppearanceLightNavigationBars = useDarkSystemBarIcons
            }
            onDispose {}
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
