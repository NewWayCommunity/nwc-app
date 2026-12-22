package app.vercel.newwaycommunity

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.vercel.newwaycommunity.platform.DesktopToastBus
import app.vercel.newwaycommunity.ui.theme.AppTheme
import app.vercel.newwaycommunity.viewmodel.MainViewModel
import java.awt.Dimension
import org.jetbrains.skia.DirectContext
import org.jetbrains.skia.Image

fun main(args: Array<String>) {
    val os = System.getProperty("os.name").orEmpty().lowercase()
    System.setProperty("apple.laf.useScreenMenuBar", "true")
    System.setProperty("apple.awt.application.appearance", "system")
    System.setProperty("apple.awt.application.name", "New Way Community")

    if (os.contains("linux")) {
        val context = runCatching { DirectContext.makeGL() }.getOrNull()
        try {
            context?.flush()
        } catch (_: Throwable) {
            System.setProperty("skiko.renderApi", "SOFTWARE_FAST")
        } finally {
            runCatching { context?.close() }
        }
    }

    application {
    val viewModel = remember { MainViewModel() }
    val snackbarHostState = remember { SnackbarHostState() }
    val windowIcon = remember {
        Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")
            ?.use { it.readBytes() }
            ?.let { Image.makeFromEncoded(it).toComposeImageBitmap() }
            ?.let { BitmapPainter(it) }
    }

    LaunchedEffect(Unit) {
        args.firstOrNull()?.let { arg ->
            extractGameIdFromUrl(arg)?.let { viewModel.setPendingDeepLinkId(it) }
        }
        DesktopToastBus.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Window(
        onCloseRequest = {
            viewModel.clear()
            exitApplication()
        },
        state = rememberWindowState(width = 1100.dp, height = 760.dp),
        title = "New Way Community",
        icon = windowIcon
    ) {
        window.minimumSize = Dimension(400, 520)
        val themeMode by viewModel.selectedThemeMode.collectAsState()
        val monetEnabled by viewModel.monetEnabled.collectAsState()
        val isDark = when (themeMode) {
            0 -> false
            2 -> true
            else -> isSystemInDarkTheme()
        }
        AppTheme(themeMode = themeMode, dynamicColor = monetEnabled) {
            if (os.contains("win")) {
                val captionColor = MaterialTheme.colorScheme.surfaceContainerLow
                val textColor = MaterialTheme.colorScheme.onSurface
                LaunchedEffect(isDark, captionColor, textColor) {
                    applyWindowsTitleBar(window, isDark, captionColor, textColor)
                }
            }
            Box(modifier = Modifier.fillMaxSize()) {
                NwcApp(viewModel = viewModel)
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                )
            }
        }
    }
    }
}
