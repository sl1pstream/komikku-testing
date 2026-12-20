package tachiyomi.domain.achievement.service

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore

/**
 * The completion tiers are defined by tracker status. These cover the split between the
 * tracker report and the reader reaching the last chapter, and the import that re-derives the
 * counter on installs whose count older builds inflated.
 */
class AchievementManagerCompletionTest {

    private val store = FakeStore()
    private val prefs = AchievementPreferences(store)
    private val manager = AchievementManager(
        prefs = prefs,
        notifier = object : AchievementUnlockNotifier {
            override fun onUnlocked(ids: List<String>) = Unit

            override fun onChapterGoalReached(period: ChapterGoalPeriod, target: Int) = Unit
        },
        goalTracker = ChapterGoalTracker(prefs),
    )

    @Test
    fun `reading the last chapter reports only the length milestones`() {
        manager.onMangaReadToEnd(totalChapters = 250L)

        prefs.mangaFinishedCount().get() shouldBe 0L
        prefs.isUnlocked("first_manga_finished") shouldBe false
        prefs.isUnlocked("long_runner") shouldBe true
    }

    @Test
    fun `a tracker report after a reader finish still counts the title`() {
        manager.onMangaReadToEnd(totalChapters = 250L)

        manager.onMangaCompletedByTracker(mangaId = 42L, totalChapters = 250L)

        prefs.mangaFinishedCount().get() shouldBe 1L
        prefs.isUnlocked("first_manga_finished") shouldBe true
    }

    @Test
    fun `repeating a tracker report does not count the title twice`() {
        manager.onMangaCompletedByTracker(mangaId = 42L, totalChapters = 250L)
        manager.onMangaCompletedByTracker(mangaId = 42L, totalChapters = 250L)

        prefs.mangaFinishedCount().get() shouldBe 1L
    }

    // KMK -->
    @Test
    fun `a reread can count the title again after its tracker status is reopened`() {
        manager.onMangaCompletedByTracker(mangaId = 42L, totalChapters = 250L)

        manager.onMangaReopened(mangaId = 42L)
        manager.onMangaCompletedByTracker(mangaId = 42L, totalChapters = 250L)

        prefs.mangaFinishedCount().get() shouldBe 2L
    }
    // KMK <--

    // KMK -->
    @Test
    fun `high volume manga completion badges unlock at 100, 250, 500, and 1000 titles`() {
        manager.syncMangaFinished((1L..1000L).map { it to 12L })

        listOf(
            "bookworm",
            "no_life",
            "please_touch_grass",
            "i_know_a_good_therapist",
        ).forEach { id ->
            prefs.isUnlocked(id) shouldBe true
        }
    }
    // KMK <--

    @Test
    fun `the import re-derives the counter and the claims from tracker status`() {
        // What an older build left behind after counting read-to-end titles.
        prefs.setMangaFinishedCount(9L)
        prefs.claimFinishedManga(1L)
        prefs.claimFinishedManga(2L)

        manager.syncMangaFinished(listOf(42L to 250L, 77L to 12L))

        prefs.mangaFinishedCount().get() shouldBe 2L

        // A surviving stale claim would swallow the report for a title the recount no longer
        // credits, so the claims must have been replaced rather than merged.
        manager.onMangaCompletedByTracker(mangaId = 1L, totalChapters = 12L)
        prefs.mangaFinishedCount().get() shouldBe 3L
    }
}

private class FakeStore : PreferenceStore {

    private val values = mutableMapOf<String, Any?>()

    override fun getString(key: String, defaultValue: String) = FakePreference(key, defaultValue, values)

    override fun getLong(key: String, defaultValue: Long) = FakePreference(key, defaultValue, values)

    override fun getInt(key: String, defaultValue: Int) = FakePreference(key, defaultValue, values)

    override fun getFloat(key: String, defaultValue: Float) = FakePreference(key, defaultValue, values)

    override fun getBoolean(key: String, defaultValue: Boolean) = FakePreference(key, defaultValue, values)

    override fun getStringSet(key: String, defaultValue: Set<String>) = FakePreference(key, defaultValue, values)

    override fun <T> getObjectFromString(
        key: String,
        defaultValue: T,
        serializer: (T) -> String,
        deserializer: (String) -> T,
    ) = FakePreference(key, defaultValue, values)

    override fun <T> getObjectFromInt(
        key: String,
        defaultValue: T,
        serializer: (T) -> Int,
        deserializer: (Int) -> T,
    ) = FakePreference(key, defaultValue, values)

    override fun getAll(): Map<String, *> = values.toMap()
}

private class FakePreference<T>(
    private val preferenceKey: String,
    private val default: T,
    private val values: MutableMap<String, Any?>,
) : Preference<T> {

    @Suppress("UNCHECKED_CAST")
    override fun get(): T = values[preferenceKey] as T? ?: default

    override fun set(value: T) {
        values[preferenceKey] = value
    }

    override fun isSet(): Boolean = values.containsKey(preferenceKey)

    override fun delete() {
        values.remove(preferenceKey)
    }

    override fun defaultValue(): T = default

    override fun key(): String = preferenceKey

    override fun changes(): Flow<T> = emptyFlow()

    override fun stateIn(scope: CoroutineScope): StateFlow<T> = MutableStateFlow(get())
}
