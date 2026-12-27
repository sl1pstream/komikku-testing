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
 * exact. [readAt] and [chapterUploadAt] are epoch milliseconds; [milliseconds] is the
 * session wall-clock duration as recorded by the reader (the legacy `history.time_read`
 * unit, *not* seconds). [chapterNumber] snapshots the chapter's recognized number so
 * duplicate rows of the same chapter can be counted once.
 */
data class HistoryEvent(
    val id: Long = -1L,
    val chapterId: Long,
    val mangaId: Long,
    val readAt: Long,
    val milliseconds: Long,
    val pages: Int = 0,
    val finished: Boolean,
    val chapterNumber: Double = 0.0,
    val kind: HistoryEventKind,
    val chapterUploadAt: Long = 0L,
)
