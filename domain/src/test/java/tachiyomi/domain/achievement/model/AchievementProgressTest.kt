package tachiyomi.domain.achievement.model

import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.achievement.service.AchievementPreferences

class AchievementProgressTest {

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
