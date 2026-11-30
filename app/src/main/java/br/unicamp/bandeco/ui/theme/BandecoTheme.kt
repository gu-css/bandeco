package br.unicamp.bandeco.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalBandecoDarkTheme = staticCompositionLocalOf { false }

val BandecoLightColorScheme: ColorScheme = lightColorScheme(
    primary = Vermelho,
    onPrimary = Color.White,
    primaryContainer = VermelhoSuave,
    onPrimaryContainer = Color(0xFF4A0D00),
    secondary = Color(0xFF77544B),
    onSecondary = Color.White,
    secondaryContainer = VermelhoSuave,
    onSecondaryContainer = Color(0xFF2C1510),
    tertiary = Oliva,
    onTertiary = Color.White,
    tertiaryContainer = OlivaSuave,
    onTertiaryContainer = Color(0xFF102000),
    background = Creme,
    onBackground = Carvao,
    surface = Creme,
    onSurface = Carvao,
    surfaceVariant = Color(0xFFE7E0CF),
    onSurfaceVariant = Color(0xFF494537),
    outline = Color(0xFF7C7668),
    outlineVariant = Color(0xFFC9C3B4),
    surfaceContainerLow = Color(0xFFF0EDE0),
    surfaceContainer = Color(0xFFEAE6D9),
    surfaceContainerHigh = Color(0xFFE4E0D3),
    surfaceContainerHighest = Color(0xFFDEDBCF),
    surfaceDim = Color(0xFFE5E1D3),
    surfaceBright = Color(0xFFFDFBF1),
    surfaceTint = Vermelho,
    inverseSurface = Color(0xFF2B2F28),
    inverseOnSurface = Color(0xFFF2EFE3),
    inversePrimary = VermelhoClaro,
    scrim = Color.Black,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

val BandecoDarkColorScheme: ColorScheme = darkColorScheme(
    primary = VermelhoClaro,
    onPrimary = Color(0xFF690300),
    primaryContainer = VermelhoEscuro,
    onPrimaryContainer = VermelhoSuave,
    secondary = Color(0xFFE7BEB2),
    onSecondary = Color(0xFF44291F),
    secondaryContainer = VermelhoEscuro,
    onSecondaryContainer = VermelhoSuave,
    tertiary = OlivaClaro,
    onTertiary = Color(0xFF223900),
    tertiaryContainer = OlivaEscuro,
    onTertiaryContainer = Color(0xFFC5ECA2),
    background = Carvao,
    onBackground = Creme,
    surface = Carvao,
    onSurface = Creme,
    surfaceVariant = Color(0xFF4A4D45),
    onSurfaceVariant = Color(0xFFCFC9BB),
    outline = Color(0xFF98938A),
    outlineVariant = Color(0xFF4A4D45),
    surfaceContainerLow = Color(0xFF2C302A),
    surfaceContainer = Color(0xFF31352E),
    surfaceContainerHigh = Color(0xFF3B3F39),
    surfaceContainerHighest = Color(0xFF464A43),
    surfaceDim = Color(0xFF1D201B),
    surfaceBright = Color(0xFF40453E),
    surfaceTint = VermelhoClaro,
    inverseSurface = Color(0xFFF1EFE2),
    inverseOnSurface = Color(0xFF2B2F28),
    inversePrimary = Vermelho,
    scrim = Color.Black,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun BandecoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    usarCoresDoSistema: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        usarCoresDoSistema && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> BandecoDarkColorScheme
        else -> BandecoLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalBandecoDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BandecoTypography,
            shapes = BandecoShapes,
            content = content,
        )
    }
}
