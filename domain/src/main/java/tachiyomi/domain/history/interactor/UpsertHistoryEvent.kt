package tachiyomi.domain.history.interactor

import tachiyomi.domain.history.model.HistoryEvent
import tachiyomi.domain.history.repository.HistoryRepository

class UpsertHistoryEvent(
    private val historyRepository: HistoryRepository,
) {

    suspend fun await(historyEvent: HistoryEvent) {
        historyRepository.insertHistoryEvent(historyEvent)
    }
}
