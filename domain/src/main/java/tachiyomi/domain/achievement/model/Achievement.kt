package tachiyomi.domain.achievement.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR

data class Achievement(
    val id: String,
    val title: StringResource,
    val description: StringResource,
    val tier: AchievementTier,
    val category: AchievementCategory = AchievementCategory.READING,
    val isSecret: Boolean = false,
    val icon: String = "\uD83C\uDFC6",
) {
    val countsTowardsProgress: Boolean get() = true

    fun displayIcon(unlocked: Boolean): String = if (isSecret && !unlocked) "\u2753" else icon

    fun displayTitle(unlocked: Boolean): StringResource = if (isSecret && !unlocked) {
        KMR.strings.achievement_secret_title
    } else {
        title
    }

    fun displayDescription(unlocked: Boolean): StringResource = if (isSecret && !unlocked) {
        KMR.strings.achievement_secret_description
    } else {
        description
    }
}

enum class AchievementTier {
    BRONZE,
    SILVER,
    GOLD,
    PLATINUM,
    LEGENDARY,
    // KMK -->
    EXOTIC,
    // KMK <--
    MYTHIC,
    ULTIMATE,
}

enum class AchievementCategory { READING, LIBRARY, TRACKER, EXPLORATION }

data class AchievementStats(
    val organicChaptersRead: Long = 0,
    val mangaFinished: Long = 0,
    val libraryCount: Long = 0,
    val totalAchievements: Int = 0,
    val unlockedCount: Int = 0,
    val secretUnlocked: Int = 0,
    val readingTimeMinutes: Long = 0,
    val backlogCount: Long = 0,
    val negativeUnlocked: Int = 0,
) {
    val rank: String
        get() = when {
            unlockedCount >= 42 && organicChaptersRead >= 10000 && mangaFinished >= 50 -> "Ultimate"
            unlockedCount >= 35 && organicChaptersRead >= 5000 && mangaFinished >= 20 -> "Mythic"
            unlockedCount >= 28 && organicChaptersRead >= 1000 && mangaFinished >= 10 -> "Legend"
            unlockedCount >= 20 && organicChaptersRead >= 500 -> "Master"
            unlockedCount >= 12 && organicChaptersRead >= 250 -> "Veteran"
            unlockedCount >= 6 -> "Explorer"
            unlockedCount >= 2 -> "Apprentice"
            else -> "Novice"
        }
}

object Achievements {
    private fun a(
        id: String,
        title: StringResource,
        description: StringResource,
        tier: AchievementTier,
        category: AchievementCategory = AchievementCategory.READING,
        isSecret: Boolean = false,
        icon: String = "\uD83C\uDFC6",
    ) = Achievement(id, title, description, tier, category, isSecret, icon)

    val all: List<Achievement> by lazy {
        listOf(
            // Reading milestones.
            a("first_chapter", KMR.strings.achievement_first_chapter_title, KMR.strings.achievement_first_chapter_desc, AchievementTier.BRONZE, icon = "\uD83C\uDF31"),
            a("twenty_five", KMR.strings.achievement_twenty_five_title, KMR.strings.achievement_twenty_five_desc, AchievementTier.BRONZE, icon = "\uD83D\uDCD7"),
            a("fifty_chapters", KMR.strings.achievement_fifty_chapters_title, KMR.strings.achievement_fifty_chapters_desc, AchievementTier.SILVER, icon = "\uD83D\uDCD8"),
            a("hundred_chapters", KMR.strings.achievement_hundred_chapters_title, KMR.strings.achievement_hundred_chapters_desc, AchievementTier.SILVER, icon = "\uD83D\uDCAF"),
            a("two_fifty", KMR.strings.achievement_two_fifty_title, KMR.strings.achievement_two_fifty_desc, AchievementTier.GOLD, icon = "\uD83D\uDCDA"),
            a("five_hundred", KMR.strings.achievement_five_hundred_title, KMR.strings.achievement_five_hundred_desc, AchievementTier.GOLD, icon = "\uD83C\uDFC3"),
            a("thousand", KMR.strings.achievement_thousand_title, KMR.strings.achievement_thousand_desc, AchievementTier.PLATINUM, icon = "\uD83D\uDC51"),
            a("two_thousand", KMR.strings.achievement_two_thousand_title, KMR.strings.achievement_two_thousand_desc, AchievementTier.LEGENDARY, icon = "\uD83D\uDC09"),
            a("five_thousand", KMR.strings.achievement_five_thousand_title, KMR.strings.achievement_five_thousand_desc, AchievementTier.LEGENDARY, icon = "\uD83C\uDF1F"),
            a("ten_thousand", KMR.strings.achievement_ten_thousand_title, KMR.strings.achievement_ten_thousand_desc, AchievementTier.MYTHIC, icon = "\uD83E\uDE78"),
            // Tempo and time of day.
            a("binge_50", KMR.strings.achievement_binge_50_title, KMR.strings.achievement_binge_50_desc, AchievementTier.GOLD, icon = "\uD83D\uDCA5"),
            a("binge_100", KMR.strings.achievement_binge_100_title, KMR.strings.achievement_binge_100_desc, AchievementTier.PLATINUM, icon = "\uD83C\uDF2A"),
            a("weekend_warrior", KMR.strings.achievement_weekend_warrior_title, KMR.strings.achievement_weekend_warrior_desc, AchievementTier.SILVER, icon = "\uD83D\uDEE1"),
            a("early_bird", KMR.strings.achievement_early_bird_title, KMR.strings.achievement_early_bird_desc, AchievementTier.BRONZE, icon = "\uD83D\uDC26"),
            a("night_owl", KMR.strings.achievement_night_owl_title, KMR.strings.achievement_night_owl_desc, AchievementTier.BRONZE, icon = "\uD83E\uDD89"),
            a("lunch_break", KMR.strings.achievement_lunch_break_title, KMR.strings.achievement_lunch_break_desc, AchievementTier.BRONZE, icon = "\uD83C\uDF71"),
            // Completion.
            a("first_manga_finished", KMR.strings.achievement_first_manga_finished_title, KMR.strings.achievement_first_manga_finished_desc, AchievementTier.SILVER, icon = "\u2705"),
            a("five_manga_finished", KMR.strings.achievement_five_manga_finished_title, KMR.strings.achievement_five_manga_finished_desc, AchievementTier.GOLD, icon = "\uD83D\uDDC3"),
            a("ten_manga_finished", KMR.strings.achievement_ten_manga_finished_title, KMR.strings.achievement_ten_manga_finished_desc, AchievementTier.PLATINUM, icon = "\uD83C\uDFC6"),
            a("twenty_manga_finished", KMR.strings.achievement_twenty_manga_finished_title, KMR.strings.achievement_twenty_manga_finished_desc, AchievementTier.PLATINUM, icon = "\uD83C\uDF96"),
            a("fifty_manga_finished", KMR.strings.achievement_fifty_manga_finished_title, KMR.strings.achievement_fifty_manga_finished_desc, AchievementTier.LEGENDARY, icon = "\uD83D\uDC51"),
            // KMK -->
            a("bookworm", KMR.strings.achievement_bookworm_title, KMR.strings.achievement_bookworm_desc, AchievementTier.LEGENDARY, icon = "\uD83D\uDCDA"),
            a("no_life", KMR.strings.achievement_no_life_title, KMR.strings.achievement_no_life_desc, AchievementTier.LEGENDARY, icon = "\uD83D\uDCBB"),
            a("please_touch_grass", KMR.strings.achievement_please_touch_grass_title, KMR.strings.achievement_please_touch_grass_desc, AchievementTier.LEGENDARY, icon = "\uD83C\uDF31"),
            a(
                "i_know_a_good_therapist",
                KMR.strings.achievement_i_know_a_good_therapist_title,
                KMR.strings.achievement_i_know_a_good_therapist_desc,
                AchievementTier.EXOTIC,
                icon = "\uD83D\uDECB",
            ),
            // KMK <--
            a("long_runner", KMR.strings.achievement_long_runner_title, KMR.strings.achievement_long_runner_desc, AchievementTier.GOLD, icon = "\uD83C\uDFD4"),
            a("ultra_long", KMR.strings.achievement_ultra_long_title, KMR.strings.achievement_ultra_long_desc, AchievementTier.MYTHIC, icon = "\uD83D\uDDFB"),
            // Library.
            a("library_1", KMR.strings.achievement_library_1_title, KMR.strings.achievement_library_1_desc, AchievementTier.BRONZE, AchievementCategory.LIBRARY, icon = "\uD83D\uDCE5"),
            a("library_25", KMR.strings.achievement_library_25_title, KMR.strings.achievement_library_25_desc, AchievementTier.SILVER, AchievementCategory.LIBRARY, icon = "\uD83D\uDCDA"),
            a("library_50", KMR.strings.achievement_library_50_title, KMR.strings.achievement_library_50_desc, AchievementTier.SILVER, AchievementCategory.LIBRARY, icon = "\uD83D\uDDC4"),
            a("library_100", KMR.strings.achievement_library_100_title, KMR.strings.achievement_library_100_desc, AchievementTier.GOLD, AchievementCategory.LIBRARY, icon = "\uD83C\uDFDB"),
            a("library_250", KMR.strings.achievement_library_250_title, KMR.strings.achievement_library_250_desc, AchievementTier.PLATINUM, AchievementCategory.LIBRARY, icon = "\uD83C\uDFDA"),
            a("library_500", KMR.strings.achievement_library_500_title, KMR.strings.achievement_library_500_desc, AchievementTier.LEGENDARY, AchievementCategory.LIBRARY, icon = "\u267E"),
            a("library_1000", KMR.strings.achievement_library_1000_title, KMR.strings.achievement_library_1000_desc, AchievementTier.MYTHIC, AchievementCategory.LIBRARY, icon = "\uD83C\uDF0C"),
            a("merge_fan", KMR.strings.achievement_merge_fan_title, KMR.strings.achievement_merge_fan_desc, AchievementTier.BRONZE, AchievementCategory.LIBRARY, icon = "\uD83D\uDD17"),
            // Trackers.
            a("tracker_connected", KMR.strings.achievement_tracker_connected_title, KMR.strings.achievement_tracker_connected_desc, AchievementTier.BRONZE, AchievementCategory.TRACKER, icon = "\uD83D\uDD0C"),
            a("tracker_two", KMR.strings.achievement_tracker_two_title, KMR.strings.achievement_tracker_two_desc, AchievementTier.BRONZE, AchievementCategory.TRACKER, icon = "\uD83D\uDD17"),
            a("tracker_three", KMR.strings.achievement_tracker_three_title, KMR.strings.achievement_tracker_three_desc, AchievementTier.SILVER, AchievementCategory.TRACKER, icon = "\u26D3"),
            a("tracker_five", KMR.strings.achievement_tracker_five_title, KMR.strings.achievement_tracker_five_desc, AchievementTier.GOLD, AchievementCategory.TRACKER, icon = "\uD83D\uDD78"),
            a("tracker_all", KMR.strings.achievement_tracker_all_title, KMR.strings.achievement_tracker_all_desc, AchievementTier.PLATINUM, AchievementCategory.TRACKER, icon = "\uD83C\uDF10"),
            a("track_score", KMR.strings.achievement_track_score_title, KMR.strings.achievement_track_score_desc, AchievementTier.BRONZE, AchievementCategory.TRACKER, icon = "\u2B50"),
            // Downloads.
            a("download_one", KMR.strings.achievement_download_one_title, KMR.strings.achievement_download_one_desc, AchievementTier.BRONZE, AchievementCategory.EXPLORATION, icon = "\u2B07"),
            a("download_ten", KMR.strings.achievement_download_ten_title, KMR.strings.achievement_download_ten_desc, AchievementTier.BRONZE, AchievementCategory.EXPLORATION, icon = "\uD83D\uDCE5"),
            a("download_hundred", KMR.strings.achievement_download_hundred_title, KMR.strings.achievement_download_hundred_desc, AchievementTier.SILVER, AchievementCategory.EXPLORATION, icon = "\uD83C\uDFD5"),
            a("download_thousand", KMR.strings.achievement_download_thousand_title, KMR.strings.achievement_download_thousand_desc, AchievementTier.GOLD, AchievementCategory.EXPLORATION, icon = "\uD83D\uDDC4"),
            // Sources.
            a("sources_five", KMR.strings.achievement_sources_five_title, KMR.strings.achievement_sources_five_desc, AchievementTier.SILVER, AchievementCategory.EXPLORATION, icon = "\uD83E\uDDED"),
            a("sources_ten", KMR.strings.achievement_sources_ten_title, KMR.strings.achievement_sources_ten_desc, AchievementTier.GOLD, AchievementCategory.EXPLORATION, icon = "\uD83D\uDEA9"),
            // Ultimate tiers.
            a("ultimate_ink_god", KMR.strings.achievement_ultimate_ink_god_title, KMR.strings.achievement_ultimate_ink_god_desc, AchievementTier.ULTIMATE, icon = "\uD83D\uDC41"),
            a("ultimate_eternal_library", KMR.strings.achievement_ultimate_eternal_library_title, KMR.strings.achievement_ultimate_eternal_library_desc, AchievementTier.ULTIMATE, AchievementCategory.LIBRARY, icon = "\uD83C\uDFDB"),
            // Extras.
            a("midnight_100", KMR.strings.achievement_midnight_100_title, KMR.strings.achievement_midnight_100_desc, AchievementTier.PLATINUM, icon = "\uD83C\uDF19"),
            a("secret_pineapple", KMR.strings.achievement_secret_pineapple_title, KMR.strings.achievement_secret_pineapple_desc, AchievementTier.BRONZE, AchievementCategory.EXPLORATION, isSecret = true, icon = "\uD83C\uDF4D"),
        )
    }

    private val byId: Map<String, Achievement> by lazy { all.associateBy { it.id } }

    fun forId(id: String) = byId[id]

    val secrets get() = all.filter { it.isSecret }
    val visible get() = all.filter { !it.isSecret }
    val countable get() = all
}
