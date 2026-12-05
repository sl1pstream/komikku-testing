package tachiyomi.domain.manga.interactor

import tachiyomi.domain.achievement.service.AchievementManager
import tachiyomi.domain.manga.model.MergedMangaReference
import tachiyomi.domain.manga.repository.MangaMergeRepository
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class InsertMergedReference(
    private val mangaMergedRepository: MangaMergeRepository,
) {

    suspend fun await(reference: MergedMangaReference): Long? {
        return mangaMergedRepository.insert(reference).also {
            if (it != null) notifyMerged()
        }
    }

    suspend fun awaitAll(references: List<MergedMangaReference>) {
        mangaMergedRepository.insertAll(references)
        if (references.isNotEmpty()) notifyMerged()
    }

    private fun notifyMerged() {
        runCatching { Injekt.get<AchievementManager>().onMerged() }
    }
}
