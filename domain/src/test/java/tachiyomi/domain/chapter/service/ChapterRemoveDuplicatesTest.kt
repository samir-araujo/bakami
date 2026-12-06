package tachiyomi.domain.chapter.service

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class ChapterRemoveDuplicatesTest {

    private var nextId = 0L

    private fun chapter(number: Double, scanlator: String) =
        Chapter.create().copy(id = nextId++, chapterNumber = number, scanlator = scanlator)

    private fun List<Chapter>.labels() = map { "${it.chapterNumber} ${it.scanlator}" }

    private val chapters = listOf(
        chapter(1.0, "Vortex"),
        chapter(1.1, "QI"),
        chapter(1.2, "QI"),
        chapter(2.0, "Vortex"),
        chapter(2.0, "QI"),
        chapter(3.0, "Vortex"),
        chapter(4.0, "Vortex"),
        chapter(4.0, "QI"),
        chapter(5.0, "Vortex"),
    )

    @Test
    fun `keeps the reading scanlator and falls back to others where it lacks a chapter`() {
        val current = chapters.first { it.chapterNumber == 2.0 && it.scanlator == "QI" }

        chapters.removeDuplicates(current).labels() shouldBe listOf(
            "1.1 QI",
            "1.2 QI",
            "2.0 QI",
            "3.0 Vortex",
            "4.0 QI",
            "5.0 Vortex",
        )
    }

    @Test
    fun `lists the chosen scanlator's chapters with the missing ones from others`() {
        chapters.keepScanlator("QI").labels() shouldBe listOf(
            "1.1 QI",
            "1.2 QI",
            "2.0 QI",
            "3.0 Vortex",
            "4.0 QI",
            "5.0 Vortex",
        )
    }

    @Test
    fun `keeps side stories that share a chapter's number after the chapters`() {
        val inSourceOrder = listOf(
            chapter(1.0, "Fleur"),
            chapter(2.0, "Fleur"),
            chapter(1.0, "Fleur").copy(name = "Side Story 1"),
            chapter(2.0, "Fleur").copy(name = "Side Story 2"),
        )

        inSourceOrder.removeDuplicates(inSourceOrder.first()) shouldBe inSourceOrder
        inSourceOrder.keepScanlator("Fleur") shouldBe inSourceOrder
    }

    @Test
    fun `counts parts and copies of a chapter once`() {
        chapters.countWholeChapters() shouldBe 5
    }
}
