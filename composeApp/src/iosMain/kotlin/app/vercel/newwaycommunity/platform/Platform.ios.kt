package app.vercel.newwaycommunity.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import app.vercel.newwaycommunity.data.RestFirebaseClient
import app.vercel.newwaycommunity.model.CatalogPayload
import app.vercel.newwaycommunity.model.Game
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flowOf
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSString
import platform.Foundation.NSStringTransformStripCombiningMarks
import platform.Foundation.NSTimeZone
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSURL
import platform.Foundation.stringByApplyingTransform
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneWithAbbreviation
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard

object IosToastBus {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()
    fun emit(msg: String) {
        _messages.tryEmit(msg)
    }
}

actual object PlatformSettings {
    private val defaults = NSUserDefaults.standardUserDefaults

    actual fun getInt(key: String, default: Int): Int {
        return if (defaults.objectForKey(key) != null) defaults.integerForKey(key).toInt() else default
    }

    actual fun putInt(key: String, value: Int) {
        defaults.setInteger(value.toLong(), key)
    }

    actual fun getBoolean(key: String, default: Boolean): Boolean {
        return if (defaults.objectForKey(key) != null) defaults.boolForKey(key) else default
    }

    actual fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, key)
    }

    actual fun getStringSet(key: String): Set<String> {
        val raw = defaults.stringForKey(key) ?: return emptySet()
        return raw.split("\n").filter { it.isNotBlank() }.toSet()
    }

    actual fun putStringSet(key: String, value: Set<String>) {
        defaults.setObject(value.joinToString("\n"), key)
    }

    actual fun getString(key: String): String? =
        defaults.stringForKey(key)?.takeIf { it.isNotEmpty() }

    actual fun putString(key: String, value: String?) {
        if (value == null) defaults.removeObjectForKey(key) else defaults.setObject(value, key)
    }
}

actual object PlatformActions {
    actual val supportsDynamicColor: Boolean = false
    actual val supportsPullToRefresh: Boolean = true

    actual fun openUrl(url: String) {
        val nsUrl = NSURL.URLWithString(url) ?: return
        UIApplication.sharedApplication.openURL(nsUrl, emptyMap<Any?, Any?>(), null)
    }

    actual fun shareText(title: String, text: String) {
        val rootVc = UIApplication.sharedApplication.keyWindow?.rootViewController
        if (rootVc != null) {
            val activityVc = UIActivityViewController(listOf(text), null)
            rootVc.presentViewController(activityVc, animated = true, completion = null)
        } else {
            UIPasteboard.generalPasteboard.string = text
            showToast("Link copiado!")
        }
    }

    actual fun showToast(message: String) {
        IosToastBus.emit(message)
    }
}

actual fun currentTimeMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun formatIsoUtcNow(): String {
    val formatter = NSDateFormatter().apply {
        dateFormat = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"
        locale = NSLocale("en_US_POSIX")
        timeZone = NSTimeZone.timeZoneWithAbbreviation("UTC")!!
    }
    return formatter.stringFromDate(NSDate())
}

@Suppress("CAST_NEVER_SUCCEEDS")
actual fun normalizeForSlug(text: String): String {
    val ns = text as NSString
    val stripped = ns.stringByApplyingTransform(NSStringTransformStripCombiningMarks, reverse = false) ?: text
    return stripped
        .lowercase()
        .trim()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}

actual fun createPlatformHttpClient(): HttpClient = HttpClient(Darwin)

actual fun observeConnectivity(): Flow<Boolean> = flowOf(true)

@Composable
actual fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme? = null

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}

@Composable
actual fun PlatformUpdateChecker() {
    val info = NSBundle.mainBundle.infoDictionary
    val versionCode = (info?.get("CFBundleVersion") as? String)?.toIntOrNull()
    val versionName = (info?.get("CFBundleShortVersionString") as? String)?.takeIf { it.isNotBlank() }
    val lang = (NSBundle.mainBundle.preferredLocalizations.firstOrNull() as? String)
        ?.substringBefore("-")
        ?.lowercase()
        ?: "pt"
    app.vercel.newwaycommunity.ui.screen.RemoteUpdateChecker(
        platformKey = "ios",
        currentVersionCode = versionCode,
        currentVersionName = versionName,
        languageCode = lang
    )
}

actual class FirebaseBridge actual constructor() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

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
