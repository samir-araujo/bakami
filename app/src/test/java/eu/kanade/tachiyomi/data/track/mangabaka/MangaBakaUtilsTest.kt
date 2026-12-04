package eu.kanade.tachiyomi.data.track.mangabaka

import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaItemTitle
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class MangaBakaUtilsTest {

    @Test
    fun `searches the best title, then those in the source language, skipping ones that only differ in punctuation`() {
        val titles = listOf(
            title("ko", "천재, 세상을 읽다"),
            title("ko-Latn", "Cheonjae, Sesang-eul Ikda"),
            title("fr", "Sous les yeux du génie"),
            title("en", "The Genius Reads the World"),
            title("ko-Latn", "cheonjae sesangeul ikda"),
            title("en", "!!"),
        )

        searchTitles("Cheonjae, Sesang-eul Ikda", titles, "en") shouldBe listOf(
            "Cheonjae, Sesang-eul Ikda",
            "The Genius Reads the World",
            "천재, 세상을 읽다",
            "Sous les yeux du génie",
        )
    }

    @Test
    fun `results only relate to an entry through a significant shared word`() {
        val titles = listOf("I Was Thrown Into an Unknown Manga", "모르는 만화에 빙의했다")

        sharesWord("I was Thrown into an Unfamiliar Manhwa", titles) shouldBe true
        sharesWord("모르는 만화", titles) shouldBe true
        sharesWord("Unrivaled Spear Demon", titles) shouldBe false
        sharesWord("Thrown", listOf("Throw Into the Void")) shouldBe false
    }

    private fun title(language: String, title: String) =
        MangaBakaItemTitle(language = language, traits = emptyList(), title = title, isPrimary = false)
}
