package app.vercel.newwaycommunity

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.vercel.newwaycommunity.ui.screen.MainScreen
import app.vercel.newwaycommunity.ui.theme.AppTheme
import app.vercel.newwaycommunity.viewmodel.MainViewModel

@Composable
fun NwcApp(viewModel: MainViewModel) {
    val themeMode by viewModel.selectedThemeMode.collectAsState()
    val monetEnabled by viewModel.monetEnabled.collectAsState()

    AppTheme(
        themeMode = themeMode,
        dynamicColor = monetEnabled
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            MainScreen(viewModel = viewModel)
        }
    }
}

fun extractGameIdFromUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val hashIdx = url.indexOf('#')
    if (hashIdx == -1) return null
    val fragment = url.substring(hashIdx + 1)
    if (!fragment.startsWith("jogo=")) return null
    val raw = fragment.removePrefix("jogo=").trim()
    if (raw.isBlank()) return null
    val lastDash = raw.lastIndexOf('-')
    return if (lastDash == -1) raw else raw.substring(lastDash + 1).takeIf { it.isNotBlank() }
}
