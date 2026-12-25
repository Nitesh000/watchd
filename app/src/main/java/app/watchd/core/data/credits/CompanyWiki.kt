package app.watchd.core.data.credits

import app.watchd.core.network.wikipedia.WikiSummary
import app.watchd.core.network.wikipedia.WikipediaApi
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** A company's Wikipedia summary and the article it came from. */
data class WikiAbout(val text: String, val url: String)

/**
 * Finds a company's Wikipedia article by name ("Madhouse" is a disambiguation page, so it also
 * tries "Madhouse (company)"), and keeps only articles that read like a company, so a name that
 * is also an everyday word never pulls in the wrong page.
 */
@Singleton
class CompanyWiki @Inject constructor(private val api: WikipediaApi) {
    suspend fun about(name: String): WikiAbout? = withTimeoutOrNull(LOOKUP_MS) {
        candidates(name).firstNotNullOfOrNull { title ->
            runCatching { api.summary(title) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
                ?.toAbout()
        }
    }

    private companion object {
        const val LOOKUP_MS = 5_000L
    }
}

internal fun candidates(name: String): List<String> {
    val base = name.trim().replace(' ', '_')
    if (base.isEmpty()) return emptyList()
    return listOf(base, "${base}_(company)", "${base}_(studio)")
}

private val COMPANY_WORDS = listOf(
    "studio", "company", "network", "production", "animation", "film", "television", "broadcast",
    "channel", "distributor", "entertainment", "pictures", "media", "streaming", "subsidiary",
)

/** The summary, if the page is an article about a company. */
internal fun WikiSummary.toAbout(): WikiAbout? {
    val text = extract?.trim().orEmpty()
    if (type != "standard" || text.isEmpty()) return null
    val lead = "${description.orEmpty()} ${text.take(LEAD_CHARS)}".lowercase()
    if (COMPANY_WORDS.none { it in lead }) return null
    val url = contentUrls?.mobile?.page ?: contentUrls?.desktop?.page ?: return null
    return WikiAbout(text, url)
}

private const val LEAD_CHARS = 300
