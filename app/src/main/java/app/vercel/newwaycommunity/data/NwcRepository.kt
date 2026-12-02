package app.vercel.newwaycommunity.data

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import app.vercel.newwaycommunity.model.ArchivedLink
import app.vercel.newwaycommunity.model.CatalogPayload
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.GameLink
import app.vercel.newwaycommunity.model.GithubReleaseInfo
import app.vercel.newwaycommunity.model.NwcConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.roundToInt

class NwcRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private fun httpRequest(
        urlString: String,
        method: String = "GET",
        bodyJson: String? = null,
        bearerToken: String? = null,
        headers: Map<String, String> = emptyMap()
    ): Pair<Int, String> {
        val url = URL(urlString)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            if (bearerToken != null) {
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
            if (bodyJson != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        if (bodyJson != null) {
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        conn.disconnect()
        return code to text
    }

    suspend fun fetchCatalogFromApi(): Result<CatalogPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val (code0, text0) = httpRequest("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=0")
            if (code0 !in 200..299) error("API HTTP $code0")

            var first = JSONObject(text0)
            var parts = first.optInt("parts", 1).coerceAtLeast(1)
            var builtAt = first.optLong("builtAt", 0L)

            val allPartObjects = mutableListOf(first)
            if (parts > 1) {
                val rest = mutableListOf<JSONObject>()
                for (i in 1 until parts) {
                    val (c, t) = httpRequest("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=$i")
                    if (c !in 200..299) error("API part $i HTTP $c")
                    rest.add(JSONObject(t))
                }
                if (rest.any { it.optLong("builtAt", 0L) != builtAt }) {
                    val (cRetry, tRetry) = httpRequest("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=0")
                    if (cRetry !in 200..299) error("API retry HTTP $cRetry")
                    first = JSONObject(tRetry)
                    parts = first.optInt("parts", 1).coerceAtLeast(1)
                    builtAt = first.optLong("builtAt", 0L)
                    allPartObjects.clear()
                    allPartObjects.add(first)
                    for (i in 1 until parts) {
                        val (c, t) = httpRequest("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=$i")
                        if (c !in 200..299) error("API part $i HTTP $c")
                        allPartObjects.add(JSONObject(t))
                    }
                } else {
                    allPartObjects.addAll(rest)
                }
            }

            val seenIds = HashSet<String>()
            val games = mutableListOf<Game>()
            for (partObj in allPartObjects) {
                val arr = partObj.optJSONArray("games") ?: continue
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val game = parseGameJson(obj)
                    if (game.id.isNotBlank() && seenIds.add(game.id)) {
                        games.add(game)
                    }
                }
            }

            val genres = extractNameList(first.optJSONArray("genres"))
            val devs = extractNameList(first.optJSONArray("devs"))
            val ports = extractNameList(first.optJSONArray("ports"))

            CatalogPayload(
                games = sortGames(games),
                genres = genres,
                devs = devs,
                ports = ports
            )
        }
    }

    suspend fun fetchCatalogFromFirestore(): Result<CatalogPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val gamesSnap = db.collection("games").get().await()
            val genresSnap = db.collection("genres").get().await()
            val devsSnap = db.collection("devs").get().await()
            val portsSnap = db.collection("ports").get().await()

            val games = gamesSnap.documents.mapNotNull { parseGameDoc(it) }
            val genres = genresSnap.documents.mapNotNull { it.getString("name")?.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            val devs = devsSnap.documents.mapNotNull { it.getString("name")?.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            val ports = portsSnap.documents.mapNotNull { it.getString("name")?.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

            CatalogPayload(
                games = sortGames(games),
                genres = genres,
                devs = devs,
                ports = ports
            )
        }
    }

    fun observeFirestoreGames(onUpdate: (List<Game>) -> Unit): ListenerRegistration {
        return db.collection("games").addSnapshotListener { snap, _ ->
            if (snap != null) {
                val list = snap.documents.mapNotNull { parseGameDoc(it) }
                onUpdate(sortGames(list))
            }
        }
    }

    fun observeSuggestionCollection(collection: String, onUpdate: (List<String>) -> Unit): ListenerRegistration {
        return db.collection(collection).addSnapshotListener { snap, _ ->
            if (snap != null) {
                val list = snap.documents.mapNotNull { it.getString("name")?.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .sorted()
                onUpdate(list)
            }
        }
    }

    fun sortGames(list: List<Game>): List<Game> {
        return list.sortedWith(
            compareByDescending<Game> { it.pinned }
                .thenByDescending { it.createdAtMillis }
                .thenBy { it.name.lowercase() }
        )
    }

    // ===== Admin Auth (2-Step: Keyword Gate + Email/Password -> Custom Admin Token) =====

    suspend fun requestAdminGate(keyword: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("keyword", keyword).toString()
            val (code, text) = httpRequest(
                urlString = "${NwcConstants.WEBSITE_BASE_URL}/api/admin-gate",
                method = "POST",
                bodyJson = payload
            )
            when (code) {
                in 200..299 -> {
                    val ticket = JSONObject(text).optString("ticket")
                    if (ticket.isBlank()) error("Resposta inválida do servidor.")
                    ticket
                }
                429 -> error("Muitas tentativas. Aguarde alguns minutos.")
                401, 403 -> error("Palavra-chave incorreta.")
                else -> error("Erro no servidor ($code).")
            }
        }
    }

    suspend fun signInAndUnlockAdmin(
        email: String,
        password: String,
        ticket: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = authResult.user ?: error("Falha ao autenticar.")
            val idToken = user.getIdToken(true).await().token ?: error("Token indisponível.")

            val payload = JSONObject().put("ticket", ticket).toString()
            val (code, text) = httpRequest(
                urlString = "${NwcConstants.WEBSITE_BASE_URL}/api/admin-unlock",
                method = "POST",
                bodyJson = payload,
                bearerToken = idToken
            )
            when (code) {
                in 200..299 -> {
                    val json = JSONObject(text)
                    val customToken = json.optString("token")
                    val expiresAt = json.optLong("expiresAt", 0L)
                    if (customToken.isBlank()) error("Sessão inválida.")
                    auth.signInWithCustomToken(customToken).await()
                    expiresAt
                }
                429 -> error("Muitas tentativas. Aguarde alguns minutos.")
                401, 403 -> error("Acesso negado. Verifique suas credenciais ou refaça a palavra-chave.")
                else -> error("Erro ao desbloquear painel ($code).")
            }
        }
    }

    suspend fun verifyAdminSession(): Boolean = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext false
        runCatching {
            val idToken = user.getIdToken(false).await().token ?: return@withContext false
            val (code, _) = httpRequest(
                urlString = "${NwcConstants.WEBSITE_BASE_URL}/api/admin-session",
                method = "POST",
                bodyJson = "{}",
                bearerToken = idToken
            )
            code in 200..299
        }.getOrDefault(false)
    }

    suspend fun logoutAdmin() = withContext(Dispatchers.IO) {
        val user = auth.currentUser
        if (user != null) {
            runCatching {
                val idToken = user.getIdToken(false).await().token
                if (idToken != null) {
                    httpRequest(
                        urlString = "${NwcConstants.WEBSITE_BASE_URL}/api/admin-logout",
                        method = "POST",
                        bodyJson = "{}",
                        bearerToken = idToken
                    )
                }
            }
        }
        auth.signOut()
    }

    suspend fun triggerCatalogRebuild() = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext
        runCatching {
            val idToken = user.getIdToken(false).await().token ?: return@runCatching
            httpRequest(
                urlString = "${NwcConstants.WEBSITE_BASE_URL}/api/catalog-rebuild",
                method = "POST",
                bodyJson = "{}",
                bearerToken = idToken
            )
        }
    }

    // ===== Admin CRUD =====

    suspend fun saveGame(game: Game, existing: Game?, postSocial: Boolean = true): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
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

            val savedId: String
            if (existing != null && existing.id.isNotBlank()) {
                val linksChanged = existing.links != game.links
                if (linksChanged) {
                    payload["linksUpdatedAt"] = FieldValue.serverTimestamp()
                }
                db.collection("games").document(existing.id).update(payload).await()
                savedId = existing.id

                val updatedGame = game.copy(
                    id = savedId,
                    discordMessageId = existing.discordMessageId,
                    discordDiretoMessageId = existing.discordDiretoMessageId
                )
                if (existing.discordMessageId.isNotBlank()) {
                    runCatching { editDiscordMessage(updatedGame) }
                }
                if (existing.discordDiretoMessageId.isNotBlank()) {
                    runCatching { editDiscordDiretoMessage(updatedGame) }
                }
            } else {
                payload["pinned"] = game.pinned
                payload["createdAt"] = FieldValue.serverTimestamp()
                val docRef = db.collection("games").add(payload).await()
                savedId = docRef.id

                if (postSocial) {
                    val createdGame = game.copy(id = savedId)
                    runCatching { postToDiscord(createdGame) }
                    runCatching { postToTelegram(createdGame) }
                }
            }

            ensureSuggestionExists("genres", game.genre)
            ensureSuggestionExists("devs", game.devBy)
            ensureSuggestionExists("ports", game.portBy)
            triggerCatalogRebuild()
            savedId
        }
    }

    suspend fun togglePin(game: Game): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            db.collection("games").document(game.id)
                .update("pinned", !game.pinned)
                .await()
            triggerCatalogRebuild()
            Unit
        }
    }

    suspend fun deleteGame(gameId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            db.collection("games").document(gameId).delete().await()
            triggerCatalogRebuild()
            Unit
        }
    }

    private suspend fun ensureSuggestionExists(collectionName: String, rawValue: String) {
        val value = rawValue.trim()
        if (value.isBlank()) return
        runCatching {
            val snap = db.collection(collectionName).get().await()
            val exists = snap.documents.any {
                it.getString("name")?.trim()?.equals(value, ignoreCase = true) == true
            }
            if (!exists) {
                db.collection(collectionName).add(
                    mapOf(
                        "name" to value,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    // ===== GitHub Releases Auto-Fill =====

    suspend fun fetchGithubReleaseInfo(rawUrl: String): GithubReleaseInfo? = withContext(Dispatchers.IO) {
        val (owner, repo) = parseGithubRepo(rawUrl) ?: return@withContext null
        runCatching {
            val apiUrl = "https://api.github.com/repos/${URLEncoder.encode(owner, "UTF-8")}/${URLEncoder.encode(repo, "UTF-8")}/releases?per_page=10"
            val (code, text) = httpRequest(
                urlString = apiUrl,
                headers = mapOf("Accept" to "application/vnd.github+json")
            )
            if (code !in 200..299) return@withContext null
            val arr = JSONArray(text)
            var releaseObj: JSONObject? = null
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                if (!item.optBoolean("draft", false)) {
                    releaseObj = item
                    break
                }
            }
            if (releaseObj == null) return@withContext null

            val rawTag = releaseObj.optString("tag_name").ifBlank { releaseObj.optString("name") }
            val cleanVersion = rawTag.trim().replace(Regex("^[vV](?=\\d)"), "").take(60)
            if (cleanVersion.isBlank()) return@withContext null

            val assets = releaseObj.optJSONArray("assets") ?: JSONArray()
            val apks = mutableListOf<Long>()
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name")
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    apks.add(asset.optLong("size", 0L))
                }
            }
            val sizeText = if (apks.size == 1 && apks[0] > 0L) formatBytes(apks[0]) else null
            GithubReleaseInfo(
                version = cleanVersion,
                fileSize = sizeText,
                isPrerelease = releaseObj.optBoolean("prerelease", false),
                apkCount = apks.size
            )
        }.getOrNull()
    }

    private fun parseGithubRepo(rawUrl: String): Pair<String, String>? {
        return runCatching {
            val url = URL(rawUrl.trim())
            if (url.protocol != "https") return null
            val host = url.host.lowercase()
            if (host != "github.com" && host != "www.github.com") return null
            val parts = url.path.split("/").filter { it.isNotBlank() }
            if (parts.size < 2) return null
            val owner = parts[0]
            val repo = parts[1].replace(Regex("\\.git$", RegexOption.IGNORE_CASE), "")
            val valid = Regex("^[A-Za-z0-9_.-]{1,100}$")
            if (!valid.matches(owner) || !valid.matches(repo)) return null
            owner to repo
        }.getOrNull()
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / 1048576.0
        return if (mb < 1024.0) {
            "${max(1, mb.roundToInt())} MB"
        } else {
            val gb = mb / 1024.0
            val formatted = String.format(java.util.Locale.US, "%.1f", gb).removeSuffix(".0")
            "$formatted GB"
        }
    }

    // ===== Discord & Telegram Posting =====

    private suspend fun getDiscordWebhook(docName: String, category: String): String? {
        return runCatching {
            val snap = db.collection("config").document(docName).get().await()
            val field = when (category) {
                "Jogos Android" -> "androidWebhook"
                "GoldSrc Engine" -> "goldsrcWebhook"
                "Source Engine" -> "sourceWebhook"
                "Apps Premium" -> "premiumWebhook"
                else -> return null
            }
            snap.getString(field)?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun postToDiscord(game: Game): String = withContext(Dispatchers.IO) {
        val webhook = getDiscordWebhook("discord", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = false)
            val body = JSONObject().put("embeds", JSONArray().put(embed)).toString()
            val (code, text) = httpRequest("$webhook?wait=true", method = "POST", bodyJson = body)
            if (code in 200..299) {
                val msgId = runCatching { JSONObject(text).optString("id") }.getOrDefault("")
                if (msgId.isNotBlank() && game.id.isNotBlank()) {
                    db.collection("games").document(game.id).update("discordMessageId", msgId).await()
                }
                "ok"
            } else "error"
        }.getOrDefault("error")
    }

    suspend fun editDiscordMessage(game: Game): String = withContext(Dispatchers.IO) {
        if (game.discordMessageId.isBlank()) return@withContext "no_message"
        val webhook = getDiscordWebhook("discord", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = false)
            val body = JSONObject().put("embeds", JSONArray().put(embed)).toString()
            val (code, _) = httpRequest("$webhook/messages/${game.discordMessageId}", method = "PATCH", bodyJson = body)
            if (code in 200..299) "ok" else "error"
        }.getOrDefault("error")
    }

    suspend fun postToDiscordDireto(game: Game): String = withContext(Dispatchers.IO) {
        if (game.directUrl.isBlank()) return@withContext "no_direct_url"
        val webhook = getDiscordWebhook("discordDireto", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = true)
            val body = JSONObject().put("embeds", JSONArray().put(embed)).toString()
            val (code, text) = httpRequest("$webhook?wait=true", method = "POST", bodyJson = body)
            if (code in 200..299) {
                val msgId = runCatching { JSONObject(text).optString("id") }.getOrDefault("")
                if (msgId.isNotBlank() && game.id.isNotBlank()) {
                    db.collection("games").document(game.id).update("discordDiretoMessageId", msgId).await()
                }
                "ok"
            } else "error"
        }.getOrDefault("error")
    }

    suspend fun editDiscordDiretoMessage(game: Game): String = withContext(Dispatchers.IO) {
        if (game.discordDiretoMessageId.isBlank() || game.directUrl.isBlank()) return@withContext "no_message"
        val webhook = getDiscordWebhook("discordDireto", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = true)
            val body = JSONObject().put("embeds", JSONArray().put(embed)).toString()
            val (code, _) = httpRequest("$webhook/messages/${game.discordDiretoMessageId}", method = "PATCH", bodyJson = body)
            if (code in 200..299) "ok" else "error"
        }.getOrDefault("error")
    }

    private fun buildDiscordEmbed(game: Game, directOnly: Boolean): JSONObject {
        val fields = JSONArray().apply {
            put(JSONObject().put("name", "Gênero").put("value", game.genre.ifBlank { "—" }).put("inline", true))
            put(JSONObject().put("name", "Versão").put("value", game.version.ifBlank { "—" }).put("inline", true))
            put(JSONObject().put("name", "Tamanho").put("value", game.fileSize.ifBlank { "—" }).put("inline", true))
            put(JSONObject().put("name", "Arquitetura").put("value", game.formattedArchitectures()).put("inline", true))
        }
        val isoTimestamp = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date())

        return JSONObject().apply {
            put("title", game.name.ifBlank { "Novo jogo" })
            put("url", if (directOnly) game.directUrl else game.shareUrl())
            put("description", game.description.take(300))
            put("color", if (directOnly) 0xFF7FB8 else 0xB69CFF)
            if (game.iconUrl.isNotBlank()) put("thumbnail", JSONObject().put("url", game.iconUrl))
            if (game.bannerUrl.isNotBlank()) put("image", JSONObject().put("url", game.bannerUrl))
            put("fields", fields)
            put("footer", JSONObject().put("text", if (directOnly) "New Way Community • Link Direto" else "New Way Community"))
            put("timestamp", isoTimestamp)
        }
    }

    suspend fun postToTelegram(game: Game): String = withContext(Dispatchers.IO) {
        runCatching {
            val snap = db.collection("config").document("telegram").get().await()
            val botToken = snap.getString("botToken")?.takeIf { it.isNotBlank() } ?: return@withContext "not_configured"
            val chatId = "-1004440097559"
            val imageUrl = game.bannerUrl.ifBlank { game.iconUrl }
            val threadId = when (game.category) {
                "Jogos Android" -> 77
                "GoldSrc Engine" -> 78
                "Source Engine" -> 79
                "Apps Premium" -> 80
                else -> null
            }

            val gameUrl = game.shareUrl()
            val caption = buildString {
                append("<a href=\"$gameUrl\"><b>${escapeHtml(game.name)}</b></a>\n\n")
                if (game.category.isNotBlank()) append("<b>Seção:</b> ${escapeHtml(game.category)}\n")
                if (game.genre.isNotBlank()) append("<b>Gênero:</b> ${escapeHtml(game.genre)}\n")
                if (game.devBy.isNotBlank()) append("<b>Dev by:</b> ${escapeHtml(game.devBy)}\n")
                if (game.portBy.isNotBlank()) append("<b>Port by:</b> ${escapeHtml(game.portBy)}\n")
                if (game.version.isNotBlank()) append("<b>Versão:</b> ${escapeHtml(game.version)}\n")
                if (game.fileSize.isNotBlank()) append("<b>Tamanho:</b> ${escapeHtml(game.fileSize)}\n")
                val archs = game.formattedArchitectures()
                if (archs != "—") append("<b>Arquitetura:</b> ${escapeHtml(archs)}\n")
                if (game.description.isNotBlank()) {
                    val cleanDesc = escapeHtml(game.description.trim())
                    val snippet = cleanDesc.take(300)
                    append("\n$snippet")
                    if (cleanDesc.length > 300) append("...")
                }
            }

            val replyMarkup = if (game.links.isNotEmpty()) {
                val keyboard = JSONArray()
                game.links.forEachIndexed { index, link ->
                    val btnLabel = link.name.ifBlank { if (index == 0) "Baixar APK" else "Link ${index + 1}" }
                    val btn = JSONObject().put("text", btnLabel).put("url", link.url)
                    keyboard.put(JSONArray().put(btn))
                }
                JSONObject().put("inline_keyboard", keyboard)
            } else null

            val payload = JSONObject().apply {
                put("chat_id", chatId)
                if (threadId != null) put("message_thread_id", threadId)
                put("parse_mode", "HTML")
                if (replyMarkup != null) put("reply_markup", replyMarkup)
                if (imageUrl.isNotBlank()) {
                    put("photo", imageUrl)
                    put("caption", caption)
                } else {
                    put("text", caption)
                }
            }

            val endpoint = if (imageUrl.isNotBlank()) "sendPhoto" else "sendMessage"
            val (code, _) = httpRequest(
                urlString = "https://api.telegram.org/bot$botToken/$endpoint",
                method = "POST",
                bodyJson = payload.toString()
            )
            if (code in 200..299) "ok" else "error"
        }.getOrDefault("error")
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }

    // ===== Parsing Helpers =====

    private fun extractNameList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isNotBlank()) out.add(name)
        }
        return out.distinct().sorted()
    }

    private fun parseTimestampJson(obj: JSONObject?, key: String): Long {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return 0L
        val raw = obj.opt(key)
        return when (raw) {
            is Number -> raw.toLong()
            is JSONObject -> {
                val sec = raw.optLong("seconds", raw.optLong("_seconds", 0L))
                sec * 1000L
            }
            else -> 0L
        }
    }

    private fun parseGameJson(obj: JSONObject): Game {
        val linksList = mutableListOf<GameLink>()
        val linksArr = obj.optJSONArray("links")
        if (linksArr != null) {
            for (i in 0 until linksArr.length()) {
                val lObj = linksArr.optJSONObject(i) ?: continue
                val url = lObj.optString("url").trim()
                if (url.isNotBlank()) {
                    linksList.add(GameLink(name = lObj.optString("name").trim(), url = url))
                }
            }
        }
        val archList = mutableListOf<String>()
        val archArr = obj.optJSONArray("architectures")
        if (archArr != null) {
            for (i in 0 until archArr.length()) {
                val a = archArr.optString(i).trim()
                if (a.isNotBlank()) archList.add(a)
            }
        }

        return Game(
            id = obj.optString("id"),
            name = obj.optString("name"),
            category = obj.optString("category").ifBlank { NwcConstants.SECTIONS.first() },
            genre = obj.optString("genre"),
            devBy = obj.optString("devBy"),
            portBy = obj.optString("portBy"),
            portStatus = obj.optString("portStatus"),
            version = obj.optString("version"),
            fileSize = obj.optString("fileSize"),
            architectures = archList,
            description = obj.optString("description"),
            iconUrl = obj.optString("iconUrl"),
            bannerUrl = obj.optString("bannerUrl"),
            directUrl = obj.optString("directUrl"),
            links = linksList,
            pinned = obj.optBoolean("pinned", false),
            createdAtMillis = parseTimestampJson(obj, "createdAt"),
            linksUpdatedAtMillis = parseTimestampJson(obj, "linksUpdatedAt")
        )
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
