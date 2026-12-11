package tachiyomi.domain.achievement.model

import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.achievement.service.AchievementPreferences

/**
 * Per-achievement numeric progress, kept next to the unlock thresholds so the
 * settings cards and the manager read the same numbers.
 */
object AchievementProgress {

    private val thresholds: Map<String, Long> = mapOf(
        // Organic reading.
        "first_chapter" to 1,
        "twenty_five" to 25,
        "fifty_chapters" to 50,
        "hundred_chapters" to 100,
        "two_fifty" to 250,
        "five_hundred" to 500,
        "thousand" to 1000,
        "two_thousand" to 2000,
        "five_thousand" to 5000,
        "ten_thousand" to 10000,
        "ultimate_ink_god" to 20000,
        // Finished manga.
        "first_manga_finished" to 1,
        "five_manga_finished" to 5,
        "ten_manga_finished" to 10,
        "twenty_manga_finished" to 20,
        "fifty_manga_finished" to 50,
        // KMK -->
        "bookworm" to 100,
        "no_life" to 250,
        "please_touch_grass" to 500,
        "i_know_a_good_therapist" to 1000,
        // KMK <--
        // Library.
        "library_1" to 1,
        "library_25" to 25,
        "library_50" to 50,
        "library_100" to 100,
        "library_250" to 250,
        "library_500" to 500,
        "library_1000" to 1000,
        "ultimate_eternal_library" to 2000,
        // Day-scoped counters.
        "binge_50" to 50,
        "binge_100" to 100,
        "night_owl" to 10,
        "midnight_100" to 100,
        "weekend_warrior" to 20,
        // Counters.
        "download_one" to 1,
        "download_ten" to 10,
        "download_hundred" to 100,
        "download_thousand" to 1000,
        "sources_five" to 5,
        "sources_ten" to 10,
        // Trackers.
        "tracker_connected" to 1,
        "tracker_two" to 2,
        "tracker_three" to 3,
        "tracker_five" to 5,
        "tracker_all" to 8,
    )

    private val organicIds = setOf(
        "first_chapter", "twenty_five", "fifty_chapters", "hundred_chapters",
        "two_fifty", "five_hundred", "thousand", "two_thousand", "five_thousand",
        "ten_thousand", "ultimate_ink_god",
    )

    private val finishedIds = setOf(
        "first_manga_finished",
        "five_manga_finished",
        "ten_manga_finished",
        "twenty_manga_finished",
        "fifty_manga_finished",
        // KMK -->
        "bookworm",
        "no_life",
        "please_touch_grass",
        "i_know_a_good_therapist",
        // KMK <--
    )

    private val libraryIds = setOf(
        "library_1",
        "library_25",
        "library_50",
        "library_100",
        "library_250",
        "library_500",
        "library_1000",
        "ultimate_eternal_library",
    )

    private val downloadIds = setOf(
        "download_one",
        "download_ten",
        "download_hundred",
        "download_thousand",
    )

    private val sourceIds = setOf("sources_five", "sources_ten")

    private val trackerIds = setOf(
        "tracker_connected",
        "tracker_two",
        "tracker_three",
        "tracker_five",
        "tracker_all",
    )

    fun thresholdFor(id: String): Long? = thresholds[id]

    fun preferenceFor(id: String, prefs: AchievementPreferences): Preference<Long>? = when (id) {
        in organicIds -> prefs.organicChaptersRead()
        in finishedIds -> prefs.mangaFinishedCount()
        in libraryIds -> prefs.libraryMangaCount()
        in downloadIds -> prefs.counter("downloads")
        in sourceIds -> prefs.counter("sources")
        in trackerIds -> prefs.trackerCount()
        "binge_50", "binge_100" -> prefs.dailyCounter("binge")
        "night_owl" -> prefs.dailyCounter("after_midnight_reads")
        "midnight_100" -> prefs.dailyCounter("midnight_reads")
        "weekend_warrior" -> prefs.weekendReadCount()
        else -> null
    }

    fun currentFor(id: String, prefs: AchievementPreferences): Long =
        (preferenceFor(id, prefs)?.get() ?: 0L).coerceAtLeast(0L)

    fun progressFor(id: String, current: Long, isUnlocked: Boolean): Float {
        if (isUnlocked) return 1f
        val target = thresholdFor(id) ?: return 0f
        if (target <= 0) return 0f
        return (current.coerceAtLeast(0L).toFloat() / target.toFloat()).coerceIn(0f, 1f)
    }

    fun labelFor(id: String, current: Long, isUnlocked: Boolean): String? {
        val target = thresholdFor(id) ?: return null
        if (isUnlocked) return "$target/$target"
        return "${current.coerceAtLeast(0L).coerceAtMost(target)}/$target"
    }

    fun progressFor(id: String, prefs: AchievementPreferences): Float =
        progressFor(id, currentFor(id, prefs), prefs.isUnlocked(id))

    fun labelFor(id: String, prefs: AchievementPreferences): String? =
        labelFor(id, currentFor(id, prefs), prefs.isUnlocked(id))

    fun hasProgress(id: String): Boolean = thresholds.containsKey(id)
}
