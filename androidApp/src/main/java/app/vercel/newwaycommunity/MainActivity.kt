package app.vercel.newwaycommunity

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import app.vercel.newwaycommunity.platform.AndroidPlatformContext
import app.vercel.newwaycommunity.ui.theme.AppTheme
import app.vercel.newwaycommunity.util.UpdateUtil
import app.vercel.newwaycommunity.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AndroidPlatformContext.init(this)
        viewModel = MainViewModel()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        handleDeepLink(intent)

        setContent {
            val themeMode by viewModel.selectedThemeMode.collectAsState()
            val monetEnabled by viewModel.monetEnabled.collectAsState()
            val isCalculatedDark = when (themeMode) {
                0 -> false
                2 -> true
                else -> isSystemInDarkTheme()
            }
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isCalculatedDark
            }

            var showUpdateDialog by remember { mutableStateOf(false) }
            var serverVersionName by remember { mutableStateOf("") }
            var serverChangelog by remember { mutableStateOf("") }
            var updateUrl by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()

            LaunchedEffect(Unit) {
                val currentVersionCode = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        packageManager.getPackageInfo(
                            packageName,
                            PackageManager.PackageInfoFlags.of(0)
                        ).longVersionCode.toInt()
                    } else {
                        @Suppress("DEPRECATION")
                        packageManager.getPackageInfo(packageName, 0).versionCode
                    }
                } catch (_: Exception) { 1 }

                withContext(Dispatchers.IO) {
                    try {
                        val url = URL("https://newwaycommunity.github.io/nwc-app/update.json")
                        val connection = url.openConnection() as HttpURLConnection
                        if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                            val jsonObject = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                            if (jsonObject.optInt("versionCode", 0) > currentVersionCode) {
                                serverVersionName = jsonObject.optString("version")
                                serverChangelog = jsonObject.optJSONObject("changelog")?.optString(Locale.getDefault().language).orEmpty()
                                updateUrl = jsonObject.optJSONObject("platforms")?.optString("android")
                                    ?.takeIf { it.isNotEmpty() }
                                    ?: jsonObject.optJSONArray("downloadSources")?.optJSONObject(0)?.optString("url").orEmpty()
                                if (updateUrl.isNotEmpty()) showUpdateDialog = true
                            }
                        }
                    } catch (_: Exception) {}
                }
            }

            NwcApp(viewModel = viewModel)

            if (showUpdateDialog) {
                AppTheme(themeMode = themeMode, dynamicColor = monetEnabled) {
                    var isDownloading by remember { mutableStateOf(false) }
                    var progress by remember { mutableStateOf(0f) }

                    AlertDialog(
                        onDismissRequest = { if (!isDownloading) showUpdateDialog = false },
                        shape = RoundedCornerShape(28.dp),
                        title = { Text("Nova Atualização Disponível!", style = MaterialTheme.typography.headlineSmall) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Versão: $serverVersionName", style = MaterialTheme.typography.titleSmall)
                                if (serverChangelog.isNotEmpty()) {
                                    Text("Novidades:", fontWeight = FontWeight.Bold)
                                    Text(serverChangelog, style = MaterialTheme.typography.bodyMedium)
                                }
                                if (isDownloading) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                    Text(
                                        text = "Baixando: ${(progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.align(Alignment.End)
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                enabled = !isDownloading,
                                shape = CircleShape,
                                onClick = {
                                    isDownloading = true
                                    scope.launch {
                                        val apkFile = UpdateUtil.downloadApk(this@MainActivity, updateUrl) { prg -> progress = prg }
                                        isDownloading = false
                                        if (apkFile != null) {
                                            UpdateUtil.installApk(this@MainActivity, apkFile)
                                            showUpdateDialog = false
                                        } else {
                                            Toast.makeText(this@MainActivity, "Erro no download!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            ) { Text("Atualizar") }
                        },
                        dismissButton = {
                            if (!isDownloading) {
                                TextButton(onClick = { showUpdateDialog = false }) { Text("Mais tarde") }
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::viewModel.isInitialized) {
            viewModel.clear()
        }
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data ?: return
        val id = extractGameIdFromUrl(Uri.decode(uri.toString()))
        if (!id.isNullOrBlank()) {
            viewModel.setPendingDeepLinkId(id)
        }
    }
}
