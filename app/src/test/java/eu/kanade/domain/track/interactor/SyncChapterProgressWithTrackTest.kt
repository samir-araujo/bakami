package eu.kanade.domain.track.interactor

import eu.kanade.tachiyomi.data.track.Tracker
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.interactor.GetChaptersByMangaId
import tachiyomi.domain.chapter.interactor.UpdateChapter
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.chapter.model.ChapterUpdate
import tachiyomi.domain.track.model.Track

class SyncChapterProgressWithTrackTest {

    private val updateChapter = mockk<UpdateChapter>(relaxed = true)
    private val getChaptersByMangaId = mockk<GetChaptersByMangaId>()
    private val tracker = mockk<Tracker>(relaxed = true) {
        every { syncsChapterProgress } returns true
    }
    private val sync = SyncChapterProgressWithTrack(updateChapter, mockk(relaxed = true), getChaptersByMangaId)

    private val remoteTrack = Track(
        id = 1, mangaId = MANGA_ID, trackerId = 11, remoteId = 2, libraryId = null, title = "",
        lastChapterRead = 2.0, totalChapters = 0, status = 1, score = 0.0, remoteUrl = "",
        startDate = null, finishDate = null, private = false,
    )

    private fun chapters(vararg read: Boolean) = read.mapIndexed { index, isRead ->
        Chapter.create().copy(id = index + 1L, mangaId = MANGA_ID, chapterNumber = index + 1.0, read = isRead)
    }

    @Test
    fun `marks chapters read up to the remote progress without pushing it back`() = runTest {
        coEvery { getChaptersByMangaId.await(MANGA_ID) } returns chapters(false, false, false)
        val updates = slot<List<ChapterUpdate>>()
        coEvery { updateChapter.awaitAll(capture(updates)) } returns Unit

        sync.await(MANGA_ID, remoteTrack, tracker)

        updates.captured.size shouldBe 2
        coVerify(exactly = 0) { val _ = tracker.update(any(), any()) }
    }

    @Test
    fun `pushes progress when local reading is ahead`() = runTest {
        coEvery { getChaptersByMangaId.await(MANGA_ID) } returns chapters(true, true, true)

        sync.await(MANGA_ID, remoteTrack, tracker)

        coVerify(exactly = 1) { val _ = tracker.update(match { it.last_chapter_read == 3.0 }, any()) }
    }

    private companion object {
        const val MANGA_ID = 7L
    }
}
