package app.vercel.newwaycommunity

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import app.vercel.newwaycommunity.ui.screen.MainScreen
import app.vercel.newwaycommunity.ui.theme.AppTheme
import app.vercel.newwaycommunity.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        handleDeepLink(intent)

        setContent {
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val id = extractGameIdFromUri(intent?.data)
        if (!id.isNullOrBlank()) {
            viewModel.setPendingDeepLinkId(id)
        }
    }

    private fun extractGameIdFromUri(uri: Uri?): String? {
        if (uri == null) return null
        val fragment = uri.fragment ?: return null
        if (!fragment.startsWith("jogo=")) return null
        val raw = Uri.decode(fragment.removePrefix("jogo=")).trim()
        if (raw.isBlank()) return null
        val lastDash = raw.lastIndexOf('-')
        return if (lastDash == -1) raw else raw.substring(lastDash + 1).takeIf { it.isNotBlank() }
    }
}
