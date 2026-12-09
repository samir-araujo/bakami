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
 * The first unread chapter past [lastRead], so chapters skipped earlier don't pull the reader back,
 * or the first unread one when none comes after it.
 */
internal fun <T> List<T>.nextUnread(manga: Manga, lastRead: Chapter?, chapterOf: (T) -> Chapter): T? {
    val readingOrder = if (manga.sortDescending()) asReversed() else this
    val unread = readingOrder.filterNot { chapterOf(it).read }
    val afterLastRead = lastRead
        ?.takeIf { it.isRecognizedNumber }
        ?.let { last -> unread.find { chapterOf(it).chapterNumber > last.chapterNumber } }
    return afterLastRead ?: unread.firstOrNull()
}
