package app.vercel.newwaycommunity.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import app.vercel.newwaycommunity.model.CatalogPayload
import app.vercel.newwaycommunity.model.Game
import io.ktor.client.HttpClient
import kotlinx.coroutines.flow.Flow

expect object PlatformSettings {
    fun getInt(key: String, default: Int): Int
    fun putInt(key: String, value: Int)
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getStringSet(key: String): Set<String>
    fun putStringSet(key: String, value: Set<String>)
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

expect object PlatformActions {
    fun openUrl(url: String)
    fun shareText(title: String, text: String)
    fun showToast(message: String)
    val supportsDynamicColor: Boolean
    val supportsPullToRefresh: Boolean
}

expect fun currentTimeMillis(): Long
expect fun formatIsoUtcNow(): String
expect fun normalizeForSlug(text: String): String
expect fun createPlatformHttpClient(): HttpClient
expect fun observeConnectivity(): Flow<Boolean>

@Composable
expect fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme?

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun PlatformUpdateChecker()

expect class FirebaseBridge() {
    suspend fun signInWithEmailAndPassword(email: String, password: String): Result<Unit>
    suspend fun signInWithCustomToken(customToken: String): Result<Unit>
    suspend fun currentIdToken(forceRefresh: Boolean): String?
    suspend fun signOut()
    suspend fun fetchCatalogFromFirestore(): Result<CatalogPayload>
    fun observeFirestoreGames(onUpdate: (List<Game>) -> Unit): () -> Unit
    fun observeSuggestionCollection(collection: String, onUpdate: (List<String>) -> Unit): () -> Unit
    suspend fun saveGame(game: Game, existing: Game?): Result<String>
    suspend fun togglePin(game: Game): Result<Unit>
    suspend fun deleteGame(gameId: String): Result<Unit>
    suspend fun updateDiscordMessageId(gameId: String, field: String, messageId: String)
    suspend fun getConfigString(docName: String, field: String): String?
    suspend fun ensureSuggestionExists(collectionName: String, rawValue: String)
}
