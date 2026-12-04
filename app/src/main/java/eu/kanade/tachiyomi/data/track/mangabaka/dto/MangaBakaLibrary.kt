package eu.kanade.tachiyomi.data.track.mangabaka.dto

import kotlinx.serialization.Serializable

@Serializable
data class MangaBakaLibraryResult(
    val data: List<MangaBakaLibraryItem>,
)

@Serializable
data class MangaBakaLibraryItem(
    val entry: MangaBakaListEntry,
    val series: MangaBakaLibrarySeries,
)

@Serializable
data class MangaBakaLibrarySeries(
    val id: Long,
    val type: String,
    val titles: List<MangaBakaItemTitle>?,
)
