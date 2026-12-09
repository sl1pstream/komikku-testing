package tachiyomi.domain.achievement.model

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.achievement.service.AchievementPreferences

class AchievementProgressTest {

    // KMK -->
    @Test
    fun `new high volume completion badges have thresholds and tiers`() {
        listOf(
            "bookworm" to 100L,
            "no_life" to 250L,
            "please_touch_grass" to 500L,
            "i_know_a_good_therapist" to 1000L,
        ).forEach { (id, target) ->
            AchievementProgress.thresholdFor(id) shouldBe target
        }

        Achievements.forId("bookworm")?.tier shouldBe AchievementTier.LEGENDARY
        Achievements.forId("no_life")?.tier shouldBe AchievementTier.LEGENDARY
        Achievements.forId("please_touch_grass")?.tier shouldBe AchievementTier.LEGENDARY
        Achievements.forId("i_know_a_good_therapist")?.tier shouldBe AchievementTier.EXOTIC
    }
    // KMK <--

    @Test
    fun `download progress resolves downloads counter preference and formats live values`() {
        val downloadsPref = mockk<Preference<Long>>()
        val prefs = mockk<AchievementPreferences> {
            every { counter("downloads") } returns downloadsPref
        }

        AchievementProgress.preferenceFor("download_hundred", prefs) shouldBe downloadsPref
        AchievementProgress.progressFor("download_hundred", current = 25L, isUnlocked = false) shouldBe 0.25f
        AchievementProgress.labelFor("download_hundred", current = 25L, isUnlocked = false) shouldBe "25/100"
        AchievementProgress.labelFor("download_hundred", current = 25L, isUnlocked = true) shouldBe "100/100"
    }
}
