package bakami.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/** The dark scheme follows the Figma design; the light one is derived from it with the same rose and warm greys. */
object BakamiColorScheme {

    private val dark = darkColorScheme(
        primary = Color(0xFFFF4571),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF461921),
        onPrimaryContainer = Color(0xFFFFD9DF),
        inversePrimary = Color(0xFFC8144A),
        secondary = Color(0xFFFF4571), // Unread badge
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF461921),
        onSecondaryContainer = Color(0xFFFFD9DF),
        tertiary = Color(0xFF61DF84), // Downloaded badge
        onTertiary = Color(0xFF060606),
        tertiaryContainer = Color(0xFF16391F),
        onTertiaryContainer = Color(0xFFB4F5C4),
        background = Color(0xFF060606),
        onBackground = Color(0xFFFAF7F7),
        surface = Color(0xFF060606),
        onSurface = Color(0xFFFAF7F7),
        surfaceVariant = Color(0xFF232020),
        onSurfaceVariant = Color(0xFFB2ACAD),
        surfaceTint = Color(0xFFFF4571),
        inverseSurface = Color(0xFFFAF7F7),
        inverseOnSurface = Color(0xFF1B1919),
        error = Color(0xFFFF676F),
        onError = Color(0xFF060606),
        errorContainer = Color(0xFF5C1418),
        onErrorContainer = Color(0xFFFFDAD8),
        outline = Color(0xFF7D7576),
        outlineVariant = Color(0xFF2D2929),
        surfaceBright = Color(0xFF2D2929),
        surfaceDim = Color(0xFF060606),
        surfaceContainerLowest = Color(0xFF0E0D0D),
        surfaceContainerLow = Color(0xFF141212),
        surfaceContainer = Color(0xFF1B1919),
        surfaceContainerHigh = Color(0xFF232020),
        surfaceContainerHighest = Color(0xFF2D2929),
    )

    private val light = lightColorScheme(
        primary = Color(0xFFD41D53),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFD9DF),
        onPrimaryContainer = Color(0xFF3F0016),
        inversePrimary = Color(0xFFFF4571),
        secondary = Color(0xFFD41D53), // Unread badge
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFD9DF),
        onSecondaryContainer = Color(0xFF3F0016),
        tertiary = Color(0xFF1E8341), // Downloaded badge
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFB4F5C4),
        onTertiaryContainer = Color(0xFF00210B),
        background = Color(0xFFFBF8F8),
        onBackground = Color(0xFF1B1919),
        surface = Color(0xFFFBF8F8),
        onSurface = Color(0xFF1B1919),
        surfaceVariant = Color(0xFFEAE4E4),
        onSurfaceVariant = Color(0xFF5E5758),
        surfaceTint = Color(0xFFD41D53),
        inverseSurface = Color(0xFF2D2929),
        inverseOnSurface = Color(0xFFFAF7F7),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = Color(0xFF8A8283),
        outlineVariant = Color(0xFFE0D9D9),
        surfaceBright = Color(0xFFFBF8F8),
        surfaceDim = Color(0xFFDCD7D7),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF6F2F2),
        surfaceContainer = Color(0xFFF1ECEC),
        surfaceContainerHigh = Color(0xFFEAE4E4),
        surfaceContainerHighest = Color(0xFFE3DDDD),
    )

    fun get(isDark: Boolean, isAmoled: Boolean): ColorScheme = when {
        !isDark -> light
        isAmoled -> dark.copy(background = Color.Black, surface = Color.Black, surfaceDim = Color.Black)
        else -> dark
    }
}
