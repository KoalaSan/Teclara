package net.matasar.keyboard.ui.theme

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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import net.matasar.keyboard.settings.AccentColour

/**
 * The colour roles the keyboard draws with, derived from the Material 3 scheme so that dynamic
 * colour (Android 12+) and the fixed fallback palette both flow through the same names.
 */
@Immutable
data class KeyboardColors(
    /** Keyboard background behind the keys. */
    val background: Color,
    /** The toolbar's band; the background itself, except where a theme sets the toolbar apart. */
    val toolbar: Color,
    /** Letter keys. */
    val key: Color,
    val onKey: Color,
    /** Function keys: shift, backspace, ?123, comma, period, the developer strip. */
    val functionKey: Color,
    val onFunctionKey: Color,
    /** Pressed tint for any key. */
    val pressedKey: Color,
    /** The Enter key. */
    val action: Color,
    val onAction: Color,
    /** A modifier armed for one key. */
    val armed: Color,
    val onArmed: Color,
    val armedRing: Color,
    /** A locked modifier. */
    val locked: Color,
    val onLocked: Color,
    /** Press preview and accent popups. */
    val popup: Color,
    val onPopup: Color,
    /** Toolbar icons and chips. */
    val icon: Color,
    val chip: Color,
    val onChip: Color,
    /** Secondary labels: space-bar language, the shifted symbol on a key, the language sheet. */
    val subtle: Color,
    /**
     * A key's Fn legend while Fn is idle. Every key on the 60% board carries one, and at full
     * strength thirty of them read as loudly as the glyphs do; recessed, they are there to be
     * looked up rather than read. A key Fn has taken is filled [armed] and its legend drawn [onArmed].
     */
    val legend: Color,
    /** The one-pixel shadow under keys. */
    val keyShadow: Color,
)

val LocalKeyboardColors = staticCompositionLocalOf<KeyboardColors> {
    error("KeyboardColors are only available inside KeyboardTheme")
}

/** Shared Android suite semantic colors, fixed by default on every API level. */
internal val SuiteLight = lightColorScheme(
    primary = Color(0xFF2E7D5B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA5F0C9),
    onPrimaryContainer = Color(0xFF103D2A),
    inversePrimary = Color(0xFF8AD8B0),
    secondary = Color(0xFF7950C4),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEADDFF),
    onSecondaryContainer = Color(0xFF38206E),
    tertiary = Color(0xFF50665D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD3EBDD),
    onTertiaryContainer = Color(0xFF19362B),
    background = Color(0xFFF7F9F6),
    onBackground = Color(0xFF19211C),
    surface = Color(0xFFF7F9F6),
    onSurface = Color(0xFF19211C),
    surfaceVariant = Color(0xFFDEE8E0),
    onSurfaceVariant = Color(0xFF404A43),
    surfaceTint = Color(0xFF2E7D5B),
    inverseSurface = Color(0xFF2C352E),
    inverseOnSurface = Color(0xFFEBF3EC),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    outline = Color(0xFF6E7970),
    outlineVariant = Color(0xFFBFCBC0),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFF7F9F6),
    surfaceDim = Color(0xFFD8DFD8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F5F0),
    surfaceContainer = Color(0xFFEAF0EA),
    surfaceContainerHigh = Color(0xFFE4EBE4),
    surfaceContainerHighest = Color(0xFFDCE5DD),
)

internal val SuiteDark = darkColorScheme(
    primary = Color(0xFF8AD8B0),
    onPrimary = Color(0xFF113B28),
    primaryContainer = Color(0xFF20573E),
    onPrimaryContainer = Color(0xFFA5F0C9),
    inversePrimary = Color(0xFF2E7D5B),
    secondary = Color(0xFFD8C2FF),
    onSecondary = Color(0xFF3C2373),
    secondaryContainer = Color(0xFF563995),
    onSecondaryContainer = Color(0xFFF0E4FF),
    tertiary = Color(0xFFB4D3C3),
    onTertiary = Color(0xFF23392F),
    tertiaryContainer = Color(0xFF354F44),
    onTertiaryContainer = Color(0xFFD3EBDD),
    background = Color(0xFF101510),
    onBackground = Color(0xFFE1E9E1),
    surface = Color(0xFF101510),
    onSurface = Color(0xFFE1E9E1),
    surfaceVariant = Color(0xFF404A43),
    onSurfaceVariant = Color(0xFFC2CDC3),
    surfaceTint = Color(0xFF8AD8B0),
    inverseSurface = Color(0xFFE1E9E1),
    inverseOnSurface = Color(0xFF2C352E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8A988C),
    outlineVariant = Color(0xFF404A43),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF343E36),
    surfaceDim = Color(0xFF101510),
    surfaceContainerLowest = Color(0xFF0B100C),
    surfaceContainerLow = Color(0xFF171E18),
    surfaceContainer = Color(0xFF1D251E),
    surfaceContainerHigh = Color(0xFF263027),
    surfaceContainerHighest = Color(0xFF303B31),
)

internal fun ColorScheme.amoledSurfaces() = copy(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0B0B0B),
    surfaceContainer = Color(0xFF111111),
    surfaceContainerHigh = Color(0xFF191919),
    surfaceContainerHighest = Color(0xFF222222),
    surfaceBright = Color(0xFF222222),
)

internal fun ColorScheme.toKeyboardColors(dark: Boolean): KeyboardColors = KeyboardColors(
    background = surfaceContainer,
    toolbar = surfaceContainer,
    key = surfaceBright,
    onKey = onSurface,
    functionKey = surfaceContainerHigh,
    onFunctionKey = onSurfaceVariant,
    pressedKey = surfaceContainerHighest,
    action = primary,
    onAction = onPrimary,
    armed = primaryContainer,
    onArmed = onPrimaryContainer,
    armedRing = primary,
    locked = primary,
    onLocked = onPrimary,
    popup = if (dark) surfaceContainerHighest else surfaceBright,
    onPopup = onSurface,
    icon = onSurfaceVariant,
    chip = secondaryContainer,
    onChip = onSecondaryContainer,
    subtle = onSurfaceVariant,
    legend = onSurfaceVariant.copy(alpha = 0.55f),
    keyShadow = if (dark) Color(0x80000000) else Color(0x29000000),
)

/**
 * The dark theme's neutrals, stepped up from the system's own dark [surface] — the colour behind
 * every app — by laying its text colour over it at fixed strengths. The dynamic scheme's container
 * roles are not used here: One UI fills them out of Material's order (its board came out lighter
 * than both its keys and the system's background), so only the surface and its text colour are
 * trusted, and the steps between board, function keys, letter keys and a press are our own.
 */
internal fun KeyboardColors.darkSurfaces(surface: Color, onSurface: Color): KeyboardColors {
    fun step(strength: Float) = onSurface.copy(alpha = strength).compositeOver(surface)
    return copy(
        background = surface,
        toolbar = surface,
        functionKey = step(DarkSteps.FUNCTION_KEY),
        key = step(DarkSteps.LETTER_KEY),
        popup = step(DarkSteps.POPUP),
        pressedKey = step(DarkSteps.PRESSED),
    )
}

/** How much of the text colour each dark surface carries over the system's background. */
internal object DarkSteps {
    const val FUNCTION_KEY = 0.07f
    const val LETTER_KEY = 0.14f
    const val POPUP = 0.20f
    const val PRESSED = 0.26f
}

/**
 * The Black theme's neutrals, measured from a screenshot of Samsung's keyboard in its dark mode: a
 * black board, letter keys a mid grey, and the function keys (Enter included) and the toolbar
 * band one step up from black. The accents — an armed modifier, a chip — stay the dark scheme's.
 */
internal object BlackPalette {
    val board = Color(0xFF000000)
    val band = Color(0xFF171719)
    val letterKey = Color(0xFF39393B)
    val pressedKey = Color(0xFF55555A)
    val popup = Color(0xFF48484B)
    val label = Color(0xFFFDFCFF)
    val icon = Color(0xFFE3E3E6)
}

/** These colours on Samsung's black board: surfaces from [BlackPalette], accents kept. */
internal fun KeyboardColors.black(): KeyboardColors = copy(
    background = BlackPalette.board,
    toolbar = BlackPalette.band,
    key = BlackPalette.letterKey,
    onKey = BlackPalette.label,
    functionKey = BlackPalette.band,
    onFunctionKey = BlackPalette.label,
    pressedKey = BlackPalette.pressedKey,
    action = BlackPalette.band,
    onAction = BlackPalette.label,
    popup = BlackPalette.popup,
    onPopup = BlackPalette.label,
    icon = BlackPalette.icon,
    keyShadow = Color.Transparent,
)

/**
 * Applies the Material 3 fixed scheme (Material You is opt-in on Android 12+) and exposes
 * [LocalKeyboardColors] for the keyboard composables.
 *
 * @param darkTheme null follows the system; true or false forces it (the theme setting).
 * @param black the Black theme: the dark scheme's accents on [BlackPalette]'s surfaces.
 * @param accent the highlight: the suite palette by default, optional Material You or custom accent tones.
 */
@Composable
fun KeyboardTheme(
    darkTheme: Boolean? = null,
    black: Boolean = false,
    accent: AccentColour = AccentColour.SUITE,
    content: @Composable () -> Unit,
) {
    val dark = black || (darkTheme ?: isSystemInDarkTheme())
    val context = LocalContext.current
    val scheme = when {
        accent == AccentColour.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> SuiteDark
        else -> SuiteLight
    }.withAccent(accent, dark).let { if (black) it.amoledSurfaces() else it }
    MaterialTheme(colorScheme = scheme) {
        val colors = scheme.toKeyboardColors(dark).let {
            when {
                black -> it.black()
                dark -> it.darkSurfaces(scheme.surface, scheme.onSurface)
                else -> it
            }
        }
        CompositionLocalProvider(LocalKeyboardColors provides colors) {
            content()
        }
    }
}
