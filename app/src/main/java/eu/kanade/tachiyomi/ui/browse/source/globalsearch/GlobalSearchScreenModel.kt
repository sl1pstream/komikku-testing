package eu.kanade.tachiyomi.ui.browse.source.globalsearch

import eu.kanade.tachiyomi.source.Source

class GlobalSearchScreenModel(
    initialQuery: String = "",
    initialExtensionFilter: String? = null,
) : SearchScreenModel(State(searchQuery = initialQuery)) {

    init {
        extensionFilter = initialExtensionFilter
        if (initialQuery.isNotBlank() || !initialExtensionFilter.isNullOrBlank()) {
            if (extensionFilter != null) {
                // we're going to use custom extension filter instead
                setSourceFilter(SourceFilter.All)
            }
            search()
        }

        // KMK -->
        shouldPinnedSourcesHidden()
        // KMK <--
    }

    override suspend fun getEnabledSources(): List<Source> {
        // KMK -->
        val selectedLanguages = state.value.selectedLanguages
        return super.getEnabledSources()
            .filter {
                (state.value.sourceFilter != SourceFilter.PinnedOnly || it.isPinned) &&
                    // An empty filter searches every language
                    (selectedLanguages.isEmpty() || it.lang in selectedLanguages)
            }
        // KMK <--
    }
}
