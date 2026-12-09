package eu.kanade.tachiyomi.util.chapter

import eu.kanade.domain.chapter.model.applyFilters
import eu.kanade.tachiyomi.data.download.DownloadManager
import eu.kanade.tachiyomi.ui.manga.ChapterList
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.manga.model.Manga

/**
 * Gets next unread chapter with filters and sorting applied, after [lastRead] when given
 */
fun List<Chapter>.getNextUnread(
    manga: Manga,
    downloadedOnly: Boolean,
    downloadManager: DownloadManager,
    lastRead: Chapter? = null,
): Chapter? {
    return applyFilters(manga, downloadedOnly, downloadManager).nextUnread(manga, lastRead) { it }
}

/**
 * Gets next unread chapter with filters and sorting applied, after [lastRead] when given
 */
fun List<ChapterList.Item>.getNextUnread(manga: Manga, downloadedOnly: Boolean, lastRead: Chapter? = null): Chapter? {
    return applyFilters(manga, downloadedOnly).toList().nextUnread(manga, lastRead) { it.chapter }?.chapter
}

/**
 * [lastRead] itself while it's unfinished, else the first unread chapter past it, so chapters skipped earlier
 * don't pull the reader back; the first unread one when none comes after it.
 */
internal fun <T> List<T>.nextUnread(manga: Manga, lastRead: Chapter?, chapterOf: (T) -> Chapter): T? {
    val readingOrder = if (manga.sortDescending()) asReversed() else this
    val unread = readingOrder.filterNot { chapterOf(it).read }
    val fromLastRead = lastRead
        ?.takeIf { it.isRecognizedNumber }
        ?.let { last ->
            unread.find {
                val number = chapterOf(it).chapterNumber
                number > last.chapterNumber || (!last.read && number == last.chapterNumber)
            }
        }
    return fromLastRead ?: unread.firstOrNull()
}
