package za.co.stratatrace.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StrataTraceDarkColors = darkColorScheme(
    primary = SignalOrange,
    onPrimary = WarmIvory,
    secondary = FieldOlive,
    onSecondary = WarmIvory,
    tertiary = SteelBlue,
    background = Carbon,
    onBackground = WarmIvory,
    surface = SurfaceCarbon,
    onSurface = WarmIvory,
    surfaceVariant = SurfaceCarbonAlt,
    onSurfaceVariant = SecondaryText,
    outline = BorderCarbon,
    error = HighRed,
    onError = Color.White
)

@Composable
fun StrataTraceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StrataTraceDarkColors,
        typography = StrataTraceTypography,
        content = content
    )
}
