package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.kmk.KMR

enum class FloatingNavBarStyle(val titleRes: StringResource) {
    NORMAL(KMR.strings.pref_floating_nav_bar_style_normal),
    FROSTED(KMR.strings.pref_floating_nav_bar_style_frosted),
    LIQUID(KMR.strings.pref_floating_nav_bar_style_liquid),
}
