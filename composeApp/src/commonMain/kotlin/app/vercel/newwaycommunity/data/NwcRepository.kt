package app.vercel.newwaycommunity.data

import app.vercel.newwaycommunity.model.CatalogPayload
import app.vercel.newwaycommunity.model.Game
import app.vercel.newwaycommunity.model.GameLink
import app.vercel.newwaycommunity.model.GithubReleaseInfo
import app.vercel.newwaycommunity.model.NwcConstants
import app.vercel.newwaycommunity.platform.FirebaseBridge
import app.vercel.newwaycommunity.platform.createPlatformHttpClient
import app.vercel.newwaycommunity.platform.formatIsoUtcNow
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.math.max
import kotlin.math.roundToInt

class NwcRepository {

    private val http = createPlatformHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val firebase = FirebaseBridge()

    suspend fun fetchCatalogFromApi(): Result<CatalogPayload> = withContext(Dispatchers.Default) {
        runCatching {
            val resp0 = http.get("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=0") {
                header("Accept", "application/json")
            }
            if (resp0.status.value !in 200..299) error("API HTTP ${resp0.status.value}")

            var first = json.parseToJsonElement(resp0.bodyAsText()).jsonObject
            var parts = (first["parts"]?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1)
            var builtAt = first["builtAt"]?.jsonPrimitive?.longOrNull ?: 0L

            val allPartObjects = mutableListOf(first)
            if (parts > 1) {
                val rest = mutableListOf<JsonObject>()
                for (i in 1 until parts) {
                    val r = http.get("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=$i") {
                        header("Accept", "application/json")
                    }
                    if (r.status.value !in 200..299) error("API part $i HTTP ${r.status.value}")
                    rest.add(json.parseToJsonElement(r.bodyAsText()).jsonObject)
                }
                if (rest.any { (it["builtAt"]?.jsonPrimitive?.longOrNull ?: 0L) != builtAt }) {
                    val rRetry = http.get("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=0")
                    if (rRetry.status.value !in 200..299) error("API retry HTTP ${rRetry.status.value}")
                    first = json.parseToJsonElement(rRetry.bodyAsText()).jsonObject
                    parts = (first["parts"]?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1)
                    builtAt = first["builtAt"]?.jsonPrimitive?.longOrNull ?: 0L
                    allPartObjects.clear()
                    allPartObjects.add(first)
                    for (i in 1 until parts) {
                        val r = http.get("${NwcConstants.WEBSITE_BASE_URL}/api/catalog?p=$i")
                        if (r.status.value !in 200..299) error("API part $i HTTP ${r.status.value}")
                        allPartObjects.add(json.parseToJsonElement(r.bodyAsText()).jsonObject)
                    }
                } else {
                    allPartObjects.addAll(rest)
                }
            }

            val seenIds = HashSet<String>()
            val games = mutableListOf<Game>()
            for (partObj in allPartObjects) {
                val arr = partObj["games"] as? JsonArray ?: continue
                for (el in arr) {
                    val obj = el as? JsonObject ?: continue
                    val game = parseGameJson(obj)
                    if (game.id.isNotBlank() && seenIds.add(game.id)) {
                        games.add(game)
                    }
                }
            }

            CatalogPayload(
                games = sortGames(games),
                genres = extractNameList(first["genres"] as? JsonArray),
                devs = extractNameList(first["devs"] as? JsonArray),
                ports = extractNameList(first["ports"] as? JsonArray)
            )
        }
    }

    suspend fun fetchCatalogFromFirestore(): Result<CatalogPayload> = firebase.fetchCatalogFromFirestore()

    fun observeFirestoreGames(onUpdate: (List<Game>) -> Unit): () -> Unit =
        firebase.observeFirestoreGames(onUpdate)

    fun observeSuggestionCollection(collection: String, onUpdate: (List<String>) -> Unit): () -> Unit =
        firebase.observeSuggestionCollection(collection, onUpdate)

    fun sortGames(list: List<Game>): List<Game> {
        return list.sortedWith(
            compareByDescending<Game> { it.pinned }
                .thenByDescending { it.createdAtMillis }
                .thenBy { it.name.lowercase() }
        )
    }

    // ===== Admin Auth (2-Step: Keyword Gate + Email/Password -> Custom Admin Token) =====

    suspend fun requestAdminGate(keyword: String): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            val body = buildJsonObject { put("keyword", keyword) }.toString()
            val resp = http.post("${NwcConstants.WEBSITE_BASE_URL}/api/admin-gate") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            val code = resp.status.value
            val text = resp.bodyAsText()
            when (code) {
                in 200..299 -> {
                    val ticket = json.parseToJsonElement(text).jsonObject["ticket"]?.jsonPrimitive?.contentOrNull.orEmpty()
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
    ): Result<Long> = withContext(Dispatchers.Default) {
        runCatching {
            firebase.signInWithEmailAndPassword(email, password).getOrThrow()
            val idToken = firebase.currentIdToken(true) ?: error("Token indisponível.")

            val body = buildJsonObject { put("ticket", ticket) }.toString()
            val resp = http.post("${NwcConstants.WEBSITE_BASE_URL}/api/admin-unlock") {
                header("Authorization", "Bearer $idToken")
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            val code = resp.status.value
            val text = resp.bodyAsText()
            when (code) {
                in 200..299 -> {
                    val obj = json.parseToJsonElement(text).jsonObject
                    val customToken = obj["token"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val expiresAt = obj["expiresAt"]?.jsonPrimitive?.longOrNull ?: 0L
                    if (customToken.isBlank()) error("Sessão inválida.")
                    firebase.signInWithCustomToken(customToken).getOrThrow()
                    expiresAt
                }
                429 -> error("Muitas tentativas. Aguarde alguns minutos.")
                401, 403 -> error("Acesso negado. Verifique suas credenciais ou refaça a palavra-chave.")
                else -> error("Erro ao desbloquear painel ($code).")
            }
        }
    }

    suspend fun verifyAdminSession(): Boolean = withContext(Dispatchers.Default) {
        val idToken = firebase.currentIdToken(false) ?: return@withContext false
        runCatching {
            val resp = http.post("${NwcConstants.WEBSITE_BASE_URL}/api/admin-session") {
                header("Authorization", "Bearer $idToken")
                contentType(ContentType.Application.Json)
                setBody("{}")
            }
            resp.status.value in 200..299
        }.getOrDefault(false)
    }

    suspend fun logoutAdmin() = withContext(Dispatchers.Default) {
        val idToken = firebase.currentIdToken(false)
        if (idToken != null) {
            runCatching {
                http.post("${NwcConstants.WEBSITE_BASE_URL}/api/admin-logout") {
                    header("Authorization", "Bearer $idToken")
                    contentType(ContentType.Application.Json)
                    setBody("{}")
                }
            }
        }
        firebase.signOut()
    }

    suspend fun triggerCatalogRebuild() = withContext(Dispatchers.Default) {
        val idToken = firebase.currentIdToken(false) ?: return@withContext
        runCatching {
            http.post("${NwcConstants.WEBSITE_BASE_URL}/api/catalog-rebuild") {
                header("Authorization", "Bearer $idToken")
                contentType(ContentType.Application.Json)
                setBody("{}")
            }
        }
    }

    // ===== Admin CRUD =====

    suspend fun saveGame(game: Game, existing: Game?, postSocial: Boolean = true): Result<String> = withContext(Dispatchers.Default) {
        runCatching {
            val savedId = firebase.saveGame(game, existing).getOrThrow()
            if (existing != null && existing.id.isNotBlank()) {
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
            } else if (postSocial) {
                val createdGame = game.copy(id = savedId)
                runCatching { postToDiscord(createdGame) }
                runCatching { postToTelegram(createdGame) }
            }

            firebase.ensureSuggestionExists("genres", game.genre)
            firebase.ensureSuggestionExists("devs", game.devBy)
            firebase.ensureSuggestionExists("ports", game.portBy)
            triggerCatalogRebuild()
            savedId
        }
    }

    suspend fun togglePin(game: Game): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            firebase.togglePin(game).getOrThrow()
            triggerCatalogRebuild()
            Unit
        }
    }

    suspend fun deleteGame(gameId: String): Result<Unit> = withContext(Dispatchers.Default) {
        runCatching {
            firebase.deleteGame(gameId).getOrThrow()
            triggerCatalogRebuild()
            Unit
        }
    }

    // ===== GitHub Releases Auto-Fill =====

    suspend fun fetchGithubReleaseInfo(rawUrl: String): GithubReleaseInfo? = withContext(Dispatchers.Default) {
        val (owner, repo) = parseGithubRepo(rawUrl) ?: return@withContext null
        runCatching {
            val apiUrl = "https://api.github.com/repos/${owner.encodeURLParameter()}/${repo.encodeURLParameter()}/releases?per_page=10"
            val resp = http.get(apiUrl) {
                header("Accept", "application/vnd.github+json")
            }
            if (resp.status.value !in 200..299) return@withContext null
            val arr = json.parseToJsonElement(resp.bodyAsText()).jsonArray
            val releaseObj = arr
                .mapNotNull { it as? JsonObject }
                .firstOrNull { !(it["draft"]?.jsonPrimitive?.booleanOrNull ?: false) }
                ?: return@withContext null

            val rawTag = releaseObj["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                .ifBlank { releaseObj["name"]?.jsonPrimitive?.contentOrNull.orEmpty() }
            val cleanVersion = rawTag.trim().replace(Regex("^[vV](?=\\d)"), "").take(60)
            if (cleanVersion.isBlank()) return@withContext null

            val assets = releaseObj["assets"] as? JsonArray ?: JsonArray(emptyList())
            val apks = assets.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val assetName = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (assetName.endsWith(".apk", ignoreCase = true)) {
                    obj["size"]?.jsonPrimitive?.longOrNull ?: 0L
                } else null
            }
            val sizeText = if (apks.size == 1 && apks[0] > 0L) formatBytes(apks[0]) else null
            GithubReleaseInfo(
                version = cleanVersion,
                fileSize = sizeText,
                isPrerelease = releaseObj["prerelease"]?.jsonPrimitive?.booleanOrNull ?: false,
                apkCount = apks.size
            )
        }.getOrNull()
    }

    private fun parseGithubRepo(rawUrl: String): Pair<String, String>? {
        val match = Regex("""^https://(?:www\.)?github\.com/([^/]+)/([^/?#]+)""", RegexOption.IGNORE_CASE)
            .find(rawUrl.trim()) ?: return null
        val owner = match.groupValues[1]
        val repo = match.groupValues[2].replace(Regex("\\.git$", RegexOption.IGNORE_CASE), "")
        val valid = Regex("^[A-Za-z0-9_.-]{1,100}$")
        if (!valid.matches(owner) || !valid.matches(repo)) return null
        return owner to repo
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / 1048576.0
        return if (mb < 1024.0) {
            "${max(1, mb.roundToInt())} MB"
        } else {
            val gb = mb / 1024.0
            val tenths = (gb * 10.0).roundToInt()
            val whole = tenths / 10
            val frac = tenths % 10
            if (frac == 0) "$whole GB" else "$whole.$frac GB"
        }
    }

    // ===== Discord & Telegram Posting =====

    private suspend fun getDiscordWebhook(docName: String, category: String): String? {
        val field = when (category) {
            "Jogos Android" -> "androidWebhook"
            "GoldSrc Engine" -> "goldsrcWebhook"
            "Source Engine" -> "sourceWebhook"
            "Apps Premium" -> "premiumWebhook"
            else -> return null
        }
        return firebase.getConfigString(docName, field)
    }

    suspend fun postToDiscord(game: Game): String = withContext(Dispatchers.Default) {
        val webhook = getDiscordWebhook("discord", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = false)
            val body = buildJsonObject { put("embeds", buildJsonArray { add(embed) }) }.toString()
            val resp = http.post("$webhook?wait=true") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (resp.status.value in 200..299) {
                val msgId = runCatching {
                    json.parseToJsonElement(resp.bodyAsText()).jsonObject["id"]?.jsonPrimitive?.contentOrNull
                }.getOrNull().orEmpty()
                if (msgId.isNotBlank() && game.id.isNotBlank()) {
                    firebase.updateDiscordMessageId(game.id, "discordMessageId", msgId)
                }
                "ok"
            } else "error"
        }.getOrDefault("error")
    }

    suspend fun editDiscordMessage(game: Game): String = withContext(Dispatchers.Default) {
        if (game.discordMessageId.isBlank()) return@withContext "no_message"
        val webhook = getDiscordWebhook("discord", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = false)
            val body = buildJsonObject { put("embeds", buildJsonArray { add(embed) }) }.toString()
            val resp = http.patch("$webhook/messages/${game.discordMessageId}") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (resp.status.value in 200..299) "ok" else "error"
        }.getOrDefault("error")
    }

    suspend fun postToDiscordDireto(game: Game): String = withContext(Dispatchers.Default) {
        if (game.directUrl.isBlank()) return@withContext "no_direct_url"
        val webhook = getDiscordWebhook("discordDireto", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = true)
            val body = buildJsonObject { put("embeds", buildJsonArray { add(embed) }) }.toString()
            val resp = http.post("$webhook?wait=true") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (resp.status.value in 200..299) {
                val msgId = runCatching {
                    json.parseToJsonElement(resp.bodyAsText()).jsonObject["id"]?.jsonPrimitive?.contentOrNull
                }.getOrNull().orEmpty()
                if (msgId.isNotBlank() && game.id.isNotBlank()) {
                    firebase.updateDiscordMessageId(game.id, "discordDiretoMessageId", msgId)
                }
                "ok"
            } else "error"
        }.getOrDefault("error")
    }

    suspend fun editDiscordDiretoMessage(game: Game): String = withContext(Dispatchers.Default) {
        if (game.discordDiretoMessageId.isBlank() || game.directUrl.isBlank()) return@withContext "no_message"
        val webhook = getDiscordWebhook("discordDireto", game.category) ?: return@withContext "not_configured"
        runCatching {
            val embed = buildDiscordEmbed(game, directOnly = true)
            val body = buildJsonObject { put("embeds", buildJsonArray { add(embed) }) }.toString()
            val resp = http.patch("$webhook/messages/${game.discordDiretoMessageId}") {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
            if (resp.status.value in 200..299) "ok" else "error"
        }.getOrDefault("error")
    }

    private fun buildDiscordEmbed(game: Game, directOnly: Boolean): JsonObject {
        val fields = buildJsonArray {
            add(buildJsonObject { put("name", "Gênero"); put("value", game.genre.ifBlank { "—" }); put("inline", true) })
            add(buildJsonObject { put("name", "Versão"); put("value", game.version.ifBlank { "—" }); put("inline", true) })
            add(buildJsonObject { put("name", "Tamanho"); put("value", game.fileSize.ifBlank { "—" }); put("inline", true) })
            add(buildJsonObject { put("name", "Arquitetura"); put("value", game.formattedArchitectures()); put("inline", true) })
        }

        return buildJsonObject {
            put("title", game.name.ifBlank { "Novo jogo" })
            put("url", if (directOnly) game.directUrl else game.shareUrl())
            put("description", game.description.take(300))
            put("color", if (directOnly) 0xFF7FB8 else 0xB69CFF)
            if (game.iconUrl.isNotBlank()) put("thumbnail", buildJsonObject { put("url", game.iconUrl) })
            if (game.bannerUrl.isNotBlank()) put("image", buildJsonObject { put("url", game.bannerUrl) })
            put("fields", fields)
            put("footer", buildJsonObject { put("text", if (directOnly) "New Way Community • Link Direto" else "New Way Community") })
            put("timestamp", formatIsoUtcNow())
        }
    }

    suspend fun postToTelegram(game: Game): String = withContext(Dispatchers.Default) {
        runCatching {
            val botToken = firebase.getConfigString("telegram", "botToken") ?: return@withContext "not_configured"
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
                val keyboard = buildJsonArray {
                    game.links.forEachIndexed { index, link ->
                        val btnLabel = link.name.ifBlank { if (index == 0) "Baixar APK" else "Link ${index + 1}" }
                        add(buildJsonArray {
                            add(buildJsonObject {
                                put("text", btnLabel)
                                put("url", link.url)
                            })
                        })
                    }
                }
                buildJsonObject { put("inline_keyboard", keyboard) }
            } else null

            val payload = buildJsonObject {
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
            }.toString()

            val endpoint = if (imageUrl.isNotBlank()) "sendPhoto" else "sendMessage"
            val resp = http.post("https://api.telegram.org/bot$botToken/$endpoint") {
                contentType(ContentType.Application.Json)
                setBody(payload)
            }
            if (resp.status.value in 200..299) "ok" else "error"
        }.getOrDefault("error")
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }

    // ===== Parsing Helpers =====

    private fun extractNameList(arr: JsonArray?): List<String> {
        if (arr == null) return emptyList()
        return arr.mapNotNull { (it as? JsonObject)?.get("name")?.jsonPrimitive?.contentOrNull?.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }

    private fun parseTimestampJson(obj: JsonObject, key: String): Long {
        val raw = obj[key] ?: return 0L
        return when (raw) {
            is JsonPrimitive -> raw.longOrNull ?: 0L
            is JsonObject -> {
                val sec = raw["seconds"]?.jsonPrimitive?.longOrNull
                    ?: raw["_seconds"]?.jsonPrimitive?.longOrNull
                    ?: 0L
                sec * 1000L
            }
            else -> 0L
        }
    }

    private fun parseGameJson(obj: JsonObject): Game {
        val linksArr = obj["links"] as? JsonArray
        val linksList = linksArr?.mapNotNull { el ->
            val lObj = el as? JsonObject ?: return@mapNotNull null
            val url = lObj["url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (url.isBlank()) null else GameLink(
                name = lObj["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty(),
                url = url
            )
        } ?: emptyList()

        val archArr = obj["architectures"] as? JsonArray
        val archList = archArr?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf { a -> a.isNotBlank() } }
            ?: emptyList()

        return Game(
            id = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            category = obj["category"]?.jsonPrimitive?.contentOrNull?.ifBlank { NwcConstants.SECTIONS.first() }
                ?: NwcConstants.SECTIONS.first(),
            genre = obj["genre"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            devBy = obj["devBy"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            portBy = obj["portBy"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            portStatus = obj["portStatus"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            version = obj["version"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            fileSize = obj["fileSize"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            architectures = archList,
            description = obj["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            iconUrl = obj["iconUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            bannerUrl = obj["bannerUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            directUrl = obj["directUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            links = linksList,
            pinned = obj["pinned"]?.jsonPrimitive?.booleanOrNull ?: false,
            createdAtMillis = parseTimestampJson(obj, "createdAt"),
            linksUpdatedAtMillis = parseTimestampJson(obj, "linksUpdatedAt")
        )
    }
}
