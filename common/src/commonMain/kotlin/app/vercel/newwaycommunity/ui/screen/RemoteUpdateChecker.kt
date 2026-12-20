package app.vercel.newwaycommunity.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.vercel.newwaycommunity.platform.PlatformActions
import app.vercel.newwaycommunity.platform.createPlatformHttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

private const val UPDATE_JSON_URL = "https://newwaycommunity.github.io/nwc-app/update.json"
private const val RELEASES_FALLBACK_URL = "https://github.com/newwaycommunity/nwc-app/releases/tag/release"

@Composable
internal fun RemoteUpdateChecker(
    platformKey: String,
    currentVersionCode: Int? = null,
    currentVersionName: String? = null,
    languageCode: String = "pt"
) {
    var showDialog by remember { mutableStateOf(false) }
    var serverVersionName by remember { mutableStateOf("") }
    var serverChangelog by remember { mutableStateOf("") }
    var updateUrl by remember { mutableStateOf("") }

    LaunchedEffect(platformKey, currentVersionCode, currentVersionName) {
        val result = withContext(Dispatchers.Default) {
            runCatching {
                val client = createPlatformHttpClient()
                try {
                    val body = client.get(UPDATE_JSON_URL).bodyAsText()
                    val obj = Json.parseToJsonElement(body).jsonObject
                    val serverCode = obj["versionCode"]?.jsonPrimitive?.intOrNull ?: 0
                    val version = obj["version"]?.jsonPrimitive?.content.orEmpty()

                    val hasNewer = when {
                        !currentVersionName.isNullOrBlank() && version.isNotBlank() ->
                            isServerVersionNewer(version, currentVersionName)
                        currentVersionCode != null ->
                            serverCode > currentVersionCode
                        else -> false
                    }
                    if (!hasNewer) return@runCatching null
                    val changelogObj = obj["changelog"]?.jsonObject
                    val changelog = changelogObj?.get(languageCode)?.jsonPrimitive?.content
                        ?: changelogObj?.get("pt")?.jsonPrimitive?.content
                        ?: changelogObj?.get("en")?.jsonPrimitive?.content
                        ?: ""
                    val platformsObj = obj["platforms"]?.jsonObject
                    val url = if (platformsObj != null) {
                        platformsObj[platformKey]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                            ?: return@runCatching null
                    } else {
                        obj["downloadSources"]?.jsonArray?.firstOrNull()
                            ?.jsonObject?.get("url")?.jsonPrimitive?.content
                            ?: RELEASES_FALLBACK_URL
                    }
                    Triple(version, changelog, url)
                } finally {
                    client.close()
                }
            }.getOrNull()
        }
        if (result != null) {
            serverVersionName = result.first
            serverChangelog = result.second
            updateUrl = result.third
            showDialog = true
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    "Nova Atualização Disponível!",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Versão: $serverVersionName",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (serverChangelog.isNotEmpty()) {
                        Text("Novidades:", fontWeight = FontWeight.Bold)
                        Text(serverChangelog, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    shape = CircleShape,
                    onClick = {
                        PlatformActions.openUrl(updateUrl)
                        showDialog = false
                    }
                ) {
                    Text("Atualizar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Mais tarde")
                }
            }
        )
    }
}

private fun isServerVersionNewer(serverVersion: String, currentVersion: String): Boolean {
    val serverParts = serverVersion.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
    val currentParts = currentVersion.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(serverParts.size, currentParts.size)
    for (i in 0 until maxLen) {
        val s = serverParts.getOrElse(i) { 0 }
        val c = currentParts.getOrElse(i) { 0 }
        if (s != c) return s > c
    }
    return false
}
