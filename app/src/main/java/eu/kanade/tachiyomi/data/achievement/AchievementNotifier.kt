package eu.kanade.tachiyomi.data.achievement

import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.appcompat.view.ContextThemeWrapper
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.base.delegate.ThemingDelegate
import eu.kanade.tachiyomi.util.system.isNightMode
import eu.kanade.tachiyomi.util.system.toast
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.domain.achievement.model.Achievement
import tachiyomi.domain.achievement.model.AchievementTier
import tachiyomi.domain.achievement.model.Achievements
import tachiyomi.domain.achievement.service.AchievementPreferences
import tachiyomi.domain.achievement.service.AchievementUnlockNotifier
import tachiyomi.domain.achievement.service.ChapterGoalPeriod
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class AchievementNotifier(
    private val context: Context,
    private val prefs: AchievementPreferences,
    private val soundPlayer: AchievementSoundPlayer,
) : AchievementUnlockNotifier {

    private val handler = Handler(Looper.getMainLooper())

    private val recentlyNotified = HashMap<String, Long>()

    override fun onUnlocked(ids: List<String>) {
        if (ids.isEmpty()) return
        if (!prefs.achievementsEnabled().get()) return

        val now = SystemClock.uptimeMillis()
        pruneRecent(now)
        val fresh = ids.filter { (now - (recentlyNotified[it] ?: 0L)) >= DEDUPE_WINDOW_MS }
            .onEach { recentlyNotified[it] = now }
        if (fresh.isEmpty()) return

        val valid = fresh.mapNotNull(Achievements::forId)
        if (valid.isEmpty()) return
        present(valid)
    }

    override fun onChapterGoalReached(period: ChapterGoalPeriod, target: Int) {
        if (!prefs.achievementsEnabled().get()) return
        handler.post {
            if (prefs.achievementToastsEnabled().get()) {
                val periodLabel = context.stringResource(period.label)
                val msg = context.stringResource(KMR.strings.achievements_goal_reached, target, periodLabel)
                runCatching { themedToastContext().toast("\uD83C\uDFAF  $msg", duration = Toast.LENGTH_LONG) }
            }
            soundPlayer.play(AchievementTier.GOLD)
        }
    }

    private fun present(valid: List<Achievement>) {
        val highest = valid.maxBy { it.tier.ordinal }
        if (valid.size > SUMMARY_THRESHOLD) {
            handler.post {
                if (prefs.achievementToastsEnabled().get()) {
                    runCatching { themedToastContext().toast(summaryText(valid), duration = Toast.LENGTH_LONG) }
                }
                soundPlayer.play(highest.tier)
            }
            return
        }

        var delayMs = 0L
        for (ach in valid) {
            handler.postDelayed(
                {
                    if (prefs.achievementToastsEnabled().get()) showToast(ach)
                    soundPlayer.play(ach.tier)
                },
                delayMs,
            )
            delayMs += TOAST_SPACING_MS
        }
    }

    private fun summaryText(valid: List<Achievement>): String {
        val shown = valid.take(SUMMARY_SHOWN)
        val remaining = valid.size - shown.size
        val titles = shown.map { context.stringResource(it.title) }.joinToString(", ")
        val text = if (remaining > 0) {
            context.stringResource(KMR.strings.achievements_toast_summary_more, valid.size, titles, remaining)
        } else {
            context.stringResource(KMR.strings.achievements_toast_summary, valid.size, titles)
        }
        return "\uD83C\uDFC6  $text"
    }

    private fun showToast(ach: Achievement) {
        val title = context.stringResource(ach.title)
        val desc = context.stringResource(ach.description)
        val shortDesc = if (desc.length > MAX_DESCRIPTION_CHARS) {
            desc.take(MAX_DESCRIPTION_CHARS - 3) + "..."
        } else {
            desc
        }
        val secretPrefix = if (ach.isSecret) {
            context.stringResource(KMR.strings.achievements_toast_secret_prefix) + " "
        } else {
            ""
        }
        val msg = "${ach.icon}  $secretPrefix$title \u2014 $shortDesc"
        runCatching { themedToastContext().toast(msg, duration = Toast.LENGTH_LONG) }
    }

    private fun pruneRecent(now: Long) {
        val cutoff = now - DEDUPE_WINDOW_MS
        recentlyNotified.entries.removeAll { it.value < cutoff }
    }

    private fun themedToastContext(): Context {
        return try {
            val uiPrefs: UiPreferences = Injekt.get()
            val night = when (uiPrefs.themeMode.get()) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> context.applicationContext.isNightMode()
            }
            val expected = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            val base = context.applicationContext
            val wrapped = ContextThemeWrapper(base, R.style.Theme_Tachiyomi)
            if (base.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != expected) {
                val overrideConf = Configuration()
                overrideConf.setTo(base.resources.configuration)
                overrideConf.uiMode = (overrideConf.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or expected
                wrapped.applyOverrideConfiguration(overrideConf)
            }
            ThemingDelegate.getThemeResIds(uiPrefs.appTheme.get(), uiPrefs.themeDarkAmoled.get())
                .forEach { wrapped.theme.applyStyle(it, true) }
            wrapped
        } catch (_: Exception) {
            context
        }
    }

    private companion object {
        const val SUMMARY_THRESHOLD = 3
        const val SUMMARY_SHOWN = 3
        const val TOAST_SPACING_MS = 900L
        const val DEDUPE_WINDOW_MS = 10_000L
        const val MAX_DESCRIPTION_CHARS = 80
    }
}
