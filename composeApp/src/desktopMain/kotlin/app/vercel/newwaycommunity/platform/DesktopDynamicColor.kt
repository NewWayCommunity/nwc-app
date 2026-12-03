package app.vercel.newwaycommunity.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Reads the desktop OS accent color (Windows DWM, macOS defaults, Linux XDG/GNOME/KDE)
 * and builds a Material 3 tonal [ColorScheme] from that seed color.
 */
internal object DesktopDynamicColor {

    val cachedSeedColor: Color? by lazy { readOsAccentColor() }

    private val lightScheme: ColorScheme? by lazy {
        cachedSeedColor?.let { buildScheme(it, darkTheme = false) }
    }

    private val darkScheme: ColorScheme? by lazy {
        cachedSeedColor?.let { buildScheme(it, darkTheme = true) }
    }

    fun colorScheme(darkTheme: Boolean): ColorScheme? =
        if (darkTheme) darkScheme else lightScheme

    private fun readOsAccentColor(): Color? {
        val os = System.getProperty("os.name")?.lowercase().orEmpty()
        return runCatching {
            when {
                os.contains("win") -> readWindowsAccent()
                os.contains("mac") -> readMacAccent()
                else -> readLinuxAccent()
            }
        }.getOrNull()
    }

    private fun runCommand(vararg cmd: String): String? {
        val process = ProcessBuilder(*cmd)
            .redirectErrorStream(true)
            .start()
        val finished = process.waitFor(1500, TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroyForcibly()
            return null
        }
        return if (process.exitValue() == 0) {
            process.inputStream.bufferedReader().readText().trim()
        } else {
            null
        }
    }

    private fun readWindowsAccent(): Color? {
        // AccentColor is stored as ABGR (0xAABBGGRR) in HKCU\Software\Microsoft\Windows\DWM
        runCommand("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\DWM", "/v", "AccentColor")
            ?.let { out ->
                val match = Regex("0x([0-9a-fA-F]{6,8})").find(out)
                if (match != null) {
                    val v = match.groupValues[1].toLong(16)
                    val r = (v and 0xFF).toInt()
                    val g = ((v shr 8) and 0xFF).toInt()
                    val b = ((v shr 16) and 0xFF).toInt()
                    return Color(r, g, b)
                }
            }
        // Fallback: ColorizationColor is ARGB (0xAARRGGBB)
        runCommand("reg", "query", "HKCU\\Software\\Microsoft\\Windows\\DWM", "/v", "ColorizationColor")
            ?.let { out ->
                val match = Regex("0x([0-9a-fA-F]{6,8})").find(out)
                if (match != null) {
                    val v = match.groupValues[1].toLong(16)
                    val r = ((v shr 16) and 0xFF).toInt()
                    val g = ((v shr 8) and 0xFF).toInt()
                    val b = (v and 0xFF).toInt()
                    return Color(r, g, b)
                }
            }
        return null
    }

    private fun readMacAccent(): Color? {
        val out = runCommand("defaults", "read", "-g", "AppleAccentColor")
        return when (out?.toIntOrNull()) {
            -1 -> Color(0xFF8C8C8C) // Graphite
            0 -> Color(0xFFFF3B30)  // Red
            1 -> Color(0xFFFF9500)  // Orange
            2 -> Color(0xFFFFCC00)  // Yellow
            3 -> Color(0xFF28CD41)  // Green
            5 -> Color(0xFFAF52DE)  // Purple
            6 -> Color(0xFFFF2D55)  // Pink
            else -> Color(0xFF007AFF) // Default macOS Blue (4 or unset)
        }
    }

    private fun readLinuxAccent(): Color? {
        // 1. XDG Desktop Portal (org.freedesktop.appearance accent-color -> (r, g, b) in 0.0..1.0)
        runCommand(
            "gdbus", "call", "--session",
            "--dest", "org.freedesktop.portal.Desktop",
            "--object-path", "/org/freedesktop/portal/desktop",
            "--method", "org.freedesktop.portal.Settings.Read",
            "org.freedesktop.appearance", "accent-color"
        )?.let { out ->
            val match = Regex("\\(([0-9.]+),\\s*([0-9.]+),\\s*([0-9.]+)\\)").find(out)
            if (match != null) {
                val r = match.groupValues[1].toFloatOrNull()
                val g = match.groupValues[2].toFloatOrNull()
                val b = match.groupValues[3].toFloatOrNull()
                if (r != null && g != null && b != null && r in 0f..1f && g in 0f..1f && b in 0f..1f) {
                    return Color(r, g, b)
                }
            }
        }

        // 2. GNOME 47+ accent-color
        runCommand("gsettings", "get", "org.gnome.desktop.interface", "accent-color")
            ?.trim('\'', '"', ' ')
            ?.let { name ->
                when (name) {
                    "blue" -> return Color(0xFF3584E4)
                    "teal" -> return Color(0xFF2190A4)
                    "green" -> return Color(0xFF3A944A)
                    "yellow" -> return Color(0xFFC88800)
                    "orange" -> return Color(0xFFED5B00)
                    "red" -> return Color(0xFFE62D42)
                    "pink" -> return Color(0xFFD56199)
                    "purple" -> return Color(0xFF9141AC)
                    "slate" -> return Color(0xFF6F8396)
                }
            }

        // 3. KDE Plasma kdeglobals
        val kdeGlobals = File(System.getProperty("user.home"), ".config/kdeglobals")
        if (kdeGlobals.isFile) {
            kdeGlobals.readLines().forEach { line ->
                if (line.startsWith("AccentColor=")) {
                    val parts = line.substringAfter('=').split(',').mapNotNull { it.trim().toIntOrNull() }
                    if (parts.size >= 3) {
                        return Color(parts[0].coerceIn(0, 255), parts[1].coerceIn(0, 255), parts[2].coerceIn(0, 255))
                    }
                }
            }
        }

        return null
    }

    private fun buildScheme(seed: Color, darkTheme: Boolean): ColorScheme {
        val (h, s, _) = rgbToHsl(seed.red, seed.green, seed.blue)
        val primarySat = s.coerceIn(0.35f, 0.85f)
        val secondarySat = (primarySat * 0.35f).coerceIn(0.12f, 0.32f)
        val tertiaryHue = (h + 60f) % 360f
        val tertiarySat = (primarySat * 0.65f).coerceIn(0.25f, 0.70f)
        val neutralSat = (primarySat * 0.10f).coerceIn(0.03f, 0.10f)
        val neutralVarSat = (primarySat * 0.16f).coerceIn(0.06f, 0.16f)

        fun tone(hue: Float, sat: Float, tonePercent: Int): Color =
            hslToColor(hue, sat, tonePercent / 100f)

        return if (!darkTheme) {
            lightColorScheme(
                primary = tone(h, primarySat, 40),
                onPrimary = Color.White,
                primaryContainer = tone(h, primarySat * 0.9f, 90),
                onPrimaryContainer = tone(h, primarySat, 15),
                secondary = tone(h, secondarySat, 40),
                onSecondary = Color.White,
                secondaryContainer = tone(h, secondarySat, 90),
                onSecondaryContainer = tone(h, secondarySat, 15),
                tertiary = tone(tertiaryHue, tertiarySat, 40),
                onTertiary = Color.White,
                tertiaryContainer = tone(tertiaryHue, tertiarySat * 0.9f, 90),
                onTertiaryContainer = tone(tertiaryHue, tertiarySat, 15),
                background = tone(h, neutralSat, 98),
                onBackground = tone(h, neutralSat, 10),
                surface = tone(h, neutralSat, 98),
                onSurface = tone(h, neutralSat, 10),
                surfaceVariant = tone(h, neutralVarSat, 90),
                onSurfaceVariant = tone(h, neutralVarSat, 30),
                outline = tone(h, neutralVarSat, 50),
                outlineVariant = tone(h, neutralVarSat, 80),
                inverseSurface = tone(h, neutralSat, 20),
                inverseOnSurface = tone(h, neutralSat, 95),
                inversePrimary = tone(h, primarySat, 80),
                surfaceDim = tone(h, neutralSat, 87),
                surfaceBright = tone(h, neutralSat, 98),
                surfaceContainerLowest = Color.White,
                surfaceContainerLow = tone(h, neutralSat, 96),
                surfaceContainer = tone(h, neutralSat, 94),
                surfaceContainerHigh = tone(h, neutralSat, 92),
                surfaceContainerHighest = tone(h, neutralSat, 90),
            )
        } else {
            darkColorScheme(
                primary = tone(h, primarySat, 78),
                onPrimary = tone(h, primarySat, 20),
                primaryContainer = tone(h, primarySat * 0.85f, 30),
                onPrimaryContainer = tone(h, primarySat, 90),
                secondary = tone(h, secondarySat, 78),
                onSecondary = tone(h, secondarySat, 20),
                secondaryContainer = tone(h, secondarySat, 30),
                onSecondaryContainer = tone(h, secondarySat, 90),
                tertiary = tone(tertiaryHue, tertiarySat, 78),
                onTertiary = tone(tertiaryHue, tertiarySat, 20),
                tertiaryContainer = tone(tertiaryHue, tertiarySat * 0.85f, 30),
                onTertiaryContainer = tone(tertiaryHue, tertiarySat, 90),
                background = tone(h, neutralSat, 6),
                onBackground = tone(h, neutralSat, 90),
                surface = tone(h, neutralSat, 6),
                onSurface = tone(h, neutralSat, 90),
                surfaceVariant = tone(h, neutralVarSat, 24),
                onSurfaceVariant = tone(h, neutralVarSat, 78),
                outline = tone(h, neutralVarSat, 58),
                outlineVariant = tone(h, neutralVarSat, 28),
                inverseSurface = tone(h, neutralSat, 90),
                inverseOnSurface = tone(h, neutralSat, 20),
                inversePrimary = tone(h, primarySat, 40),
                surfaceDim = tone(h, neutralSat, 6),
                surfaceBright = tone(h, neutralSat, 24),
                surfaceContainerLowest = tone(h, neutralSat, 4),
                surfaceContainerLow = tone(h, neutralSat, 10),
                surfaceContainer = tone(h, neutralSat, 12),
                surfaceContainerHigh = tone(h, neutralSat, 17),
                surfaceContainerHighest = tone(h, neutralSat, 22),
            )
        }
    }

    private fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        return Triple(h, s, l)
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
            green = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
            blue = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        )
    }
}
