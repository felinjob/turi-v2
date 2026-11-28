package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TuriDarkColorScheme = darkColorScheme(
    primary = CyanBio,
    onPrimary = AbyssBlack,
    primaryContainer = PanelConcrete,
    onPrimaryContainer = CyanBio,
    secondary = IndigoSynapse,
    onSecondary = AbyssBlack,
    secondaryContainer = PanelConcrete,
    onSecondaryContainer = IndigoSynapse,
    tertiary = AmberAtp,
    onTertiary = AbyssBlack,
    background = AbyssBlack,
    onBackground = TextPrimaryRaw,
    surface = SubstrateDark,
    onSurface = TextPrimaryRaw,
    surfaceVariant = PanelConcrete,
    onSurfaceVariant = TextMutedRaw,
    outline = BorderRaw,
    error = NeonFailure,
    onError = AbyssBlack
)

@Composable
fun TuriTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TuriDarkColorScheme,
        typography = TuriTypography,
        content = content
    )
}
