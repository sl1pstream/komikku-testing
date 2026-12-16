package tachiyomi.domain.history.interactor

import tachiyomi.domain.history.model.HistoryEvent
import tachiyomi.domain.history.repository.HistoryRepository

class GetHistoryEvents(
    private val historyRepository: HistoryRepository,
) {

    /**
     * All recorded reading sessions, oldest first. On first use for a pre-existing library
     * this seeds synthetic events from the legacy `history` table (a no-op when there is
     * no history to seed from).
     */
    suspend fun await(): List<HistoryEvent> {
        historyRepository.backfillHistoryEventsIfEmpty()
        return historyRepository.getAllHistoryEvents()
    }
}
