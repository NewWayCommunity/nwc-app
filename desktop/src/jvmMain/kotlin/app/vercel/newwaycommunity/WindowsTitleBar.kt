package app.vercel.newwaycommunity

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import java.awt.Window

private interface DwmApi : StdCallLibrary {
    fun DwmSetWindowAttribute(
        hwnd: HWND,
        dwAttribute: Int,
        pvAttribute: Pointer,
        cbAttribute: Int
    ): Int

    companion object {
        val INSTANCE: DwmApi? by lazy {
            runCatching { Native.load("dwmapi", DwmApi::class.java) }.getOrNull()
        }
    }
}

private const val DWMWA_USE_IMMERSIVE_DARK_MODE = 20
private const val DWMWA_BORDER_COLOR = 34
private const val DWMWA_CAPTION_COLOR = 35
private const val DWMWA_TEXT_COLOR = 36

private fun Color.toWin32ColorRef(): Int {
    val argb = toArgb()
    val r = (argb shr 16) and 0xFF
    val g = (argb shr 8) and 0xFF
    val b = argb and 0xFF
    return (b shl 16) or (g shl 8) or r
}

internal fun applyWindowsTitleBar(
    window: Window,
    isDark: Boolean,
    captionColor: Color,
    textColor: Color
) {
    runCatching {
        val dwm = DwmApi.INSTANCE ?: return
        val hwnd = HWND(Native.getWindowPointer(window))

        val darkVal = IntByReference(if (isDark) 1 else 0)
        dwm.DwmSetWindowAttribute(hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, darkVal.pointer, 4)

        val captionVal = IntByReference(captionColor.toWin32ColorRef())
        dwm.DwmSetWindowAttribute(hwnd, DWMWA_CAPTION_COLOR, captionVal.pointer, 4)

        val textVal = IntByReference(textColor.toWin32ColorRef())
        dwm.DwmSetWindowAttribute(hwnd, DWMWA_TEXT_COLOR, textVal.pointer, 4)

        val borderVal = IntByReference(captionColor.toWin32ColorRef())
        dwm.DwmSetWindowAttribute(hwnd, DWMWA_BORDER_COLOR, borderVal.pointer, 4)
    }
}
