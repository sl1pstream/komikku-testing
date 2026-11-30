// KMK -->
package eu.kanade.domain.share.service

import tachiyomi.core.common.preference.PreferenceStore

class ShareCardPreferences(
    private val preferenceStore: PreferenceStore,
) {
    fun showScore() = preferenceStore.getBoolean("pref_share_card_show_score", true)

    fun showProgress() = preferenceStore.getBoolean("pref_share_card_show_progress", true)

    fun showAuthors() = preferenceStore.getBoolean("pref_share_card_show_authors", true)

    fun showStatus() = preferenceStore.getBoolean("pref_share_card_show_status", true)

    fun showSource() = preferenceStore.getBoolean("pref_share_card_show_source", true)
}
// KMK <--
