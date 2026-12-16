package tachiyomi.domain.history.model

/**
 * Provenance of a [HistoryEvent]. Only [READ] and [BACKFILL] are written today; the rest
 * are reserved so bulk mark/sync writers can be told apart from genuine reading later.
 */
enum class HistoryEventKind {
    READ,
    MARKED,
    MIGRATED,
    SYNCED,
    BACKFILL,
}

/**
 * One reader session with a chapter, recorded append-only for Statistics/Recap counting.
 * Unlike [History], sessions are never overwritten, so re-reads and per-period time stay
 * exact. [readAt] and [chapterUploadAt] are epoch milliseconds; [seconds] is the session
 * wall-clock duration as recorded by the reader.
 */
data class HistoryEvent(
    val id: Long = -1L,
    val chapterId: Long,
    val mangaId: Long,
    val readAt: Long,
    val seconds: Long,
    val pages: Int = 0,
    val finished: Boolean,
    val kind: HistoryEventKind,
    val chapterUploadAt: Long = 0L,
)
