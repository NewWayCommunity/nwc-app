package app.vercel.newwaycommunity.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import app.vercel.newwaycommunity.data.RestFirebaseClient
import app.vercel.newwaycommunity.model.CatalogPayload
import app.vercel.newwaycommunity.model.Game
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flowOf
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.prefs.Preferences

object DesktopToastBus {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()
    fun emit(msg: String) {
        _messages.tryEmit(msg)
    }
}

actual object PlatformSettings {
    private val prefs: Preferences = Preferences.userRoot().node("app/vercel/newwaycommunity")

    actual fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    actual fun putInt(key: String, value: Int) {
        prefs.putInt(key, value)
    }

    actual fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    actual fun putBoolean(key: String, value: Boolean) {
        prefs.putBoolean(key, value)
    }

    actual fun getStringSet(key: String): Set<String> {
        val raw = prefs.get(key, "")
        return if (raw.isBlank()) emptySet() else raw.split("\n").filter { it.isNotBlank() }.toSet()
    }

    actual fun putStringSet(key: String, value: Set<String>) {
        prefs.put(key, value.joinToString("\n"))
    }

    actual fun getString(key: String): String? =
        prefs.get(key, null)?.takeIf { it.isNotEmpty() }

    actual fun putString(key: String, value: String?) {
        if (value == null) prefs.remove(key) else prefs.put(key, value)
    }
}

actual object PlatformActions {
    actual val supportsDynamicColor: Boolean
        get() = DesktopDynamicColor.cachedSeedColor != null

    actual val supportsPullToRefresh: Boolean = false

    actual fun openUrl(url: String) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI(url))
            } else {
                val os = System.getProperty("os.name").lowercase()
                val cmd = when {
                    os.contains("win") -> listOf("rundll32", "url.dll,FileProtocolHandler", url)
                    os.contains("mac") -> listOf("open", url)
                    else -> listOf("xdg-open", url)
                }
                ProcessBuilder(cmd).start()
            }
        } catch (_: Exception) {
            showToast("Não foi possível abrir o link.")
        }
    }

    actual fun shareText(title: String, text: String) {
        try {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            clipboard.setContents(StringSelection(text), null)
            showToast("Link copiado para a área de transferência!")
        } catch (_: Exception) {}
    }

    actual fun showToast(message: String) {
        DesktopToastBus.emit(message)
    }
}

actual fun currentTimeMillis(): Long = System.currentTimeMillis()

actual fun formatIsoUtcNow(): String {
    return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date())
}

actual fun normalizeForSlug(text: String): String {
    return Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("[\\u0300-\\u036f]"), "")
        .lowercase(Locale.ROOT)
        .trim()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}

actual fun createPlatformHttpClient(): HttpClient = HttpClient(OkHttp)

actual fun observeConnectivity(): Flow<Boolean> = flowOf(true)

@Composable
actual fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme? =
    DesktopDynamicColor.colorScheme(darkTheme)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}

@Composable
actual fun PlatformUpdateChecker() {
    val currentVersionCode = System.getProperty("app.version.code")?.toIntOrNull()
    val currentVersionName = System.getProperty("app.version.name")?.takeIf { it.isNotBlank() }
        ?: System.getProperty("jpackage.app-version")?.takeIf { it.isNotBlank() }
    if (currentVersionCode == null && currentVersionName == null) return
    val os = System.getProperty("os.name").lowercase()
    val platformKey = when {
        os.contains("win") -> "windows"
        os.contains("mac") -> "macos"
        else -> "linux"
    }
    app.vercel.newwaycommunity.ui.screen.RemoteUpdateChecker(
        platformKey = platformKey,
        currentVersionCode = currentVersionCode,
        currentVersionName = currentVersionName,
        languageCode = Locale.getDefault().language
    )
}

actual class FirebaseBridge actual constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    actual suspend fun signInWithEmailAndPassword(email: String, password: String): Result<Unit> =
        RestFirebaseClient.signInWithEmailAndPassword(email, password)

    actual suspend fun signInWithCustomToken(customToken: String): Result<Unit> =
        RestFirebaseClient.signInWithCustomToken(customToken)

    actual suspend fun currentIdToken(forceRefresh: Boolean): String? =
        RestFirebaseClient.currentIdToken(forceRefresh)

    actual suspend fun signOut() {
        RestFirebaseClient.signOut()
    }

    actual suspend fun fetchCatalogFromFirestore(): Result<CatalogPayload> =
        RestFirebaseClient.fetchCatalogFromFirestore()

    actual fun observeFirestoreGames(onUpdate: (List<Game>) -> Unit): () -> Unit {
        return RestFirebaseClient.observeCollectionPolling(scope, "games") { docs ->
            val list = RestFirebaseClient.sortGames(docs.mapNotNull { RestFirebaseClient.parseGameDoc(it) })
            onUpdate(list)
        }
    }

    actual fun observeSuggestionCollection(collection: String, onUpdate: (List<String>) -> Unit): () -> Unit {
        return RestFirebaseClient.observeCollectionPolling(scope, collection) { docs ->
            val list = docs.mapNotNull { doc ->
                doc["fields"]?.let { f ->
                    (f as? kotlinx.serialization.json.JsonObject)
                        ?.get("name")?.let { (it as? kotlinx.serialization.json.JsonObject)?.get("stringValue") }
                        ?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
                        ?.trim()
                }
            }.filter { it.isNotEmpty() }.distinct().sorted()
            onUpdate(list)
        }
    }

    actual suspend fun saveGame(game: Game, existing: Game?): Result<String> =
        RestFirebaseClient.saveGame(game, existing)

    actual suspend fun togglePin(game: Game): Result<Unit> =
        RestFirebaseClient.togglePin(game)

    actual suspend fun deleteGame(gameId: String): Result<Unit> =
        RestFirebaseClient.deleteGame(gameId)

    actual suspend fun updateDiscordMessageId(gameId: String, field: String, messageId: String) {
        RestFirebaseClient.updateStringField(gameId, field, messageId)
    }

    actual suspend fun getConfigString(docName: String, field: String): String? =
        RestFirebaseClient.getConfigString(docName, field)

    actual suspend fun ensureSuggestionExists(collectionName: String, rawValue: String) {
        RestFirebaseClient.ensureSuggestionExists(collectionName, rawValue)
    }
}
