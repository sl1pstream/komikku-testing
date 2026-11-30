package eu.kanade.presentation.more.settings

import androidx.annotation.IntRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import eu.kanade.tachiyomi.data.connections.ConnectionsService
import eu.kanade.tachiyomi.data.track.Tracker
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.core.common.preference.Preference as PreferenceData

sealed class Preference {
    abstract val title: String
    abstract val enabled: Boolean

    // KMK -->
    /** Stable, locale-independent identifier used by the "new feature" badges. */
    open val panelKey: String? get() = null
    // KMK <--

    sealed class PreferenceItem<T, R> : Preference() {
        // SY -->
        abstract val subtitle: CharSequence?
        // SY <--

        abstract val icon: ImageVector?
        abstract val onValueChanged: suspend (value: T) -> R

        /**
         * A basic [PreferenceItem] that only displays texts.
         */
        data class TextPreference(
            override val title: String,
            override val subtitle: CharSequence? = null,
            override val enabled: Boolean = true,
            val widget: @Composable (() -> Unit)? = null,
            val onClick: (() -> Unit)? = null,
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<String, Unit>() {
            override val icon: ImageVector? = null
            override val onValueChanged: suspend (value: String) -> Unit = {}
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        /**
         * A [PreferenceItem] that provides a two-state toggleable option.
         */
        data class SwitchPreference(
            val preference: PreferenceData<Boolean>,
            override val title: String,
            override val subtitle: CharSequence? = null,
            override val enabled: Boolean = true,
            override val onValueChanged: suspend (value: Boolean) -> Boolean = { true },
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<Boolean, Boolean>() {
            override val icon: ImageVector? = null
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        /**
         * A [PreferenceItem] that provides a slider to select an integer number.
         */
        data class SliderPreference(
            val value: Int,
            override val title: String,
            override val subtitle: String? = null,
            val valueString: String? = null,
            val valueRange: IntProgression = 0..1,
            @IntRange(from = 0) val steps: Int = with(valueRange) { (last - first) - 1 },
            override val enabled: Boolean = true,
            override val onValueChanged: suspend (value: Int) -> Unit = {},
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<Int, Unit>() {
            override val icon: ImageVector? = null
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        /**
         * A [PreferenceItem] that displays a list of entries as a dialog.
         */
        @Suppress("UNCHECKED_CAST")
        data class ListPreference<T>(
            val preference: PreferenceData<T>,
            val entries: ImmutableMap<T, String>,
            override val title: String,
            override val subtitle: String? = "%s",
            val subtitleProvider: @Composable (value: T, entries: ImmutableMap<T, String>) -> String? =
                { v, e -> subtitle?.format(e[v]) },
            override val icon: ImageVector? = null,
            override val enabled: Boolean = true,
            override val onValueChanged: suspend (value: T) -> Boolean = { true },
            // KMK -->
            val footer: String? = null,
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<T, Boolean>() {
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
            internal fun internalSet(value: Any) = preference.set(value as T)
            internal suspend fun internalOnValueChanged(value: Any) = onValueChanged(value as T)

            @Composable
            internal fun internalSubtitleProvider(value: Any?, entries: ImmutableMap<out Any?, String>) =
                subtitleProvider(value as T, entries as ImmutableMap<T, String>)
        }

        /**
         * [ListPreference] but with no connection to a [PreferenceData]
         */
        data class BasicListPreference(
            val value: String,
            val entries: ImmutableMap<String, String>,
            override val title: String,
            override val subtitle: String? = "%s",
            val subtitleProvider: @Composable (value: String, entries: ImmutableMap<String, String>) -> String? =
                { v, e -> subtitle?.format(e[v]) },
            override val icon: ImageVector? = null,
            override val enabled: Boolean = true,
            override val onValueChanged: suspend (value: String) -> Unit = {},
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<String, Unit>() {
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        /**
         * A [PreferenceItem] that displays a list of entries as a dialog.
         * Multiple entries can be selected at the same time.
         */
        data class MultiSelectListPreference(
            val preference: PreferenceData<Set<String>>,
            val entries: ImmutableMap<String, String>,
            override val title: String,
            override val subtitle: String? = "%s",
            val subtitleProvider: @Composable (value: Set<String>, entries: ImmutableMap<String, String>) -> String? =
                { v, e ->
                    val combined = remember(v, e) {
                        v.mapNotNull { e[it] }
                            .joinToString()
                            .takeUnless { it.isBlank() }
                    }
                        ?: stringResource(MR.strings.none)
                    subtitle?.format(combined)
                },
            override val icon: ImageVector? = null,
            override val enabled: Boolean = true,
            override val onValueChanged: suspend (value: Set<String>) -> Boolean = { true },
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<Set<String>, Boolean>() {
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        /**
         * A [PreferenceItem] that shows a EditText in the dialog.
         */
        data class EditTextPreference(
            val preference: PreferenceData<String>,
            override val title: String,
            override val subtitle: String? = "%s",
            override val enabled: Boolean = true,
            override val onValueChanged: suspend (value: String) -> Boolean = { true },
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<String, Boolean>() {
            override val icon: ImageVector? = null
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        /**
         * A [PreferenceItem] for individual tracker.
         */
        data class TrackerPreference(
            val tracker: Tracker,
            val login: () -> Unit,
            val logout: () -> Unit,
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<String, Unit>() {
            override val title: String = ""
            override val enabled: Boolean = true
            override val subtitle: String? = null
            override val icon: ImageVector? = null
            override val onValueChanged: suspend (value: String) -> Unit = {}
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        // AM (CONNECTIONS) -->
        /**
         * A [PreferenceItem] for individual connections service.
         */
        data class ConnectionPreference(
            val service: ConnectionsService,
            override val title: String,
            val login: () -> Unit,
            val openSettings: () -> Unit,
            override val subtitle: String? = null,
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<String, Unit>() {
            override val enabled: Boolean = true
            override val icon: ImageVector? = null
            override val onValueChanged: suspend (newValue: String) -> Unit = {}
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }
        // <-- AM (CONNECTIONS)

        data class InfoPreference(
            override val title: String,
            // KMK -->
            val key: String? = null,
            // KMK <--
        ) : PreferenceItem<String, Unit>() {
            override val subtitle: String? = null
            override val enabled: Boolean = true
            override val icon: ImageVector? = null
            override val onValueChanged: suspend (value: String) -> Unit = {}
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }

        data class CustomPreference(
            override val title: String,
            // KMK -->
            val key: String? = null,
            // KMK <--
            val content: @Composable () -> Unit,
        ) : PreferenceItem<Unit, Unit>() {
            override val enabled: Boolean = true
            override val subtitle: String? = null
            override val icon: ImageVector? = null
            override val onValueChanged: suspend (value: Unit) -> Unit = {}
            // KMK -->
            override val panelKey: String? get() = key
            // KMK <--
        }
    }

    data class PreferenceGroup(
        override val title: String,
        override val enabled: Boolean = true,

        val preferenceItems: ImmutableList<PreferenceItem<out Any, out Any>>,
        // KMK -->
        val key: String? = null,
        // KMK <--
    ) : Preference() {
        // KMK -->
        override val panelKey: String? get() = key
        // KMK <--
    }
}
