package tachiyomi.data.source

import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.MetadataMangasPage
import exh.metadata.metadata.RaisedSearchMetadata
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.util.QuerySanitizer.sanitize
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga

abstract class EHentaiPagingSource(
    override val source: suspend () -> Source,
    networkToLocalManga: NetworkToLocalManga,
) : BaseSourcePagingSource(source, networkToLocalManga) {

    override suspend fun getPageLoadResult(
        source: Source?,
        params: LoadParams<Long>,
        mangasPage: MangasPage,
    ): LoadResult.Page<Long, Pair<Manga, RaisedSearchMetadata?>> {
        source!!
        mangasPage as MetadataMangasPage
        val metadata = mangasPage.mangasMetadata

        val manga = mangasPage.mangas
            .mapIndexed { index, sManga -> sManga.toDomainManga(source.id) to metadata.getOrNull(index) }
            .filter { seenManga.add(it.first.url) }
            // KMK -->
            .let { pairs -> networkToLocalManga(pairs.map { it.first }).zip(pairs.map { it.second }) }
        // KMK <--

        return LoadResult.Page(
            data = manga,
            prevKey = null,
            nextKey = mangasPage.nextKey,
        )
    }
}

class EHentaiSearchPagingSource(
    source: suspend () -> Source,
    val query: String,
    val filters: FilterList,
    networkToLocalManga: NetworkToLocalManga,
) : EHentaiPagingSource(source, networkToLocalManga) {
    override suspend fun requestNextPage(source: Source?, currentPage: Int): MangasPage {
        return source!!.getSearchManga(currentPage, query.sanitize(), filters)
    }
}

class EHentaiPopularPagingSource(
    source: suspend () -> Source,
    networkToLocalManga: NetworkToLocalManga,
) : EHentaiPagingSource(source, networkToLocalManga) {
    override suspend fun requestNextPage(source: Source?, currentPage: Int): MangasPage {
        return source!!.getPopularManga(currentPage)
    }
}

class EHentaiLatestPagingSource(
    source: suspend () -> Source,
    networkToLocalManga: NetworkToLocalManga,
) : EHentaiPagingSource(source, networkToLocalManga) {
    override suspend fun requestNextPage(source: Source?, currentPage: Int): MangasPage {
        return source!!.getLatestUpdates(currentPage)
    }
}
