package app.watchd.core.data.credits

import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.network.tmdb.TmdbApi
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * AniList has no studio logos, so this looks the studio up on TMDB by name. Only an exact match
 * (ignoring case, punctuation and "Inc."/"Co., Ltd.") counts, so a lookalike name never borrows
 * another company's logo. Answers are kept for the session; failed lookups are tried again.
 */
@Singleton
class StudioLogos @Inject constructor(private val tmdb: TmdbApi) {
    private val found = ConcurrentHashMap<String, String>()

    suspend fun logoFor(name: String): String? {
        val key = companyKey(name)
        if (key.isEmpty()) return null
        found[key]?.let { return TmdbApi.logo(it.ifEmpty { null }) }
        val hits = withTimeoutOrNull(LOOKUP_MS) {
            runCatching { tmdb.searchCompany(name).results }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
        } ?: return null
        val path = hits.firstOrNull { it.logoPath != null && companyKey(it.name) == key }?.logoPath
        found[key] = path.orEmpty()
        return TmdbApi.logo(path)
    }

    /** [companies] with logos filled in for AniList studios, looked up side by side. */
    suspend fun withLogos(companies: List<Company>): List<Company> = coroutineScope {
        companies.map { company ->
            async {
                if (company.kind == CompanyKind.AniListStudio && company.logoUrl == null) {
                    company.copy(logoUrl = logoFor(company.name))
                } else {
                    company
                }
            }
        }.awaitAll()
    }

    private companion object {
        const val LOOKUP_MS = 2_500L
    }
}

private val LEGAL_SUFFIXES = listOf("coltd", "ltd", "inc", "corporation", "corp", "llc")

/** "MAPPA Co., Ltd." and "Mappa" compare equal; "Studio MAPPA" doesn't. */
internal fun companyKey(name: String): String {
    var key = name.lowercase().filter { it.isLetterOrDigit() }
    LEGAL_SUFFIXES.firstOrNull { key.endsWith(it) && key.length > it.length }?.let { key = key.removeSuffix(it) }
    return key
}
