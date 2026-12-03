package app.vercel.newwaycommunity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import app.vercel.newwaycommunity.platform.DesktopToastBus
import app.vercel.newwaycommunity.viewmodel.MainViewModel

fun main(args: Array<String>) = application {
    val viewModel = remember { MainViewModel() }
    val snackbarHostState = remember { SnackbarHostState() }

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
        title = "New Way Community"
    ) {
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
