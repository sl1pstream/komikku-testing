package eu.kanade.presentation.more.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue // KMK --> // KMK <--
import androidx.compose.runtime.remember // KMK --> // KMK <--
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import eu.kanade.domain.settings.service.SettingsBadgePreferences // KMK --> // KMK <--
import eu.kanade.presentation.more.settings.screen.SearchableSettings
import eu.kanade.presentation.more.settings.widget.PreferenceGroupHeader
import kotlinx.coroutines.delay
import tachiyomi.presentation.core.components.ScrollbarLazyColumn
import tachiyomi.presentation.core.util.collectAsState // KMK --> // KMK <--
import uy.kohesive.injekt.Injekt // KMK --> // KMK <--
import uy.kohesive.injekt.api.get // KMK --> // KMK <--
import java.util.Locale // KMK --> // KMK <--
import kotlin.time.Duration.Companion.seconds

/**
 * Preference Screen composable which contains a list of [Preference] items
 * @param items [Preference] items which should be displayed on the preference screen. An item can be a single [PreferenceItem] or a group ([Preference.PreferenceGroup])
 * @param modifier [Modifier] to be applied to the preferenceScreen layout
 */
@Composable
fun PreferenceScreen(
    items: List<Preference>,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    // KMK -->
    screenKey: String = "",
    // KMK <--
) {
    val state = rememberLazyListState()
    // KMK -->
    val badgePreferences = remember { Injekt.get<SettingsBadgePreferences>() }
    val badgesEnabled by badgePreferences.badgesEnabled().collectAsState()
    val badgeStyle by badgePreferences.badgeStyle().collectAsState()
    val pendingPanels by badgePreferences.pendingPanels().collectAsState()
    val groupIds = remember(items, screenKey) {
        items.filterIsInstance<Preference.PreferenceGroup>()
            .map { "$screenKey|${it.panelKey ?: it.title}" }
            .toSet()
    }
    val itemIds = remember(items, screenKey) {
        items.flatMap {
            if (it is Preference.PreferenceGroup) it.preferenceItems else listOf(it)
        }
            .filter(::isBadgeableItem)
            .map { "$screenKey|item:${it.panelKey ?: it.title}" }
            .toSet()
    }
    val locale = remember { Locale.getDefault().toLanguageTag() }
    LaunchedEffect(groupIds, itemIds, locale, screenKey) {
        badgePreferences.reconcile(screenKey, groupIds + itemIds, locale)
    }
    // KMK <--
    val highlightKey = SearchableSettings.highlightKey
    if (highlightKey != null) {
        LaunchedEffect(Unit) {
            val i = items.findHighlightedIndex(highlightKey)
            if (i >= 0) {
                delay(0.5.seconds)
                state.animateScrollToItem(i)
            }
            SearchableSettings.highlightKey = null
        }
    }

    ScrollbarLazyColumn(
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
    ) {
        items.fastForEachIndexed { i, preference ->
            when (preference) {
                // Create Preference Group
                is Preference.PreferenceGroup -> {
                    if (!preference.enabled) return@fastForEachIndexed

                    item {
                        Column {
                            PreferenceGroupHeader(
                                title = preference.title,
                                // KMK -->
                                new = badgesEnabled &&
                                    "$screenKey|${preference.panelKey ?: preference.title}" in pendingPanels &&
                                    badgePreferences.isNew("$screenKey|${preference.panelKey ?: preference.title}"),
                                badgeStyle = badgeStyle,
                                onClick = { badgePreferences.markSeen("$screenKey|${preference.panelKey ?: preference.title}") },
                                // KMK <--
                            )
                        }
                    }
                    items(preference.preferenceItems) { item ->
                        PreferenceItem(
                            item = item,
                            highlightKey = highlightKey,
                            // KMK -->
                            new = badgesEnabled && "$screenKey|item:${item.panelKey ?: item.title}" in pendingPanels &&
                                badgePreferences.isNew("$screenKey|item:${item.panelKey ?: item.title}"),
                            badgeStyle = badgeStyle,
                            onInteract = { badgePreferences.markSeen("$screenKey|item:${item.panelKey ?: item.title}") },
                            // KMK <--
                        )
                    }
                    item {
                        if (i < items.lastIndex) {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }

                // Create Preference Item
                is Preference.PreferenceItem<*, *> -> item {
                    PreferenceItem(
                        item = preference,
                        highlightKey = highlightKey,
                        // KMK -->
                        new = badgesEnabled && "$screenKey|item:${preference.panelKey ?: preference.title}" in pendingPanels &&
                            badgePreferences.isNew("$screenKey|item:${preference.panelKey ?: preference.title}"),
                        badgeStyle = badgeStyle,
                        onInteract = { badgePreferences.markSeen("$screenKey|item:${preference.panelKey ?: preference.title}") },
                        // KMK <--
                    )
                }
            }
        }
    }
}

// KMK -->
private fun isBadgeableItem(item: Preference): Boolean = when (item) {
    is Preference.PreferenceItem.TextPreference,
    is Preference.PreferenceItem.ListPreference<*>,
    is Preference.PreferenceItem.BasicListPreference,
    is Preference.PreferenceItem.SwitchPreference,
    is Preference.PreferenceItem.EditTextPreference,
    -> true
    else -> false
}
// KMK <--

private fun List<Preference>.findHighlightedIndex(highlightKey: String): Int {
    return flatMap {
        if (it is Preference.PreferenceGroup) {
            buildList<String?> {
                add(null) // Header
                addAll(it.preferenceItems.map { groupItem -> groupItem.title })
                add(null) // Spacer
            }
        } else {
            listOf(it.title)
        }
    }.indexOfFirst { it == highlightKey }
}
