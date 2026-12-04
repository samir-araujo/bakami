package eu.kanade.tachiyomi.data.track.mangabaka

import eu.kanade.tachiyomi.data.database.models.Track
import eu.kanade.tachiyomi.data.track.mangabaka.dto.MangaBakaItemTitle

internal fun Track.toApiStatus() = when (status) {
    MangaBaka.CONSIDERING -> "considering"
    MangaBaka.COMPLETED -> "completed"
    MangaBaka.DROPPED -> "dropped"
    MangaBaka.PAUSED -> "paused"
    MangaBaka.PLAN_TO_READ -> "plan_to_read"
    MangaBaka.READING -> "reading"
    MangaBaka.REREADING -> "rereading"
    else -> throw NotImplementedError("Unknown status: $status")
}

/** Reduces a title to its letters and digits, so titles that differ only in case or punctuation match. */
fun normalizeTitle(title: String): String = title.lowercase().filter(Char::isLetterOrDigit)

/**
 * The titles to search a source in [language] with: the best one first, then the alternative ones that differ from
 * it, those in the source's language first.
 */
fun searchTitles(bestTitle: String, titles: List<MangaBakaItemTitle>, language: String): List<String> {
    val sourceLanguage = language.substringBefore('-')
    val alternativeTitles = titles
        .sortedBy { it.language.substringBefore('-') != sourceLanguage }
        .map { it.title }
    return (listOf(bestTitle) + alternativeTitles)
        .filter { normalizeTitle(it).isNotEmpty() }
        .distinctBy(::normalizeTitle)
}

/**
 * Whether [title] has a significant word in common with one of [titles]: four or more letters for Latin script, whose
 * short words are mostly articles and prepositions, and two or more for others such as Korean.
 */
fun sharesWord(title: String, titles: List<String>): Boolean {
    val titleWords = significantWords(title)
    return titles.any { other -> significantWords(other).any { it in titleWords } }
}

private fun significantWords(title: String): Set<String> =
    title.lowercase()
        .split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { word ->
            val isLatin = word.all { it.code < 0x250 }
            word.length >= (if (isLatin) 4 else 2) && word !in COMMON_WORDS
        }
        .toSet()

// shortcut: English only, since most sources list English titles; add other languages if their results leak through
private val COMMON_WORDS = setOf("with", "from", "into", "that", "this", "your", "will", "when", "have", "after")
