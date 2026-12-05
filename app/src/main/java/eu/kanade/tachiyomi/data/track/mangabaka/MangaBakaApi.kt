package eu.kanade.tachiyomi.data.track.mangabaka

import android.net.Uri
import androidx.core.net.toUri
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.data.database.models.Track
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaItem
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaItemResult
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaItemTitle
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaLibraryItem
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaLibraryResult
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaListEntry
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaListResult
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaOAuth
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaRecommendation
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaRecommendationResult
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaSearchResult
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaUserProfile
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaUserProfileResponse
import eu.kanade.tachiyomi.data.track.mangabaka.dto.chooseBestTitle
import eu.kanade.tachiyomi.data.track.model.TrackSearch
import eu.kanade.tachiyomi.network.DELETE
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.POST
import eu.kanade.tachiyomi.network.PUT
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import eu.kanade.tachiyomi.util.PkceUtil
import eu.kanade.tachiyomi.util.lang.toLocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.Headers.Companion.headersOf
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.math.RoundingMode
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import kotlin.time.Instant
import tachiyomi.domain.track.model.Track as DomainTrack

class MangaBakaApi(
    private val trackerId: Long,
    baseClient: OkHttpClient,
    interceptor: MangaBakaInterceptor,
    private val json: Json,
) {

    private val client = baseClient.newBuilder().addInterceptor {
        it.request().newBuilder()
            .header(
                "User-Agent",
                buildString {
                    append("Bakami/v${BuildConfig.VERSION_NAME} ")
                    append("(${BuildConfig.APPLICATION_ID} ${BuildConfig.COMMIT_SHA}) ")
                    append("(Android) (https://github.com/samir-araujo/bakami)")
                },
            )
            .build()
            .let(it::proceed)
    }
        .addInterceptor(::retryWhenRateLimited)
        .build()

    private val authClient = client.newBuilder().addInterceptor(interceptor).build()

    suspend fun addLibManga(track: Track): Track {
        return withContext(Dispatchers.IO) {
            val url = "$LIBRARY_API_URL/${track.remote_id}"
            val body = buildJsonObject {
                put("is_private", track.private)
                put("state", track.toApiStatus())
                if (track.last_chapter_read > 0.0) {
                    put("progress_chapter", track.last_chapter_read)
                }
                if (track.score > 0) {
                    put("rating", track.score.toInt().coerceIn(0, 100))
                }
                if (track.started_reading_date > 0) {
                    put("start_date", track.started_reading_date.toLocalDate().toString())
                }
                if (track.finished_reading_date > 0) {
                    put("finish_date", track.finished_reading_date.toLocalDate().toString())
                }
            }
                .toString()
                .toRequestBody()

            authClient
                .newCall(POST(url, body = body, headers = headersOf("Content-Type", APP_JSON)))
                .awaitSuccess().close()

            // only returns 201 with the body { "status": 201, "data": true }, so no library ID for us
            track
        }
    }

    suspend fun deleteLibManga(track: DomainTrack) {
        withContext(Dispatchers.IO) {
            val url = "$LIBRARY_API_URL/${track.remoteId}"

            authClient
                .newCall(DELETE(url))
                .awaitSuccess().close()
        }
    }

    suspend fun findLibManga(track: Track): Track? {
        return withContext(Dispatchers.IO) {
            with(json) {
                try {
                    val url = "$LIBRARY_API_URL/${track.remote_id}"
                    val userData = authClient.newCall(GET(url))
                        .awaitSuccess()
                        .parseAs<MangaBakaListResult>()
                        .data

                    val additionalData = authClient.newCall(GET("$API_BASE_URL/v1/series/${track.remote_id}"))
                        .awaitSuccess()
                        .parseAs<MangaBakaItemResult>()
                        .data

                    userData.toTrack(track.remote_id, additionalData.chooseBestTitle())
                } catch (e: HttpException) {
                    if (e.code == 404) {
                        null
                    } else {
                        throw e
                    }
                }
            }
        }
    }

    suspend fun getLibrary(): List<MangaBakaRemoteEntry> {
        return withContext(Dispatchers.IO) {
            with(json) {
                val items = mutableListOf<MangaBakaLibraryItem>()
                // shortcut: the API serves at most 12,000 entries through paging, use /v2/my/library/changes past that
                for (page in 1..LIBRARY_MAX_PAGES) {
                    val url = "$API_BASE_URL/v2/my/library".toUri().buildUpon()
                        .appendQueryParameter("page", page.toString())
                        .appendQueryParameter("limit", LIBRARY_PAGE_SIZE.toString())
                        .build()
                    val pageItems = authClient.newCall(GET(url.toString()))
                        .awaitSuccess()
                        .parseAs<MangaBakaLibraryResult>()
                        .data
                    items += pageItems
                    if (pageItems.size < LIBRARY_PAGE_SIZE) break
                }

                // Novels have no chapters to match in manga sources, as in search
                items.filter { it.series.type != "novel" }.map { item ->
                    val series = item.series
                    MangaBakaRemoteEntry(
                        track = item.entry.toTrack(series.id, chooseBestTitle(series.id, series.titles)),
                        titles = series.titles.orEmpty(),
                        updatedAt = item.entry.updatedAt?.let { Instant.parseOrNull(it) },
                    )
                }
            }
        }
    }

    private fun MangaBakaListEntry.toTrack(seriesId: Long, seriesTitle: String): Track {
        val entry = this
        return Track.create(trackerId).apply {
            remote_id = seriesId
            title = seriesTitle
            status = entry.getStatus()
            score = entry.rating?.toDouble() ?: 0.0
            started_reading_date = parseIsoDateAsLocalStartOfDay(entry.startDate) ?: 0
            finished_reading_date = parseIsoDateAsLocalStartOfDay(entry.finishDate) ?: 0
            last_chapter_read = entry.progressChapter ?: 0.0
            private = entry.isPrivate
            tracking_url = "$BASE_URL/$seriesId"
        }
    }

    suspend fun updateLibManga(track: Track): Track {
        return withContext(Dispatchers.IO) {
            val url = "$LIBRARY_API_URL/${track.remote_id}"
            val body = buildJsonObject {
                put("state", track.toApiStatus())
                put("is_private", track.private)
                if (track.last_chapter_read > 0.0) {
                    put("progress_chapter", track.last_chapter_read)
                } else {
                    put("progress_chapter", null)
                }
                if (track.score > 0) {
                    put("rating", track.score.toInt().coerceIn(0, 100))
                } else {
                    put("rating", null)
                }
                if (track.started_reading_date > 0) {
                    put("start_date", track.started_reading_date.toLocalDate().toString())
                } else {
                    put("start_date", null)
                }
                if (track.finished_reading_date > 0) {
                    put("finish_date", track.finished_reading_date.toLocalDate().toString())
                } else {
                    put("finish_date", null)
                }
            }
                .toString()
                .toRequestBody()

            authClient
                .newCall(PUT(url, body = body, headers = headersOf("Content-Type", APP_JSON)))
                .awaitSuccess().close()

            track
        }
    }

    suspend fun search(search: String): List<TrackSearch> = searchItems(search).map { parseSearchItem(it) }

    suspend fun searchItems(search: String): List<MangaBakaItem> {
        return withContext(Dispatchers.IO) {
            val url = "$API_BASE_URL/v1/series/search".toUri().buildUpon()
                .appendQueryParameter("q", search)
                .appendQueryParameter("type_not", "novel")
                .build()
            with(json) {
                client.newCall(GET(url.toString()))
                    .awaitSuccess()
                    .parseAs<MangaBakaSearchResult>()
                    .data
            }
        }
    }

    suspend fun getRecommendations(page: Int): List<MangaBakaRecommendation> {
        return withContext(Dispatchers.IO) {
            // Same filters and page size as mangabaka.org/my/recommendations, novels included: the server re-ranks
            // with every filter, so any difference reorders the whole list
            val url = "$API_BASE_URL/v1/my/series/recommendations".toUri().buildUpon()
                .appendQueryParameter("content_rating", "safe")
                .appendQueryParameter("content_rating", "suggestive")
                .appendQueryParameter("sort_by", "relevance_desc")
                .appendQueryParameter("limit", RECOMMENDATIONS_PAGE_SIZE.toString())
                .appendQueryParameter("page", page.toString())
                .build()
            with(json) {
                authClient.newCall(GET(url.toString()))
                    .awaitSuccess()
                    .parseAs<MangaBakaRecommendationResult>()
                    .results
            }
        }
    }

    fun parseSearchItem(item: MangaBakaItem): TrackSearch {
        return TrackSearch.create(trackerId).apply {
            remote_id = item.id
            title = item.chooseBestTitle()
            summary = item.description?.trim().orEmpty()
            score = item.rating?.toBigDecimal()?.setScale(2, RoundingMode.HALF_UP)?.toDouble() ?: -1.0
            cover_url = item.cover.x250.x1.orEmpty()
            tracking_url = "$BASE_URL/${item.id}"
            start_date = item.published.startDate.orEmpty()
            publishing_status = item.status
            publishing_type = item.type.replaceFirstChar { c ->
                if (c.isLowerCase()) c.titlecase(Locale.getDefault()) else c.toString()
            }
            authors = item.authors.orEmpty()
            artists = item.artists.orEmpty()
        }
    }

    suspend fun getMangaDetails(id: Int): TrackSearch? {
        return withContext(Dispatchers.IO) {
            val url = "$API_BASE_URL/v1/series".toUri().buildUpon()
                .appendPath(id.toString())
                .build()
            with(json) {
                try {
                    authClient.newCall(GET(url.toString()))
                        .awaitSuccess()
                        .parseAs<MangaBakaItemResult>()
                        .data
                        .let { parseSearchItem(it) }
                } catch (e: HttpException) {
                    if (e.code == 404) {
                        return@with null
                    }
                    throw e
                }
            }
        }
    }

    suspend fun getCurrentUser(): MangaBakaUserProfile {
        return withContext(Dispatchers.IO) {
            with(json) {
                authClient.newCall(GET("$API_BASE_URL/v1/my/profile"))
                    .awaitSuccess()
                    .parseAs<MangaBakaUserProfileResponse>()
                    .data
            }
        }
    }

    suspend fun getAccessToken(code: String): MangaBakaOAuth {
        return withContext(Dispatchers.IO) {
            val formBody = FormBody.Builder()
                .add("client_id", CLIENT_ID)
                .add("code", code)
                .add("code_verifier", codeVerifier)
                .add("code_challenge_method", "S256")
                .add("grant_type", "authorization_code")
                .add("redirect_uri", REDIRECT_URI)
                .add("scope", SCOPES)
                .build()

            with(json) {
                client.newCall(POST("${OAUTH_URL}/token", body = formBody))
                    .awaitSuccess().parseAs()
            }
        }
    }

    fun verifyOAuthState(state: String): Boolean = state == oauthStateParam

    private fun retryWhenRateLimited(chain: Interceptor.Chain): Response {
        var response = chain.proceed(chain.request())
        repeat(RATE_LIMIT_RETRIES) {
            if (response.code != HTTP_TOO_MANY_REQUESTS) return response
            // The header comes from the server: a negative wait would crash the call, a huge one would hang it
            val waitSeconds = response.header("Retry-After")?.toLongOrNull()?.coerceIn(1, MAX_RETRY_AFTER_SECONDS)
                ?: DEFAULT_RETRY_AFTER_SECONDS
            response.close()
            Thread.sleep(waitSeconds * 1000)
            response = chain.proceed(chain.request())
        }
        return response
    }

    private fun parseIsoDateAsLocalStartOfDay(isoDate: String?): Long? {
        // The v1 API returns full ISO 8601 strings with a midnight-UTC-truncated time component, regardless of the
        // actual time of the change made.
        return isoDate
            ?.substringBefore("T")
            ?.let { LocalDate.parse(it) }
            ?.atStartOfDayIn(TimeZone.currentSystemDefault())
            ?.toEpochMilliseconds()
    }

    companion object {
        private const val CLIENT_ID = "zEZYMHXLWsLsafgbvJHXqzGvqQNOdkpo"

        private const val BASE_URL = "https://mangabaka.org"
        private const val API_BASE_URL = "https://api.mangabaka.org"
        private const val LIBRARY_API_URL = "$API_BASE_URL/v1/my/library"
        private const val OAUTH_URL = "$BASE_URL/auth/oauth2"
        private const val SCOPES = "library.read library.write offline_access openid"

        private const val REDIRECT_URI = "mihon://mangabaka-auth"

        private const val APP_JSON = "application/json"

        private const val LIBRARY_PAGE_SIZE = 100
        private const val LIBRARY_MAX_PAGES = 120
        private const val RECOMMENDATIONS_PAGE_SIZE = 24

        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val RATE_LIMIT_RETRIES = 3
        private const val DEFAULT_RETRY_AFTER_SECONDS = 10L
        private const val MAX_RETRY_AFTER_SECONDS = 60L

        private var codeVerifier: String = ""
        private var oauthStateParam: String = ""

        fun authUrl(): Uri = "$OAUTH_URL/authorize".toUri().buildUpon() //
            .appendQueryParameter("client_id", CLIENT_ID)
            .appendQueryParameter("code_challenge", getPkceS256ChallengeCode())
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("state", getOAuthStateParam())
            .build()

        fun refreshTokenRequest(token: String) = POST(
            "$OAUTH_URL/token",
            body = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("client_id", CLIENT_ID)
                .add("refresh_token", token)
                .add("redirect_uri", REDIRECT_URI)
                .build(),
        )

        private fun getOAuthStateParam(): String {
            val bytes = ByteArray(16)
            SecureRandom().nextBytes(bytes)
            oauthStateParam = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes)

            return oauthStateParam
        }

        private fun getPkceS256ChallengeCode(): String {
            // MangaBaka requires an actually conformant PKCE process, unlike MAL
            // 1. create verifier
            // 2. create challenge from verifier (S256 hash -> base64 URL encode)
            // 3. send challenge to /authorize
            // 4. send verifier for access tokens to /token
            val codes = PkceUtil.generateS256Codes()
            codeVerifier = codes.codeVerifier
            return codes.codeChallenge
        }
    }
}

/** An entry of the user's MangaBaka library, with every known title of its series. */
data class MangaBakaRemoteEntry(
    val track: Track,
    val titles: List<MangaBakaItemTitle>,
    /** When the entry last changed on MangaBaka, which is usually when its progress was last moved. */
    val updatedAt: Instant? = null,
)
