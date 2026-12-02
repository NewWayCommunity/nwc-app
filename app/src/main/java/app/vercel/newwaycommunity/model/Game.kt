package app.vercel.newwaycommunity.model

import androidx.compose.runtime.Immutable

object NwcConstants {
    const val WEBSITE_BASE_URL = "https://newwaycommunity.vercel.app"
    const val DISCORD_INVITE_URL = "https://discord.gg/Y3yEZtpXdz"
    const val TELEGRAM_URL = "https://t.me/NewWayCommunity"
    const val MONETIZA_URL = "https://monetiza.link/ref/107939243575193274106"
    const val MONETIZA_BANNER_URL = "https://i.ibb.co/rdB3YRV/monetizalink336x280.png"
    const val NEW_BADGE_DAYS = 2L
    const val LINK_UPDATE_BADGE_DAYS = 3L

    val SECTIONS = listOf(
        "Jogos Android",
        "GoldSrc Engine",
        "Source Engine",
        "Apps Premium"
    )

    val SECTION_SHORT = mapOf(
        "Jogos Android" to "Android",
        "GoldSrc Engine" to "GoldSrc",
        "Source Engine" to "Source",
        "Apps Premium" to "Apps"
    )
}

@Immutable
data class GameLink(
    val name: String = "",
    val url: String = ""
)

@Immutable
data class ArchivedLink(
    val row: Int = 1,
    val name: String = "",
    val url: String = "",
    val archivedAt: String = ""
)

@Immutable
data class Game(
    val id: String = "",
    val name: String = "",
    val category: String = NwcConstants.SECTIONS.first(),
    val genre: String = "",
    val devBy: String = "",
    val portBy: String = "",
    val portStatus: String = "", // "", "official", "unofficial"
    val version: String = "",
    val fileSize: String = "",
    val architectures: List<String> = emptyList(), // e.g. "32", "64"
    val description: String = "",
    val iconUrl: String = "",
    val bannerUrl: String = "",
    val directUrl: String = "",
    val links: List<GameLink> = emptyList(),
    val archivedLinks: List<ArchivedLink> = emptyList(),
    val pinned: Boolean = false,
    val createdAtMillis: Long = 0L,
    val linksUpdatedAtMillis: Long = 0L,
    val discordMessageId: String = "",
    val discordDiretoMessageId: String = ""
) {
    fun isRecentlyAdded(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (createdAtMillis <= 0L) return false
        val diffDays = (nowMillis - createdAtMillis) / (1000L * 60L * 60L * 24L)
        return diffDays in 0..NwcConstants.NEW_BADGE_DAYS
    }

    fun isRecentlyLinkUpdated(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (linksUpdatedAtMillis <= 0L) return false
        val diffDays = (nowMillis - linksUpdatedAtMillis) / (1000L * 60L * 60L * 24L)
        return diffDays in 0..NwcConstants.LINK_UPDATE_BADGE_DAYS
    }

    fun formattedArchitectures(): String {
        if (architectures.isEmpty()) return "—"
        return architectures.joinToString("/") {
            it.replace(Regex("\\s*bits?", RegexOption.IGNORE_CASE), "").trim()
        } + " bits"
    }

    fun shareUrl(): String {
        val normalized = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
            .replace(Regex("[\\u0300-\\u036f]"), "")
            .lowercase(java.util.Locale.ROOT)
            .trim()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return "${NwcConstants.WEBSITE_BASE_URL}/#jogo=$normalized-$id"
    }
}

@Immutable
data class CatalogPayload(
    val games: List<Game>,
    val genres: List<String>,
    val devs: List<String>,
    val ports: List<String>
)

@Immutable
data class GithubReleaseInfo(
    val version: String,
    val fileSize: String?,
    val isPrerelease: Boolean,
    val apkCount: Int
)
