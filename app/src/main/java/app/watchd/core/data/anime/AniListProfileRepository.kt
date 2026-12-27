package app.watchd.core.data.anime

import app.watchd.core.network.anilist.AniListApi
import app.watchd.core.network.anilist.GraphQlRequest
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** The AniList profile settings Watchd can change; avatar and banner are only editable on the site. */
data class AniListProfile(
    val about: String = "",
    val titleLanguage: String = "ROMAJI",
    val staffNameLanguage: String = "ROMAJI_WESTERN",
    val scoreFormat: String = "POINT_100",
    val profileColor: String = "blue",
    val adultContent: Boolean = false,
    val airingNotifications: Boolean = true,
    val messagesFromFollowingOnly: Boolean = false,
)

/** Reads and saves the signed-in user's AniList profile settings (one request each). */
@Singleton
class AniListProfileRepository @Inject constructor(private val api: AniListApi) {
    suspend fun load(): AniListProfile {
        val response = api.batch(GraphQlRequest(QUERY))
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
        val viewer = response.data?.get("Viewer")?.jsonObject ?: throw IOException("Not signed in to AniList")
        val options = viewer["options"]?.jsonObject ?: JsonObject(emptyMap())
        val lists = viewer["mediaListOptions"]?.jsonObject ?: JsonObject(emptyMap())
        val defaults = AniListProfile()
        fun JsonObject.text(key: String) = this[key]?.takeIf { it !is kotlinx.serialization.json.JsonNull }
            ?.jsonPrimitive?.content
        fun JsonObject.flag(key: String) = this[key]?.jsonPrimitive?.booleanOrNull
        return AniListProfile(
            about = viewer.text("about").orEmpty(),
            titleLanguage = options.text("titleLanguage") ?: defaults.titleLanguage,
            staffNameLanguage = options.text("staffNameLanguage") ?: defaults.staffNameLanguage,
            scoreFormat = lists.text("scoreFormat") ?: defaults.scoreFormat,
            profileColor = options.text("profileColor") ?: defaults.profileColor,
            adultContent = options.flag("displayAdultContent") ?: defaults.adultContent,
            airingNotifications = options.flag("airingNotifications") ?: defaults.airingNotifications,
            messagesFromFollowingOnly = options.flag("restrictMessagesToFollowing")
                ?: defaults.messagesFromFollowingOnly,
        )
    }

    suspend fun save(profile: AniListProfile) {
        val variables = buildJsonObject {
            put("about", profile.about)
            put("titleLanguage", profile.titleLanguage)
            put("staffNameLanguage", profile.staffNameLanguage)
            put("scoreFormat", profile.scoreFormat)
            put("profileColor", profile.profileColor)
            put("displayAdultContent", profile.adultContent)
            put("airingNotifications", profile.airingNotifications)
            put("restrictMessagesToFollowing", profile.messagesFromFollowingOnly)
        }
        val response = api.batch(GraphQlRequest(MUTATION, variables))
        response.errors.firstOrNull()?.let { throw IOException(it.message) }
    }

    companion object {
        val TitleLanguages =
            listOf("ROMAJI", "ENGLISH", "NATIVE", "ROMAJI_STYLISED", "ENGLISH_STYLISED", "NATIVE_STYLISED")
        val StaffNameLanguages = listOf("ROMAJI_WESTERN", "ROMAJI", "NATIVE")
        val ScoreFormats = listOf("POINT_100", "POINT_10_DECIMAL", "POINT_10", "POINT_5", "POINT_3")
        val ProfileColors = listOf("blue", "purple", "pink", "orange", "red", "green", "gray")

        private val QUERY = """
            query {
              Viewer {
                about(asHtml: false)
                options {
                  titleLanguage staffNameLanguage displayAdultContent airingNotifications
                  profileColor restrictMessagesToFollowing
                }
                mediaListOptions { scoreFormat }
              }
            }
        """.trimIndent()

        private val MUTATION = """
            mutation (
              ${'$'}about: String, ${'$'}titleLanguage: UserTitleLanguage,
              ${'$'}staffNameLanguage: UserStaffNameLanguage, ${'$'}scoreFormat: ScoreFormat,
              ${'$'}profileColor: String, ${'$'}displayAdultContent: Boolean,
              ${'$'}airingNotifications: Boolean, ${'$'}restrictMessagesToFollowing: Boolean
            ) {
              UpdateUser(
                about: ${'$'}about, titleLanguage: ${'$'}titleLanguage,
                staffNameLanguage: ${'$'}staffNameLanguage, scoreFormat: ${'$'}scoreFormat,
                profileColor: ${'$'}profileColor, displayAdultContent: ${'$'}displayAdultContent,
                airingNotifications: ${'$'}airingNotifications,
                restrictMessagesToFollowing: ${'$'}restrictMessagesToFollowing
              ) { id }
            }
        """.trimIndent()
    }
}
