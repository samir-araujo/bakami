package eu.kanade.tachiyomi.data.track.mangabaka

import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaLibraryResult
import eu.kanade.tachiyomi.data.track.mangabaka.dto.chooseBestTitle
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class MangaBakaLibraryTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `parses a v2 library page`() {
        val body = """
            {
              "status": 200,
              "pagination": { "page": 1, "limit": 100, "count": 1, "next": null, "previous": null },
              "data": [
                {
                  "entry": {
                    "id": 3477552, "series_id": 84926, "user_id": "usr", "state": "reading", "rating": 85,
                    "progress_chapter": 12, "progress_volume": null, "priority": 20, "is_private": false,
                    "start_date": "2026-10-27", "finish_date": null, "updated_at": "2026-11-03T21:14:05.123Z"
                  },
                  "lists": [],
                  "series": {
                    "id": 84926,
                    "type": "manga",
                    "titles": [
                      { "language": "ja", "traits": ["native"], "title": "ワンピース", "is_primary": false },
                      { "language": "en", "traits": ["official"], "title": "One Piece", "is_primary": true }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val item = json.decodeFromString<MangaBakaLibraryResult>(body).data.single()

        item.series.id shouldBe 84926
        item.entry.getStatus() shouldBe MangaBaka.READING
        item.entry.progressChapter shouldBe 12.0
        item.entry.rating shouldBe 85
        item.entry.updatedAt shouldBe "2026-11-03T21:14:05.123Z"
        chooseBestTitle(item.series.id, item.series.titles) shouldBe "One Piece"
    }

    @Test
    fun `normalized titles ignore case and punctuation`() {
        normalizeTitle("Kaguya-sama: Love Is War!") shouldBe normalizeTitle("kaguya sama love is war")
        normalizeTitle("?!") shouldBe ""
    }
}
