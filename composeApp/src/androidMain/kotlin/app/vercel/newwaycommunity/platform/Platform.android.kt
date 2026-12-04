package app.vercel.newwaycommunity.platform

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import app.vercel.newwaycommunity.model.ArchivedLink
import app.vercel.newwaycommunity.model.CatalogPayload
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.GameLink
import app.vercel.newwaycommunity.model.NwcConstants
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@SuppressLint("StaticFieldLeak")
object AndroidPlatformContext {
    lateinit var appContext: Context
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}

actual object PlatformSettings {
    private val prefs: SharedPreferences
        get() = AndroidPlatformContext.appContext.getSharedPreferences("nwc_settings", Context.MODE_PRIVATE)

    actual fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    actual fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    actual fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    actual fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    actual fun getStringSet(key: String): Set<String> =
        prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()

    actual fun putStringSet(key: String, value: Set<String>) {
        prefs.edit().putStringSet(key, value).apply()
    }

    actual fun getString(key: String): String? = prefs.getString(key, null)

    actual fun putString(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }
}

actual object PlatformActions {
    actual val supportsDynamicColor: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    actual val supportsPullToRefresh: Boolean = true

    actual fun openUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            AndroidPlatformContext.appContext.startActivity(intent)
        } catch (_: Exception) {
            showToast("Não foi possível abrir o link.")
        }
    }

    actual fun shareText(title: String, text: String) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, text)
                type = "text/plain"
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            AndroidPlatformContext.appContext.startActivity(chooser)
        } catch (_: Exception) {}
    }

    actual fun showToast(message: String) {
        Toast.makeText(AndroidPlatformContext.appContext, message, Toast.LENGTH_SHORT).show()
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

actual fun observeConnectivity(): Flow<Boolean> = callbackFlow {
    val cm = AndroidPlatformContext.appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun checkCurrent(): Boolean {
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    trySend(checkCurrent())

    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            trySend(true)
        }

        override fun onLost(network: Network) {
            trySend(checkCurrent())
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            trySend(
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            )
        }
    }

    cm.registerDefaultNetworkCallback(callback)
    awaitClose { cm.unregisterNetworkCallback(callback) }
}.distinctUntilChanged()

@Composable
actual fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun PlatformUpdateChecker() {
    // Handled in MainActivity / Android layer
}

actual class FirebaseBridge actual constructor() {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    actual suspend fun signInWithEmailAndPassword(email: String, password: String): Result<Unit> = runCatching {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        Unit
    }

    actual suspend fun signInWithCustomToken(customToken: String): Result<Unit> = runCatching {
        auth.signInWithCustomToken(customToken).await()
        Unit
    }

    actual suspend fun currentIdToken(forceRefresh: Boolean): String? {
        val user = auth.currentUser ?: return null
        return runCatching { user.getIdToken(forceRefresh).await().token }.getOrNull()
    }

    actual suspend fun signOut() {
        auth.signOut()
    }

    actual suspend fun fetchCatalogFromFirestore(): Result<CatalogPayload> = runCatching {
        val gamesSnap = db.collection("games").get().await()
        val genresSnap = db.collection("genres").get().await()
        val devsSnap = db.collection("devs").get().await()
        val portsSnap = db.collection("ports").get().await()

        val games = gamesSnap.documents.mapNotNull { parseGameDoc(it) }
            .sortedWith(
                compareByDescending<Game> { it.pinned }
                    .thenByDescending { it.createdAtMillis }
                    .thenBy { it.name.lowercase() }
            )
        val genres = genresSnap.documents.mapNotNull { it.getString("name")?.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        val devs = devsSnap.documents.mapNotNull { it.getString("name")?.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        val ports = portsSnap.documents.mapNotNull { it.getString("name")?.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

        CatalogPayload(games = games, genres = genres, devs = devs, ports = ports)
    }

    actual fun observeFirestoreGames(onUpdate: (List<Game>) -> Unit): () -> Unit {
        val reg = db.collection("games").addSnapshotListener { snap, _ ->
            if (snap != null) {
                val list = snap.documents.mapNotNull { parseGameDoc(it) }
                    .sortedWith(
                        compareByDescending<Game> { it.pinned }
                            .thenByDescending { it.createdAtMillis }
                            .thenBy { it.name.lowercase() }
                    )
                onUpdate(list)
            }
        }
        return { reg.remove() }
    }

    actual fun observeSuggestionCollection(collection: String, onUpdate: (List<String>) -> Unit): () -> Unit {
        val reg = db.collection(collection).addSnapshotListener { snap, _ ->
            if (snap != null) {
                val list = snap.documents.mapNotNull { it.getString("name")?.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sorted()
                onUpdate(list)
            }
        }
        return { reg.remove() }
    }

    actual suspend fun saveGame(game: Game, existing: Game?): Result<String> = runCatching {
        val linksPayload = game.links
            .filter { it.url.isNotBlank() }
            .take(4)
            .map { mapOf("name" to it.name.trim(), "url" to it.url.trim()) }

        val archivedPayload = game.archivedLinks.map {
            mapOf(
                "row" to it.row,
                "name" to it.name,
                "url" to it.url,
                "archivedAt" to it.archivedAt
            )
        }

        val payload = hashMapOf<String, Any>(
            "name" to game.name.trim(),
            "category" to game.category,
            "genre" to game.genre.trim(),
            "devBy" to game.devBy.trim(),
            "portBy" to game.portBy.trim(),
            "portStatus" to game.portStatus,
            "version" to game.version.trim(),
            "fileSize" to game.fileSize.trim(),
            "description" to game.description.trim(),
            "iconUrl" to game.iconUrl.trim(),
            "bannerUrl" to game.bannerUrl.trim(),
            "directUrl" to game.directUrl.trim(),
            "links" to linksPayload,
            "architectures" to game.architectures,
            "archivedLinks" to archivedPayload
        )

        if (existing != null && existing.id.isNotBlank()) {
            if (existing.links != game.links) {
                payload["linksUpdatedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("games").document(existing.id).update(payload).await()
            existing.id
        } else {
            payload["pinned"] = game.pinned
            payload["createdAt"] = FieldValue.serverTimestamp()
            val docRef = db.collection("games").add(payload).await()
            docRef.id
        }
    }

    actual suspend fun togglePin(game: Game): Result<Unit> = runCatching {
        db.collection("games").document(game.id).update("pinned", !game.pinned).await()
        Unit
    }

    actual suspend fun deleteGame(gameId: String): Result<Unit> = runCatching {
        db.collection("games").document(gameId).delete().await()
        Unit
    }

    actual suspend fun updateDiscordMessageId(gameId: String, field: String, messageId: String) {
        runCatching {
            db.collection("games").document(gameId).update(field, messageId).await()
        }
    }

    actual suspend fun getConfigString(docName: String, field: String): String? {
        return runCatching {
            db.collection("config").document(docName).get().await()
                .getString(field)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    actual suspend fun ensureSuggestionExists(collectionName: String, rawValue: String) {
        val value = rawValue.trim()
        if (value.isBlank()) return
        runCatching {
            val snap = db.collection(collectionName).get().await()
            val exists = snap.documents.any {
                it.getString("name")?.trim()?.equals(value, ignoreCase = true) == true
            }
            if (!exists) {
                db.collection(collectionName).add(
                    mapOf("name" to value, "createdAt" to FieldValue.serverTimestamp())
                ).await()
            }
        }
    }

    private fun parseGameDoc(doc: DocumentSnapshot): Game? {
        val name = doc.getString("name") ?: return null
        val rawLinks = doc.get("links") as? List<*> ?: emptyList<Any>()
        val links = rawLinks.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val url = (map["url"] as? String)?.trim().orEmpty()
            if (url.isBlank()) null else GameLink(
                name = (map["name"] as? String)?.trim().orEmpty(),
                url = url
            )
        }
        val rawArchived = doc.get("archivedLinks") as? List<*> ?: emptyList<Any>()
        val archived = rawArchived.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            val url = (map["url"] as? String)?.trim().orEmpty()
            if (url.isBlank()) null else ArchivedLink(
                row = (map["row"] as? Number)?.toInt() ?: 1,
                name = (map["name"] as? String)?.trim().orEmpty(),
                url = url,
                archivedAt = (map["archivedAt"] as? String).orEmpty()
            )
        }
        val archs = (doc.get("architectures") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

        val createdTs = doc.get("createdAt")
        val createdMillis = when (createdTs) {
            is Timestamp -> createdTs.toDate().time
            is Number -> createdTs.toLong()
            else -> 0L
        }
        val updatedTs = doc.get("linksUpdatedAt")
        val updatedMillis = when (updatedTs) {
            is Timestamp -> updatedTs.toDate().time
            is Number -> updatedTs.toLong()
            else -> 0L
        }

        return Game(
            id = doc.id,
            name = name,
            category = doc.getString("category")?.ifBlank { NwcConstants.SECTIONS.first() } ?: NwcConstants.SECTIONS.first(),
            genre = doc.getString("genre").orEmpty(),
            devBy = doc.getString("devBy").orEmpty(),
            portBy = doc.getString("portBy").orEmpty(),
            portStatus = doc.getString("portStatus").orEmpty(),
            version = doc.getString("version").orEmpty(),
            fileSize = doc.getString("fileSize").orEmpty(),
            architectures = archs,
            description = doc.getString("description").orEmpty(),
            iconUrl = doc.getString("iconUrl").orEmpty(),
            bannerUrl = doc.getString("bannerUrl").orEmpty(),
            directUrl = doc.getString("directUrl").orEmpty(),
            links = links,
            archivedLinks = archived,
            pinned = doc.getBoolean("pinned") ?: false,
            createdAtMillis = createdMillis,
            linksUpdatedAtMillis = updatedMillis,
            discordMessageId = doc.getString("discordMessageId").orEmpty(),
            discordDiretoMessageId = doc.getString("discordDiretoMessageId").orEmpty()
        )
    }
}
