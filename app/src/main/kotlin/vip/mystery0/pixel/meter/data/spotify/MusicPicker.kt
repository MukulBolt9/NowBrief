package com.kakao.taxi.data.spotify

import com.kakao.taxi.brief.DayPeriod

/** A track or playlist shown on the "Music for your mood" card. */
data class SpotifyPick(
    val title: String,
    val subtitle: String,
    val imageUrl: String?,
    val openUrl: String,
    val reason: String,
)

/** Where a candidate pick can come from. */
enum class MusicSource { RECENT, TOP, PLAYLISTS }

object MusicPicker {
    private val moodWords = mapOf(
        DayPeriod.MORNING to listOf("morning", "wake", "sunrise", "coffee", "energy"),
        DayPeriod.AFTERNOON to listOf("afternoon", "focus", "work", "study", "drive"),
        DayPeriod.EVENING to listOf("evening", "sunset", "dinner", "unwind", "chill"),
        DayPeriod.NIGHT to listOf("night", "sleep", "calm", "relax", "late"),
    )

    /** Order in which sources are tried when no playlist name matches the time of day. */
    fun sourceOrder(period: DayPeriod): List<MusicSource> = when (period) {
        DayPeriod.MORNING -> listOf(MusicSource.TOP, MusicSource.RECENT, MusicSource.PLAYLISTS)
        DayPeriod.AFTERNOON -> listOf(MusicSource.PLAYLISTS, MusicSource.TOP, MusicSource.RECENT)
        DayPeriod.EVENING -> listOf(MusicSource.RECENT, MusicSource.TOP, MusicSource.PLAYLISTS)
        DayPeriod.NIGHT -> listOf(MusicSource.RECENT, MusicSource.PLAYLISTS, MusicSource.TOP)
    }

    fun matchesMood(name: String, period: DayPeriod): Boolean {
        val words = name.lowercase().split(Regex("[^a-z]+"))
        return moodWords.getValue(period).any { it in words }
    }

    /**
     * Chooses one pick. [dayNumber] rotates the choice so it changes daily
     * but stays the same when the screen is reopened on the same day.
     */
    fun choose(
        period: DayPeriod,
        dayNumber: Long,
        candidates: Map<MusicSource, List<SpotifyPick>>,
    ): SpotifyPick? {
        fun rotate(list: List<SpotifyPick>) = list[Math.floorMod(dayNumber, list.size.toLong()).toInt()]

        val moodPlaylists = candidates[MusicSource.PLAYLISTS].orEmpty()
            .filter { matchesMood(it.title, period) }
        if (moodPlaylists.isNotEmpty()) return rotate(moodPlaylists)

        return sourceOrder(period)
            .firstNotNullOfOrNull { source -> candidates[source]?.takeIf { it.isNotEmpty() } }
            ?.let(::rotate)
    }
}
