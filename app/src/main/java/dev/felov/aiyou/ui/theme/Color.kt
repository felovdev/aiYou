package dev.felov.aiyou.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.felov.aiyou.domain.model.ThemePalette
import kotlin.math.abs

/**
 * Пользовательские палитры Material You. Каждая палитра строится из seed-цвета:
 * светлая и тёмная схемы сохраняют тональную логику M3 (primary, containers,
 * поверхности, error) и автоматически подбирают контрастный on-цвет.
 */
fun seedColor(palette: ThemePalette): Color = when (palette) {
    ThemePalette.INDIGO -> Color(0xFF4F5BD5)
    ThemePalette.BLUE -> Color(0xFF1565C0)
    ThemePalette.TEAL -> Color(0xFF00796B)
    ThemePalette.GREEN -> Color(0xFF2E7D32)
    ThemePalette.ORANGE -> Color(0xFFE65100)
    ThemePalette.ROSE -> Color(0xFFC2185B)
    ThemePalette.VIOLET -> Color(0xFF7B1FA2)
    ThemePalette.GRAPHITE -> Color(0xFF546E7A)
}

fun aiYouColorScheme(palette: ThemePalette, darkTheme: Boolean): ColorScheme {
    val seed = seedColor(palette)
    return if (darkTheme) darkSchemeFromSeed(seed) else lightSchemeFromSeed(seed)
}

private fun lightSchemeFromSeed(seed: Color): ColorScheme {
    val (hue, saturation, _) = seed.toHsl()
    val primary = hsl(hue, clamp(saturation * 0.9f, 0.32f, 0.82f), 0.40f)
    val primaryContainer = hsl(hue, clamp(saturation * 0.85f, 0.25f, 0.75f), 0.88f)
    val onPrimaryContainer = hsl(hue, clamp(saturation * 0.8f, 0.25f, 0.68f), 0.16f)
    val secondary = hsl(hue, clamp(saturation * 0.28f, 0.08f, 0.35f), 0.42f)
    val secondaryContainer = hsl(hue, clamp(saturation * 0.28f, 0.08f, 0.38f), 0.90f)
    val onSecondaryContainer = hsl(hue, clamp(saturation * 0.35f, 0.08f, 0.4f), 0.18f)
    val tertiaryHue = hue + 55f
    val tertiary = hsl(tertiaryHue, clamp(saturation * 0.55f, 0.2f, 0.65f), 0.42f)
    val tertiaryContainer = hsl(tertiaryHue, clamp(saturation * 0.5f, 0.18f, 0.6f), 0.89f)
    val onTertiaryContainer = hsl(tertiaryHue, clamp(saturation * 0.45f, 0.15f, 0.5f), 0.18f)
    val background = hsl(hue, clamp(saturation * 0.2f, 0.04f, 0.28f), 0.985f)
    val onBackground = hsl(hue, clamp(saturation * 0.2f, 0.06f, 0.28f), 0.12f)
    val surfaceVariant = hsl(hue, clamp(saturation * 0.2f, 0.06f, 0.28f), 0.90f)
    val onSurfaceVariant = hsl(hue, clamp(saturation * 0.18f, 0.05f, 0.28f), 0.32f)
    val inverseSurface = hsl(hue, clamp(saturation * 0.2f, 0.05f, 0.25f), 0.20f)
    val inverseOnSurface = hsl(hue, clamp(saturation * 0.2f, 0.05f, 0.25f), 0.94f)
    val inversePrimary = hsl(hue, clamp(saturation * 0.8f, 0.3f, 0.75f), 0.76f)
    val outline = hsl(hue, clamp(saturation * 0.18f, 0.05f, 0.25f), 0.48f)
    val outlineVariant = hsl(hue, clamp(saturation * 0.18f, 0.05f, 0.25f), 0.80f)
    val neutral = clamp(saturation * 0.2f, 0.04f, 0.28f)

    return lightColorScheme(
        primary = primary,
        onPrimary = contrastOn(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = contrastOn(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = contrastOn(tertiary),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = background,
        onSurface = onBackground,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = Color.Black,
        surfaceBright = hsl(hue, neutral, 0.985f),
        surfaceDim = hsl(hue, neutral, 0.86f),
        surfaceContainerLowest = hsl(hue, clamp(saturation * 0.15f, 0.03f, 0.25f), 0.995f),
        surfaceContainerLow = hsl(hue, neutral, 0.965f),
        surfaceContainer = hsl(hue, neutral, 0.94f),
        surfaceContainerHigh = hsl(hue, neutral, 0.915f),
        surfaceContainerHighest = hsl(hue, neutral, 0.89f),
    )
}

private fun darkSchemeFromSeed(seed: Color): ColorScheme {
    val (hue, saturation, _) = seed.toHsl()
    val primary = hsl(hue, clamp(saturation * 0.85f, 0.32f, 0.80f), 0.78f)
    val onPrimary = hsl(hue, clamp(saturation * 0.8f, 0.32f, 0.75f), 0.16f)
    val primaryContainer = hsl(hue, clamp(saturation * 0.75f, 0.28f, 0.70f), 0.30f)
    val onPrimaryContainer = hsl(hue, clamp(saturation * 0.55f, 0.22f, 0.65f), 0.90f)
    val inversePrimary = hsl(hue, clamp(saturation * 0.8f, 0.3f, 0.8f), 0.42f)
    val secondary = hsl(hue, clamp(saturation * 0.25f, 0.08f, 0.35f), 0.78f)
    val onSecondary = hsl(hue, clamp(saturation * 0.25f, 0.08f, 0.35f), 0.18f)
    val secondaryContainer = hsl(hue, clamp(saturation * 0.28f, 0.08f, 0.4f), 0.30f)
    val onSecondaryContainer = hsl(hue, clamp(saturation * 0.28f, 0.08f, 0.4f), 0.90f)
    val tertiaryHue = hue + 55f
    val tertiary = hsl(tertiaryHue, clamp(saturation * 0.5f, 0.2f, 0.65f), 0.78f)
    val onTertiary = hsl(tertiaryHue, clamp(saturation * 0.45f, 0.15f, 0.55f), 0.18f)
    val tertiaryContainer = hsl(tertiaryHue, clamp(saturation * 0.45f, 0.15f, 0.55f), 0.30f)
    val onTertiaryContainer = hsl(tertiaryHue, clamp(saturation * 0.35f, 0.12f, 0.5f), 0.90f)
    val background = hsl(hue, clamp(saturation * 0.2f, 0.04f, 0.28f), 0.075f)
    val onBackground = hsl(hue, clamp(saturation * 0.15f, 0.05f, 0.28f), 0.92f)
    val surfaceVariant = hsl(hue, clamp(saturation * 0.18f, 0.05f, 0.28f), 0.28f)
    val onSurfaceVariant = hsl(hue, clamp(saturation * 0.15f, 0.05f, 0.28f), 0.78f)
    val inverseSurface = hsl(hue, clamp(saturation * 0.15f, 0.04f, 0.28f), 0.90f)
    val inverseOnSurface = hsl(hue, clamp(saturation * 0.2f, 0.05f, 0.28f), 0.18f)
    val outline = hsl(hue, clamp(saturation * 0.15f, 0.05f, 0.28f), 0.58f)
    val outlineVariant = hsl(hue, clamp(saturation * 0.15f, 0.05f, 0.28f), 0.30f)
    val neutral = clamp(saturation * 0.2f, 0.04f, 0.28f)

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = background,
        onSurface = onBackground,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = Color.Black,
        surfaceBright = hsl(hue, neutral, 0.30f),
        surfaceDim = hsl(hue, neutral, 0.075f),
        surfaceContainerLowest = hsl(hue, clamp(saturation * 0.2f, 0.04f, 0.28f), 0.05f),
        surfaceContainerLow = hsl(hue, neutral, 0.105f),
        surfaceContainer = hsl(hue, neutral, 0.13f),
        surfaceContainerHigh = hsl(hue, neutral, 0.17f),
        surfaceContainerHighest = hsl(hue, neutral, 0.21f),
    )
}

private fun contrastOn(background: Color): Color =
    if (background.luminance() > 0.42f) Color(0xFF1B1B21) else Color.White

private fun clamp(value: Float, minimum: Float, maximum: Float): Float =
    value.coerceIn(minimum, maximum)

private data class Hsl(
    val hue: Float,
    val saturation: Float,
    val lightness: Float,
)

private fun Color.toHsl(): Hsl {
    val r = red
    val g = green
    val b = blue
    val maximum = maxOf(r, g, b)
    val minimum = minOf(r, g, b)
    val delta = maximum - minimum
    val lightness = (maximum + minimum) / 2f
    if (delta == 0f) return Hsl(0f, 0f, lightness)

    val saturation = delta / (1f - abs(2f * lightness - 1f))
    val hue = when (maximum) {
        r -> ((g - b) / delta + if (g < b) 6f else 0f)
        g -> ((b - r) / delta + 2f)
        else -> ((r - g) / delta + 4f)
    } * 60f
    return Hsl(hue, saturation, lightness)
}

private fun hsl(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val chroma = (1f - abs(2f * l - 1f)) * s
    val hp = h / 60f
    val x = chroma * (1f - abs(hp % 2f - 1f))
    val (r1, g1, b1) = when (hp.toInt()) {
        0 -> Triple(chroma, x, 0f)
        1 -> Triple(x, chroma, 0f)
        2 -> Triple(0f, chroma, x)
        3 -> Triple(0f, x, chroma)
        4 -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    val m = l - chroma / 2f
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
    )
}
