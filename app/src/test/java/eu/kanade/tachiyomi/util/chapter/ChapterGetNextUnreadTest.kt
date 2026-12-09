package eu.kanade.tachiyomi.util.chapter

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

class ChapterGetNextUnreadTest {

    private val manga = Manga.create().copy(chapterFlags = Manga.CHAPTER_SORT_ASC)

    // 1-5 read, 6-15 skipped, 16-20 read
    private val chapters = (1..25).map { number ->
        Chapter.create().copy(
            id = number.toLong(),
            chapterNumber = number.toDouble(),
            read = number <= 5 || number in 16..20,
        )
    }

    @Test
    fun `continues after the chapter read last, past skipped ones`() {
        chapters.nextUnread(manga, lastRead = chapters[19]) { it }?.id shouldBe 21L
    }

    @Test
    fun `stays on the chapter read last while it's unfinished`() {
        val halfRead = chapters.map { if (it.id == 20L) it.copy(read = false, lastPageRead = 5) else it }
        halfRead.nextUnread(manga, lastRead = halfRead[19]) { it }?.id shouldBe 20L
    }

    @Test
    fun `keeps reading order when sorted descending`() {
        val descending = Manga.create().copy(chapterFlags = Manga.CHAPTER_SORT_DESC)
        chapters.reversed().nextUnread(descending, lastRead = chapters[19]) { it }?.id shouldBe 21L
    }

    @Test
    fun `falls back to the first unread chapter when none comes after the one read last`() {
        chapters.nextUnread(manga, lastRead = chapters[24].copy(read = true)) { it }?.id shouldBe 6L
        chapters.nextUnread(manga, lastRead = null) { it }?.id shouldBe 6L
    }
}
