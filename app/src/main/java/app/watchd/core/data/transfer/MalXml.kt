package app.watchd.core.data.transfer

enum class MalStatus(val label: String) {
    Watching("Watching"),
    Completed("Completed"),
    OnHold("On-Hold"),
    Dropped("Dropped"),
    PlanToWatch("Plan to Watch"),
}

data class MalEntry(
    val malId: Long,
    val title: String,
    val totalEpisodes: Int?,
    val watchedEpisodes: Int,
    val score: Int?,
    val status: MalStatus,
    /** The AniList id the entry was mapped from, for pushing progress to AniList. */
    val aniListId: Long? = null,
)

/** MyAnimeList's list export format, which MAL and AniList both import. */
object MalXml {
    fun write(entries: List<MalEntry>): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8" ?>""")
        appendLine("<myanimelist>")
        appendLine("  <myinfo>")
        appendLine("    <user_export_type>1</user_export_type>")
        appendLine("    <user_total_anime>${entries.size}</user_total_anime>")
        appendLine("  </myinfo>")
        entries.forEach { e ->
            appendLine("  <anime>")
            appendLine("    <series_animedb_id>${e.malId}</series_animedb_id>")
            appendLine("    <series_title><![CDATA[${e.title.replace("]]>", "]]]]><![CDATA[>")}]]></series_title>")
            appendLine("    <series_episodes>${e.totalEpisodes ?: 0}</series_episodes>")
            appendLine("    <my_watched_episodes>${e.watchedEpisodes}</my_watched_episodes>")
            appendLine("    <my_score>${e.score ?: 0}</my_score>")
            appendLine("    <my_status>${e.status.label}</my_status>")
            appendLine("    <update_on_import>1</update_on_import>")
            appendLine("  </anime>")
        }
        appendLine("</myanimelist>")
    }

    private val ANIME = Regex("<anime>(.*?)</anime>", RegexOption.DOT_MATCHES_ALL)

    private val CDATA = Regex("""<!\[CDATA\[(.*?)]]>""", RegexOption.DOT_MATCHES_ALL)

    /** A tag's text, with CDATA sections (including split ones) joined and entities decoded elsewhere. */
    private fun tag(block: String, name: String): String? {
        val raw =
            Regex("""<$name>(.*?)</$name>""", RegexOption.DOT_MATCHES_ALL).find(block)?.groupValues?.get(1)
                ?: return null
        if (!raw.contains("<![CDATA[")) return unescape(raw).trim()
        return CDATA.findAll(raw).joinToString("") { it.groupValues[1] }.trim()
    }

    private fun unescape(text: String) = text.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&apos;", "'").replace("&amp;", "&")

    /** Reads a MAL export. The file is flat, so a regex is enough and works on the JVM in tests. */
    fun read(xml: String): List<MalEntry> = ANIME.findAll(xml).mapNotNull { match ->
        val block = match.groupValues[1]
        val id = tag(block, "series_animedb_id")?.toLongOrNull() ?: return@mapNotNull null
        val status = tag(block, "my_status").orEmpty()
        MalEntry(
            malId = id,
            title = tag(block, "series_title").orEmpty(),
            totalEpisodes = tag(block, "series_episodes")?.toIntOrNull()?.takeIf { it > 0 },
            watchedEpisodes = tag(block, "my_watched_episodes")?.toIntOrNull() ?: 0,
            score = tag(block, "my_score")?.toIntOrNull()?.takeIf { it > 0 },
            status = MalStatus.entries.firstOrNull { it.label.equals(status, ignoreCase = true) } ?: MalStatus.Watching,
        )
    }.toList()
}
