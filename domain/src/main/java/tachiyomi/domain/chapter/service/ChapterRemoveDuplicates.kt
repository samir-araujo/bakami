package tachiyomi.domain.chapter.service

import tachiyomi.domain.chapter.model.Chapter
import kotlin.math.floor

/**
 * Chapters sharing a whole number, like 12, 12.1 and 12.5, count as one chapter: the same chapter from
 * different scanlators, or one split into parts.
 */
private fun Chapter.wholeNumber(): Any = if (isRecognizedNumber) floor(chapterNumber) else id

fun List<Chapter>.countWholeChapters(): Int = distinctBy { it.wholeNumber() }.size

/**
 * Returns the chapters of [currentChapter]'s scanlator, with each chapter it lacks taken from another
 * scanlator, so reading moves on to whoever has the next chapter. Expects the list sorted ascending, and keeps
 * its order.
 */
fun List<Chapter>.removeDuplicates(currentChapter: Chapter): List<Chapter> {
    val groups = groupBy { it.wholeNumber() }.values.toList()
    val currentIndex = groups.indexOfFirst { group -> group.any { it.id == currentChapter.id } }
    val splitAt = currentIndex.coerceAtLeast(0)
    val chosen = currentChapter.scanlator

    val earlier = groups.subList(0, splitAt).asReversed().keepOneScanlator(chosen).asReversed()
    val fromCurrent = groups.subList(splitAt, groups.size).keepOneScanlator(chosen)
    return keepOnly(earlier + fromCurrent)
}

/**
 * Returns [scanlator]'s chapters, with each chapter it lacks taken from another scanlator. Expects the list sorted
 * ascending, and keeps its order.
 */
fun List<Chapter>.keepScanlator(scanlator: String?): List<Chapter> {
    val groups = groupBy { it.wholeNumber() }.values.toList()
    return keepOnly(groups.keepOneScanlator(scanlator))
}

/**
 * Grouping moves chapters that share a number but aren't next to each other, like Chapter 1 and a Side Story 1 listed
 * after the last chapter, so the kept ones are taken back in this list's order.
 */
private fun List<Chapter>.keepOnly(groups: List<List<Chapter>>): List<Chapter> {
    val keptIds = groups.flatten().mapTo(HashSet()) { it.id }
    return filter { it.id in keptIds }
}

/** Walking away from the current chapter, stays on the last fallback scanlator until [chosen] has chapters again. */
private fun List<List<Chapter>>.keepOneScanlator(chosen: String?): List<List<Chapter>> {
    var fallback = chosen
    return map { group ->
        val scanlator = listOf(chosen, fallback).firstOrNull { candidate -> group.any { it.scanlator == candidate } }
            ?: group.first().scanlator
        fallback = scanlator
        group.filter { it.scanlator == scanlator }
    }
}
