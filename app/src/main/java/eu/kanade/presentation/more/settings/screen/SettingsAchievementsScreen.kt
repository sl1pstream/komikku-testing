package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.achievement.model.Achievement
import tachiyomi.domain.achievement.model.AchievementProgress
import tachiyomi.domain.achievement.model.AchievementStats
import tachiyomi.domain.achievement.model.AchievementTier
import tachiyomi.domain.achievement.model.Achievements
import tachiyomi.domain.achievement.service.AchievementManager
import tachiyomi.domain.achievement.service.AchievementPreferences
import tachiyomi.domain.achievement.service.ChapterGoalPeriod
import tachiyomi.domain.achievement.service.ChapterGoalTracker
import tachiyomi.i18n.MR
import tachiyomi.i18n.kmk.KMR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsAchievementsScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = KMR.strings.label_achievements

    @Composable
    override fun getPreferences(): List<Preference> {
        return listOf(
            getHeader(),
            getGeneralGroup(),
            getGoalGroup(),
            getAchievementsGridGroup(),
        )
    }

    @Composable
    private fun getHeader(): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = "",
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.CustomPreference(
                    title = "",
                    content = {
                        val prefs = remember { Injekt.get<AchievementPreferences>() }
                        val unlockedIds by prefs.unlockedAchievements().collectAsState()
                        val unlockedSet = rememberUnlockedSet(unlockedIds)
                        val countableTotal = Achievements.countable.size
                        val countableUnlocked = unlockedSet.count { Achievements.forId(it)?.countsTowardsProgress == true }
                        val stats = prefs.computeStats(countableTotal)
                        AchievementsHeaderCompact(
                            stats = stats,
                            unlocked = countableUnlocked,
                            total = countableTotal,
                        )
                    },
                ),
            ),
        )
    }

    @Composable
    private fun getGeneralGroup(): Preference.PreferenceGroup {
        val prefs = remember { Injekt.get<AchievementPreferences>() }
        val manager = remember { Injekt.get<AchievementManager>() }
        val enabled by prefs.achievementsEnabled().collectAsState()
        val toastsEnabled by prefs.achievementToastsEnabled().collectAsState()
        val soundsEnabled by prefs.achievementSoundsEnabled().collectAsState()
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var showWipeFirst by remember { mutableStateOf(false) }
        var showWipeSecond by remember { mutableStateOf(false) }

        if (showWipeFirst) {
            AlertDialog(
                onDismissRequest = { showWipeFirst = false },
                title = { Text(stringResource(KMR.strings.achievements_reset_title)) },
                text = { Text(stringResource(KMR.strings.achievements_reset_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        showWipeFirst = false
                        showWipeSecond = true
                    }) { Text(stringResource(KMR.strings.achievements_continue)) }
                },
                dismissButton = {
                    TextButton(onClick = { showWipeFirst = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
        if (showWipeSecond) {
            AlertDialog(
                onDismissRequest = { showWipeSecond = false },
                title = { Text(stringResource(KMR.strings.achievements_really_sure_title)) },
                text = {
                    Text(
                        stringResource(
                            KMR.strings.achievements_really_sure_message,
                            Achievements.all.size,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showWipeSecond = false
                        scope.launch {
                            manager.wipeWithConfirmation(true, true)
                            context.toast(KMR.strings.achievements_wiped_toast)
                        }
                    }) { Text(stringResource(KMR.strings.achievements_wipe_everything)) }
                },
                dismissButton = {
                    TextButton(onClick = { showWipeSecond = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_general),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = prefs.achievementsEnabled(),
                    title = stringResource(KMR.strings.achievements_enable_title),
                    subtitle = stringResource(
                        if (enabled) {
                            KMR.strings.achievements_enabled_summary
                        } else {
                            KMR.strings.achievements_disabled_summary
                        },
                    ),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = prefs.achievementToastsEnabled(),
                    title = stringResource(KMR.strings.achievements_popups_title),
                    subtitle = stringResource(
                        if (toastsEnabled) {
                            KMR.strings.achievements_popups_on
                        } else {
                            KMR.strings.achievements_popups_off
                        },
                    ),
                    enabled = enabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = prefs.achievementSoundsEnabled(),
                    title = stringResource(KMR.strings.achievements_sounds_title),
                    subtitle = stringResource(
                        if (soundsEnabled) {
                            KMR.strings.achievements_sounds_on
                        } else {
                            KMR.strings.achievements_sounds_off
                        },
                    ),
                    enabled = enabled,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = prefs.animationsEnabled(),
                    title = stringResource(KMR.strings.achievements_animations_title),
                    subtitle = stringResource(
                        if (enabled) {
                            KMR.strings.achievements_animations_on
                        } else {
                            KMR.strings.achievements_animations_off
                        },
                    ),
                    enabled = enabled,
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(KMR.strings.achievements_wipe_data),
                    subtitle = stringResource(KMR.strings.achievements_wipe_data_summary),
                    onClick = { showWipeFirst = true },
                    enabled = enabled,
                ),
            ),
        )
    }

    @Composable
    private fun getGoalGroup(): Preference.PreferenceGroup {
        val tracker = remember { Injekt.get<ChapterGoalTracker>() }
        val prefs = remember { Injekt.get<AchievementPreferences>() }
        LaunchedEffect(Unit) {
            tracker.syncCurrentPeriod()
        }
        val enabled by prefs.achievementsEnabled().collectAsState()
        val target by prefs.goalTarget().collectAsState()
        val progress by prefs.goalProgress().collectAsState()
        val periodStored by prefs.goalPeriod().collectAsState()
        val storedPeriodKey by prefs.goalPeriodKey().collectAsState()
        val period = ChapterGoalPeriod.fromStored(periodStored)
        val currentPeriodKey = period.keyFor(java.time.LocalDate.now())
        val periodProgress = if (storedPeriodKey == currentPeriodKey) progress else 0
        val periodLabel = stringResource(period.label)
        val safeTarget = target.coerceIn(ChapterGoalTracker.MIN_TARGET, ChapterGoalTracker.MAX_TARGET)
        // KMK -->
        val safeProgress = periodProgress.coerceAtLeast(0)
        // KMK <--
        val fraction = if (safeTarget <= 0) 0f else (safeProgress.toFloat() / safeTarget).coerceIn(0f, 1f)

        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.achievements_goal_section),
            preferenceItems = persistentListOf(
                infoTextPreference(stringResource(KMR.strings.achievements_goal_period_info)),
                Preference.PreferenceItem.CustomPreference(
                    title = "",
                    content = {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(KMR.strings.achievements_goal_summary, safeTarget, periodLabel),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                )
                                Text(
                                    text = stringResource(KMR.strings.achievements_goal_progress, safeProgress, safeTarget),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = prefs.goalPeriod(),
                    entries = persistentMapOf(
                        ChapterGoalPeriod.DAY.name to stringResource(KMR.strings.achievements_goal_period_day),
                        ChapterGoalPeriod.WEEK.name to stringResource(KMR.strings.achievements_goal_period_week),
                        ChapterGoalPeriod.MONTH.name to stringResource(KMR.strings.achievements_goal_period_month),
                    ),
                    title = stringResource(KMR.strings.achievements_goal_period),
                    subtitle = "%s",
                    enabled = enabled,
                    onValueChanged = {
                        tracker.setPeriod(ChapterGoalPeriod.fromStored(it))
                        true
                    },
                ),
                Preference.PreferenceItem.SliderPreference(
                    value = safeTarget,
                    title = stringResource(KMR.strings.achievements_goal_target),
                    subtitle = stringResource(KMR.strings.achievements_goal_target),
                    valueRange = ChapterGoalTracker.MIN_TARGET..ChapterGoalTracker.MAX_TARGET,
                    enabled = enabled,
                    onValueChanged = {
                        tracker.setTarget(it)
                    },
                ),
            ),
        )
    }

    /**
     * Explains how the completion badges count, since the underlying counter comes from the
     * silent import of tracker statuses rather than from chapters read on the device.
     */
    @Composable
    private fun getCompletionNotePreference(): Preference.PreferenceItem.CustomPreference? {
        val completionBadgeTitles = listOf(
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
        ).mapNotNull { Achievements.forId(it)?.title }
        if (completionBadgeTitles.isEmpty()) return null
        val note = stringResource(
            KMR.strings.achievements_completion_badges_note,
            completionBadgeTitles.map { stringResource(it) }.joinToString(", "),
        )
        return infoTextPreference(note)
    }

    @Composable
    private fun infoTextPreference(text: String): Preference.PreferenceItem.CustomPreference {
        return Preference.PreferenceItem.CustomPreference(
            title = "",
            content = {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
                )
            },
        )
    }

    @Composable
    private fun getAchievementsGridGroup(): Preference.PreferenceGroup {
        val prefs = remember { Injekt.get<AchievementPreferences>() }
        val unlockedIds by prefs.unlockedAchievements().collectAsState()
        val unlockedSet = rememberUnlockedSet(unlockedIds)
        val animationsEnabled by prefs.animationsEnabled().collectAsState()
        val all = remember { Achievements.all }
        var animationsReady by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            delay(300)
            animationsReady = true
        }
        val canAnimate = animationsEnabled && animationsReady

        val rows = remember(all) { all.chunked(2) }

        return Preference.PreferenceGroup(
            title = stringResource(KMR.strings.achievements_all_title),
            preferenceItems = (
                listOfNotNull(getCompletionNotePreference()) + rows.mapIndexed { index, pair ->
                    Preference.PreferenceItem.CustomPreference(
                        title = "",
                        content = {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = 12.dp,
                                        end = 12.dp,
                                        top = if (index == 0) 8.dp else 4.dp,
                                        bottom = if (index == rows.lastIndex) 8.dp else 4.dp,
                                    ),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { ach ->
                                    val isUnlocked = ach.id in unlockedSet
                                    val progress = rememberTierProgress(canAnimate && isUnlocked, ach.tier)
                                    Box(modifier = Modifier.weight(1f)) {
                                        AchievementCardSimple(
                                            achievement = ach,
                                            isUnlocked = isUnlocked,
                                            animationsEnabled = canAnimate,
                                            progress = progress,
                                        )
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        },
                    )
                }
                ).toImmutableList(),
        )
    }

    @Composable
    private fun rememberUnlockedSet(raw: String): Set<String> {
        if (raw.isBlank()) return emptySet()
        return remember(raw) {
            raw.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        }
    }

    @Composable
    private fun AchievementsHeaderCompact(
        stats: AchievementStats,
        unlocked: Int,
        total: Int,
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = stringResource(KMR.strings.label_achievements), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "$unlocked/$total",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = stringResource(KMR.strings.achievements_rank_prefix, stats.rank),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                    StatChipCompact(label = stringResource(KMR.strings.achievements_stat_read), value = "${stats.organicChaptersRead}")
                    StatChipCompact(label = stringResource(KMR.strings.achievements_stat_finished), value = "${stats.mangaFinished}")
                    StatChipCompact(label = stringResource(KMR.strings.achievements_stat_library), value = "${stats.libraryCount}")
                    StatChipCompact(label = stringResource(KMR.strings.achievements_stat_hours), value = "${stats.readingTimeMinutes / 60}")
                }
            }
        }
    }

    @Composable
    private fun StatChipCompact(label: String, value: String) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = value, style = MaterialTheme.typography.titleMedium)
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    @Composable
    private fun AchievementCardSimple(
        achievement: Achievement,
        isUnlocked: Boolean,
        animationsEnabled: Boolean,
        progress: Float,
    ) {
        val prefs = remember { Injekt.get<AchievementPreferences>() }
        val hasProgress = !isUnlocked && AchievementProgress.hasProgress(achievement.id)
        val counterPref = remember(achievement.id, isUnlocked) {
            if (hasProgress) AchievementProgress.preferenceFor(achievement.id, prefs) else null
        }
        val currentCount = if (counterPref != null) {
            val state by counterPref.collectAsState()
            state
        } else {
            0L
        }
        val progressValue = if (hasProgress) {
            AchievementProgress.progressFor(achievement.id, currentCount, isUnlocked = false)
        } else {
            0f
        }
        val progressLabel = if (hasProgress) {
            AchievementProgress.labelFor(achievement.id, currentCount, isUnlocked = false)
        } else {
            null
        }
        val alpha = if (isUnlocked) 1f else 0.45f
        val tierColor = when (achievement.tier) {
            AchievementTier.BRONZE -> MaterialTheme.colorScheme.secondary
            AchievementTier.SILVER -> MaterialTheme.colorScheme.tertiary
            AchievementTier.GOLD -> MaterialTheme.colorScheme.primary
            AchievementTier.PLATINUM -> MaterialTheme.colorScheme.primary
            AchievementTier.LEGENDARY -> MaterialTheme.colorScheme.error
            AchievementTier.EXOTIC -> MaterialTheme.colorScheme.error
            AchievementTier.MYTHIC -> MaterialTheme.colorScheme.error
            AchievementTier.ULTIMATE -> MaterialTheme.colorScheme.error
        }
        val animatedModifier = if (isUnlocked && animationsEnabled) {
            when (achievement.tier) {
                AchievementTier.GOLD,
                AchievementTier.PLATINUM,
                AchievementTier.LEGENDARY,
                AchievementTier.EXOTIC,
                AchievementTier.MYTHIC,
                AchievementTier.ULTIMATE,
                -> Modifier.tierAnimatedBackground(achievement.tier, isUnlocked, achievement.isSecret, animationsEnabled, progress)
                else -> Modifier
            }
        } else {
            Modifier
        }
        val cardModifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .then(animatedModifier)
        Card(
            modifier = cardModifier,
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (animatedModifier != Modifier) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = if (isUnlocked) 2.dp else 0.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = achievement.displayIcon(isUnlocked), style = MaterialTheme.typography.titleLarge)
                Text(text = stringResource(achievement.displayTitle(isUnlocked)), style = MaterialTheme.typography.titleSmall, maxLines = 2)
                Text(
                    text = stringResource(achievement.displayDescription(isUnlocked)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                )
                Text(text = achievement.tier.name, style = MaterialTheme.typography.labelSmall, color = tierColor)
                if (hasProgress && progressLabel != null) {
                    LinearProgressIndicator(progress = { progressValue }, modifier = Modifier.fillMaxWidth().height(6.dp))
                    Text(
                        text = progressLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (achievement.isSecret) {
                    Text(
                        text = stringResource(
                            if (isUnlocked) {
                                KMR.strings.achievements_secret_unlocked
                            } else {
                                KMR.strings.achievements_secret
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
