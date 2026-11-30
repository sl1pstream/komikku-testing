// KMK -->
package eu.kanade.domain.settings.service

import tachiyomi.core.common.preference.PreferenceStore

class SettingsBadgePreferences(
    private val preferenceStore: PreferenceStore,
) {
    companion object {
        const val STYLE_DOT = 0
        const val STYLE_PILL = 1

        private const val SCHEMA_VERSION = 4

        private val APPEARANCE_SCREEN = "eu.kanade.presentation.more.settings.screen.SettingsAppearanceScreen"
        private val BROWSE_SCREEN = "eu.kanade.presentation.more.settings.screen.SettingsBrowseScreen"
        private val TRACKING_SCREEN = "eu.kanade.presentation.more.settings.screen.SettingsTrackingScreen"

        private val NEW_FEATURE_PARENTS = setOf(APPEARANCE_SCREEN, BROWSE_SCREEN, TRACKING_SCREEN)

        private val NEW_CHILD_IDS = setOf(
            "$APPEARANCE_SCREEN|New feature badges",
            "$APPEARANCE_SCREEN|item:Show new badges",
            "$APPEARANCE_SCREEN|item:Badge style",
            "$BROWSE_SCREEN|item:Dummy browse toggle",
            "$TRACKING_SCREEN|Tracker order",
            "$TRACKING_SCREEN|item:Dummy tracker order feature",
        )
    }

    fun badgesEnabled() = preferenceStore.getBoolean("settings_badge_enabled", true)

    fun badgeStyle() = preferenceStore.getInt("settings_badge_style", STYLE_DOT)

    private val baselinePanels = preferenceStore.getStringSet("settings_badge_baseline", emptySet())
    private val initializedScreens = preferenceStore.getStringSet("settings_badge_screens", emptySet())
    private val pendingPanels = preferenceStore.getStringSet("settings_badge_pending", emptySet())
    private val pendingParents = preferenceStore.getStringSet("settings_badge_pending_parents", emptySet())
    private val seenPanels = preferenceStore.getStringSet("settings_badge_seen", emptySet())
    private val baselineLocale = preferenceStore.getString("settings_badge_locale", "")
    private val schemaVersion = preferenceStore.getInt("settings_badge_schema", 0)

    fun pendingPanels() = pendingPanels

    fun pendingParents() = pendingParents

    fun isNew(id: String): Boolean = id in pendingPanels.get() && id !in seenPanels.get()

    /** True while any group or item inside this settings screen still has an unseen badge. */
    fun hasUnseenChildren(screenKey: String): Boolean {
        val prefix = "$screenKey|"
        return pendingPanels.get().any { it.startsWith(prefix) && isNew(it) }
    }

    /** Parent badge is seeded on upgrade and survives until its children are all seen. */
    fun hasAggregatedBadge(screenKey: String): Boolean =
        screenKey in pendingParents.get() || hasUnseenChildren(screenKey)

    fun markSeen(id: String) {
        seenPanels.set(seenPanels.get() + id)
        pendingPanels.set(pendingPanels.get() - id)

        val screenKey = id.substringBefore("|")
        if (screenKey != id && screenKey !in pendingPanels.get().filter { it.startsWith("$screenKey|") }) {
            pendingParents.set(pendingParents.get() - screenKey)
        }
    }

    /**
     * Compares the panels currently shown by one settings screen with the baseline saved
     * for that screen. The first observation seeds the baseline (fresh-install behavior);
     * later observations add newly appeared IDs to the pending set.
     */
    fun reconcile(screenKey: String, currentIds: Set<String>, locale: String) {
        if (schemaVersion.get() != SCHEMA_VERSION) {
            val upgrading = schemaVersion.get() != 0
            baselinePanels.set(emptySet())
            initializedScreens.set(emptySet())
            pendingPanels.set(if (upgrading) NEW_CHILD_IDS else emptySet())
            pendingParents.set(if (upgrading) NEW_FEATURE_PARENTS else emptySet())
            schemaVersion.set(SCHEMA_VERSION)
        }

        if (baselineLocale.get() != locale) {
            baselinePanels.set(emptySet())
            initializedScreens.set(emptySet())
            pendingPanels.set(emptySet())
            baselineLocale.set(locale)
        }

        if (screenKey !in initializedScreens.get()) {
            baselinePanels.set(baselinePanels.get() + currentIds)
            initializedScreens.set(initializedScreens.get() + screenKey)
            return
        }

        val newIds = currentIds - baselinePanels.get()
        if (newIds.isNotEmpty()) {
            pendingPanels.set(pendingPanels.get() + newIds)
            baselinePanels.set(baselinePanels.get() + newIds)
        }
    }
}
// KMK <--
