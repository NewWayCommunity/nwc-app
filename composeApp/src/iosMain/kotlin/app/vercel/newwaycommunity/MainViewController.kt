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
import androidx.compose.ui.window.ComposeUIViewController
import app.vercel.newwaycommunity.platform.IosToastBus
import app.vercel.newwaycommunity.viewmodel.MainViewModel
import platform.UIKit.UIViewController

private val sharedViewModel by lazy { MainViewModel() }

fun MainViewController(): UIViewController = ComposeUIViewController {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        IosToastBus.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NwcApp(viewModel = sharedViewModel)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

fun handleDeepLink(url: String) {
    extractGameIdFromUrl(url)?.let { sharedViewModel.setPendingDeepLinkId(it) }
}
