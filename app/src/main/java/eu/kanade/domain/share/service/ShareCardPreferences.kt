// KMK -->
package eu.kanade.domain.share.service

import tachiyomi.core.common.preference.PreferenceStore

class ShareCardPreferences(
    private val preferenceStore: PreferenceStore,
) {
    companion object {
        const val COLOR_APP = 0
        const val COLOR_COVER = 1

        const val BG_GRAY = 0
        const val BG_AMOLED = 1
        const val BG_FOLLOW_THEME = 2

        const val SOURCE_NAME = 0
        const val SOURCE_ICON = 1
        const val SOURCE_BOTH = 2
    }

    fun cardColorSource() = preferenceStore.getInt("pref_share_card_color_source", COLOR_APP)

    fun cardBackground() = preferenceStore.getInt("pref_share_card_background", BG_GRAY)

    fun showScore() = preferenceStore.getBoolean("pref_share_card_show_score", true)

    fun showProgress() = preferenceStore.getBoolean("pref_share_card_show_progress", true)

    fun showAuthors() = preferenceStore.getBoolean("pref_share_card_show_authors", true)

    fun showStatus() = preferenceStore.getBoolean("pref_share_card_show_status", true)

    fun showSource() = preferenceStore.getBoolean("pref_share_card_show_source", true)

    fun sourceStyle() = preferenceStore.getInt("pref_share_card_source_style", SOURCE_NAME)

    fun showFooter() = preferenceStore.getBoolean("pref_share_card_show_footer", true)
}
// KMK <--
