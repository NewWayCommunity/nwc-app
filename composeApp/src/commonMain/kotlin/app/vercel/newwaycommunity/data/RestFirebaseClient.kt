package app.vercel.newwaycommunity.data

import app.vercel.newwaycommunity.model.ArchivedLink
import app.vercel.newwaycommunity.model.CatalogPayload
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.GameLink
import app.vercel.newwaycommunity.model.NwcConstants
import app.vercel.newwaycommunity.platform.PlatformSettings
import app.vercel.newwaycommunity.platform.createPlatformHttpClient
import app.vercel.newwaycommunity.platform.currentTimeMillis
import app.vercel.newwaycommunity.platform.formatIsoUtcNow
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Firebase Auth + Cloud Firestore REST client used on Desktop (Windows/Linux/macOS) and iOS.
 */
object RestFirebaseClient {
    private const val API_KEY = "AIzaSyCEGeQkz5ghI28VXuJa0rkqOYcY6vI8CIs"
    private const val PROJECT_ID = "primepathcommunity-86dd0"
    private const val FIRESTORE_BASE =
        "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"

    private const val PREF_REFRESH_TOKEN = "firebase_refresh_token"

    private val json = Json { ignoreUnknownKeys = true }
    private val http = createPlatformHttpClient()

    private var idToken: String? = null
    private var idTokenExpiresAtMillis: Long = 0L
    private var refreshToken: String? = PlatformSettings.getString(PREF_REFRESH_TOKEN)

    private fun saveTokens(newIdToken: String, newRefreshToken: String?, expiresInSeconds: Long) {
        idToken = newIdToken
        idTokenExpiresAtMillis = currentTimeMillis() + (expiresInSeconds - 60L).coerceAtLeast(60L) * 1000L
        if (!newRefreshToken.isNullOrBlank()) {
            refreshToken = newRefreshToken
            PlatformSettings.putString(PREF_REFRESH_TOKEN, newRefreshToken)
        }
    }

    suspend fun signInWithEmailAndPassword(email: String, password: String): Result<Unit> = runCatching {
        val body = buildJsonObject {
            put("email", email.trim())
            put("password", password)
            put("returnSecureToken", true)
        }.toString()
        val resp = http.post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$API_KEY") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val text = resp.bodyAsText()
        val obj = json.parseToJsonElement(text).jsonObject
        if (resp.status.value !in 200..299) {
            val msg = obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: "Falha ao autenticar."
            error(msg)
        }
        val token = obj["idToken"]?.jsonPrimitive?.contentOrNull ?: error("Token ausente.")
        val rt = obj["refreshToken"]?.jsonPrimitive?.contentOrNull
        val expiresIn = obj["expiresIn"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L
        saveTokens(token, rt, expiresIn)
    }

    suspend fun signInWithCustomToken(customToken: String): Result<Unit> = runCatching {
        val body = buildJsonObject {
            put("token", customToken)
            put("returnSecureToken", true)
        }.toString()
        val resp = http.post("https://identitytoolkit.googleapis.com/v1/accounts:signInWithCustomToken?key=$API_KEY") {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val text = resp.bodyAsText()
        val obj = json.parseToJsonElement(text).jsonObject
        if (resp.status.value !in 200..299) {
            val msg = obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: "Sessão inválida."
            error(msg)
        }
        val token = obj["idToken"]?.jsonPrimitive?.contentOrNull ?: error("Token ausente.")
        val rt = obj["refreshToken"]?.jsonPrimitive?.contentOrNull
        val expiresIn = obj["expiresIn"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L
        saveTokens(token, rt, expiresIn)
    }

    suspend fun currentIdToken(forceRefresh: Boolean): String? {
        val now = currentTimeMillis()
        if (!forceRefresh && idToken != null && now < idTokenExpiresAtMillis) return idToken
        val rt = refreshToken ?: PlatformSettings.getString(PREF_REFRESH_TOKEN)?.also { refreshToken = it }
            ?: return idToken
        return runCatching {
            val resp = http.post("https://securetoken.googleapis.com/v1/token?key=$API_KEY") {
                contentType(ContentType.Application.FormUrlEncoded)
                setBody("grant_type=refresh_token&refresh_token=$rt")
            }
            val obj = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            if (resp.status.value in 200..299) {
                val token = obj["id_token"]?.jsonPrimitive?.contentOrNull
                val newRt = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: rt
                val expiresIn = obj["expires_in"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 3600L
                if (token != null) saveTokens(token, newRt, expiresIn)
            } else if (resp.status.value in 400..499) {
                signOut()
            }
            idToken
        }.getOrDefault(idToken)
    }

    fun signOut() {
        idToken = null
        idTokenExpiresAtMillis = 0L
        refreshToken = null
        PlatformSettings.putString(PREF_REFRESH_TOKEN, null)
    }

    suspend fun fetchCatalogFromFirestore(): Result<CatalogPayload> = runCatching {
        val games = listCollection("games").mapNotNull { parseGameDoc(it) }
        val genres = listNames("genres")
        val devs = listNames("devs")
        val ports = listNames("ports")
        CatalogPayload(
            games = sortGames(games),
            genres = genres,
            devs = devs,
            ports = ports
        )
    }

    fun observeCollectionPolling(
        scope: CoroutineScope,
        collection: String,
        onDocs: (List<JsonObject>) -> Unit
    ): () -> Unit {
        val job: Job = scope.launch(Dispatchers.Default) {
            while (isActive) {
                runCatching { listCollection(collection) }.onSuccess { onDocs(it) }
                delay(15_000L)
            }
        }
        return { job.cancel() }
    }

    suspend fun saveGame(game: Game, existing: Game?): Result<String> = runCatching {
        val token = currentIdToken(false) ?: error("Sessão expirada.")
        val nowIso = formatIsoUtcNow()

        val fields = buildJsonObject {
            put("name", strVal(game.name.trim()))
            put("category", strVal(game.category))
            put("genre", strVal(game.genre.trim()))
            put("devBy", strVal(game.devBy.trim()))
            put("portBy", strVal(game.portBy.trim()))
            put("portStatus", strVal(game.portStatus))
            put("version", strVal(game.version.trim()))
            put("fileSize", strVal(game.fileSize.trim()))
            put("description", strVal(game.description.trim()))
            put("iconUrl", strVal(game.iconUrl.trim()))
            put("bannerUrl", strVal(game.bannerUrl.trim()))
            put("directUrl", strVal(game.directUrl.trim()))
            put("pinned", buildJsonObject { put("booleanValue", existing?.pinned ?: game.pinned) })
            put("architectures", arrVal(game.architectures.map { strVal(it) }))
            put("links", arrVal(game.links.filter { it.url.isNotBlank() }.take(4).map { link ->
                mapVal(mapOf("name" to strVal(link.name.trim()), "url" to strVal(link.url.trim())))
            }))
            put("archivedLinks", arrVal(game.archivedLinks.map { arch ->
                mapVal(
                    mapOf(
                        "row" to buildJsonObject { put("integerValue", arch.row.toString()) },
                        "name" to strVal(arch.name),
                        "url" to strVal(arch.url),
                        "archivedAt" to strVal(arch.archivedAt)
                    )
                )
            }))
            if (existing == null || existing.id.isBlank()) {
                put("createdAt", buildJsonObject { put("timestampValue", nowIso) })
            } else if (existing.links != game.links) {
                put("linksUpdatedAt", buildJsonObject { put("timestampValue", nowIso) })
            }
        }

        val payload = buildJsonObject { put("fields", fields) }.toString()
        if (existing != null && existing.id.isNotBlank()) {
            val maskParams = fields.keys.joinToString("&") { "updateMask.fieldPaths=$it" }
            val resp = http.patch("$FIRESTORE_BASE/games/${existing.id}?$maskParams") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            if (resp.status.value !in 200..299) error("Firestore update HTTP ${resp.status.value}")
            existing.id
        } else {
            val resp = http.post("$FIRESTORE_BASE/games") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            if (resp.status.value !in 200..299) error("Firestore create HTTP ${resp.status.value}")
            val docObj = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            docObj["name"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/') ?: ""
        }
    }

    suspend fun togglePin(game: Game): Result<Unit> = runCatching {
        val token = currentIdToken(false) ?: error("Sessão expirada.")
        val body = buildJsonObject {
            put("fields", buildJsonObject {
                put("pinned", buildJsonObject { put("booleanValue", !game.pinned) })
            })
        }.toString()
        val resp = http.patch("$FIRESTORE_BASE/games/${game.id}?updateMask.fieldPaths=pinned") {
            header("Authorization", "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        if (resp.status.value !in 200..299) error("HTTP ${resp.status.value}")
    }

    suspend fun deleteGame(gameId: String): Result<Unit> = runCatching {
        val token = currentIdToken(false) ?: error("Sessão expirada.")
        val resp = http.delete("$FIRESTORE_BASE/games/$gameId") {
            header("Authorization", "Bearer $token")
        }
        if (resp.status.value !in 200..299) error("HTTP ${resp.status.value}")
    }

    suspend fun updateStringField(gameId: String, field: String, value: String) {
        val token = currentIdToken(false) ?: return
        val body = buildJsonObject {
            put("fields", buildJsonObject {
                put(field, strVal(value))
            })
        }.toString()
        runCatching {
            http.patch("$FIRESTORE_BASE/games/$gameId?updateMask.fieldPaths=$field") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }
    }

    suspend fun getConfigString(docName: String, field: String): String? {
        val token = currentIdToken(false) ?: return null
        return runCatching {
            val resp = http.get("$FIRESTORE_BASE/config/$docName") {
                header("Authorization", "Bearer $token")
            }
            if (resp.status.value !in 200..299) return@runCatching null
            val obj = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            obj["fields"]?.jsonObject?.get(field)?.jsonObject?.get("stringValue")?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun ensureSuggestionExists(collectionName: String, rawValue: String) {
        val value = rawValue.trim()
        if (value.isBlank()) return
        val token = currentIdToken(false) ?: return
        runCatching {
            val existing = listNames(collectionName)
            if (existing.none { it.equals(value, ignoreCase = true) }) {
                val body = buildJsonObject {
                    put("fields", buildJsonObject {
                        put("name", strVal(value))
                        put("createdAt", buildJsonObject { put("timestampValue", formatIsoUtcNow()) })
                    })
                }.toString()
                http.post("$FIRESTORE_BASE/$collectionName") {
                    header("Authorization", "Bearer $token")
                    contentType(ContentType.Application.Json)
                    setBody(body)
                }
            }
        }
    }

    private suspend fun listCollection(collection: String): List<JsonObject> {
        val token = idToken
        val out = mutableListOf<JsonObject>()
        var pageToken: String? = null
        do {
            val url = buildString {
                append("$FIRESTORE_BASE/$collection?pageSize=300")
                if (!pageToken.isNullOrBlank()) append("&pageToken=$pageToken")
            }
            val resp = http.get(url) {
                if (!token.isNullOrBlank()) header("Authorization", "Bearer $token")
            }
            if (resp.status.value !in 200..299) break
            val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
            root["documents"]?.jsonArray?.forEach { out.add(it.jsonObject) }
            pageToken = root["nextPageToken"]?.jsonPrimitive?.contentOrNull
        } while (!pageToken.isNullOrBlank())
        return out
    }

    suspend fun listNames(collection: String): List<String> {
        return listCollection(collection)
            .mapNotNull { doc ->
                doc["fields"]?.jsonObject?.get("name")?.jsonObject?.get("stringValue")?.jsonPrimitive?.contentOrNull?.trim()
            }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    fun sortGames(list: List<Game>): List<Game> {
        return list.sortedWith(
            compareByDescending<Game> { it.pinned }
                .thenByDescending { it.createdAtMillis }
                .thenBy { it.name.lowercase() }
        )
    }

    fun parseGameDoc(doc: JsonObject): Game? {
        val docPath = doc["name"]?.jsonPrimitive?.contentOrNull ?: return null
        val id = docPath.substringAfterLast('/')
        val fields = doc["fields"]?.jsonObject ?: return null
        val name = fields.str("name") ?: return null

        val links = fields.arr("links").mapNotNull { el ->
            val m = el.jsonObject["mapValue"]?.jsonObject?.get("fields")?.jsonObject ?: return@mapNotNull null
            val url = m.str("url")?.trim().orEmpty()
            if (url.isBlank()) null else GameLink(name = m.str("name")?.trim().orEmpty(), url = url)
        }

        val archived = fields.arr("archivedLinks").mapNotNull { el ->
            val m = el.jsonObject["mapValue"]?.jsonObject?.get("fields")?.jsonObject ?: return@mapNotNull null
            val url = m.str("url")?.trim().orEmpty()
            if (url.isBlank()) null else ArchivedLink(
                row = m["row"]?.jsonObject?.get("integerValue")?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 1,
                name = m.str("name")?.trim().orEmpty(),
                url = url,
                archivedAt = m.str("archivedAt").orEmpty()
            )
        }

        val archs = fields.arr("architectures").mapNotNull { el ->
            el.jsonObject["stringValue"]?.jsonPrimitive?.contentOrNull
        }

        return Game(
            id = id,
            name = name,
            category = fields.str("category")?.ifBlank { NwcConstants.SECTIONS.first() } ?: NwcConstants.SECTIONS.first(),
            genre = fields.str("genre").orEmpty(),
            devBy = fields.str("devBy").orEmpty(),
            portBy = fields.str("portBy").orEmpty(),
            portStatus = fields.str("portStatus").orEmpty(),
            version = fields.str("version").orEmpty(),
            fileSize = fields.str("fileSize").orEmpty(),
            architectures = archs,
            description = fields.str("description").orEmpty(),
            iconUrl = fields.str("iconUrl").orEmpty(),
            bannerUrl = fields.str("bannerUrl").orEmpty(),
            directUrl = fields.str("directUrl").orEmpty(),
            links = links,
            archivedLinks = archived,
            pinned = fields["pinned"]?.jsonObject?.get("booleanValue")?.jsonPrimitive?.booleanOrNull ?: false,
            createdAtMillis = parseFirestoreTimestamp(fields["createdAt"]),
            linksUpdatedAtMillis = parseFirestoreTimestamp(fields["linksUpdatedAt"]),
            discordMessageId = fields.str("discordMessageId").orEmpty(),
            discordDiretoMessageId = fields.str("discordDiretoMessageId").orEmpty()
        )
    }

    private fun parseFirestoreTimestamp(el: JsonElement?): Long {
        val obj = el as? JsonObject ?: return 0L
        obj["integerValue"]?.jsonPrimitive?.contentOrNull?.toLongOrNull()?.let { return it }
        val iso = obj["timestampValue"]?.jsonPrimitive?.contentOrNull ?: return 0L
        return parseIsoMillis(iso)
    }

    private fun JsonObject.str(key: String): String? =
        this[key]?.jsonObject?.get("stringValue")?.jsonPrimitive?.contentOrNull

    private fun JsonObject.arr(key: String): List<JsonElement> =
        this[key]?.jsonObject?.get("arrayValue")?.jsonObject?.get("values")?.jsonArray ?: emptyList()

    private fun strVal(v: String) = buildJsonObject { put("stringValue", v) }
    private fun arrVal(items: List<JsonObject>) = buildJsonObject {
        put("arrayValue", buildJsonObject {
            put("values", buildJsonArray { items.forEach { add(it) } })
        })
    }
    private fun mapVal(entries: Map<String, JsonObject>) = buildJsonObject {
        put("mapValue", buildJsonObject {
            put("fields", buildJsonObject { entries.forEach { (k, v) -> put(k, v) } })
        })
    }
}

/**
 * Lightweight ISO-8601 UTC timestamp parser (`yyyy-MM-ddTHH:mm:ss...Z`) in pure Kotlin.
 */
internal fun parseIsoMillis(iso: String): Long {
    val match = Regex("""^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})""").find(iso) ?: return 0L
    val y = match.groupValues[1].toInt()
    val m = match.groupValues[2].toInt()
    val d = match.groupValues[3].toInt()
    val hh = match.groupValues[4].toInt()
    val mm = match.groupValues[5].toInt()
    val ss = match.groupValues[6].toInt()
    // Days since 1970-01-01 using Howard Hinnant's civil-from-days algorithm
    val yr = if (m <= 2) y - 1 else y
    val era = (if (yr >= 0) yr else yr - 399) / 400
    val yoe = yr - era * 400
    val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    val days = era * 146097L + doe - 719468L
    val secs = days * 86400L + hh * 3600L + mm * 60L + ss
    return secs * 1000L
}
