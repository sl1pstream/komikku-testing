package eu.kanade.tachiyomi.data.sync.service

import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.domain.sync.models.SyncSettings
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupFeed
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupSavedSearch
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class SyncServiceMergeTest {

    private val syncPreferences = mockk<SyncPreferences> {
        every { uniqueDeviceID() } returns "device"
        // KMK -->
        every { getSyncSettings() } returns SyncSettings()
        // KMK <--
    }

    private val service = object : SyncService(mockk(), Json, syncPreferences) {
        override suspend fun doSync(syncData: SyncData): Backup? = null

        fun merge(local: Backup, remote: Backup) = mergeSyncData(SyncData(backup = local), SyncData(backup = remote))
    }

    private val categories = listOf(BackupCategory(name = "Reading", order = 1))

    private fun manga(
        favorite: Boolean,
        version: Long,
        favoriteModifiedAt: Long?,
        categories: List<Long> = emptyList(),
        dateAdded: Long = 0,
    ) = BackupManga(source = 1, url = "/manga/1", title = "Manga").apply {
        this.favorite = favorite
        this.version = version
        this.favoriteModifiedAt = favoriteModifiedAt
        this.categories = categories
        this.dateAdded = dateAdded
    }

    private fun mergedManga(local: BackupManga, remote: BackupManga): BackupManga {
        val merged = service.merge(
            local = Backup(backupManga = listOf(local), backupCategories = categories),
            remote = Backup(backupManga = listOf(remote), backupCategories = categories),
        )
        return merged.backup!!.backupManga.single()
    }

    @Test
    fun `a removal survives a later library update on the other device`() {
        // The other device refreshed the entry after this one removed it, so its version is higher
        val local = manga(favorite = false, version = 3, favoriteModifiedAt = 200)
        val remote = manga(favorite = true, version = 5, favoriteModifiedAt = 100, categories = listOf(1))

        val merged = mergedManga(local, remote)

        merged.favorite shouldBe false
        merged.favoriteModifiedAt shouldBe 200
        merged.version shouldBe 5
    }

    @Test
    fun `a re-add on the other device wins over an older removal with a higher version`() {
        val local = manga(favorite = false, version = 5, favoriteModifiedAt = 100)
        val remote = manga(favorite = true, version = 3, favoriteModifiedAt = 200, categories = listOf(1), dateAdded = 42)

        val merged = mergedManga(local, remote)

        merged.favorite shouldBe true
        merged.favoriteModifiedAt shouldBe 200
        merged.dateAdded shouldBe 42
        merged.categories shouldContainExactly listOf(1L)
    }

    @Test
    fun `the newer version keeps its library state when it also changed it last`() {
        val local = manga(favorite = true, version = 5, favoriteModifiedAt = 200, categories = listOf(1))
        val remote = manga(favorite = false, version = 3, favoriteModifiedAt = 100)

        val merged = mergedManga(local, remote)

        merged.favorite shouldBe true
        merged.categories shouldContainExactly listOf(1L)
    }

    @Test
    fun `a missing library change time counts as the oldest`() {
        val local = manga(favorite = true, version = 5, favoriteModifiedAt = null)
        val remote = manga(favorite = false, version = 3, favoriteModifiedAt = 100)

        mergedManga(local, remote).favorite shouldBe false
    }

    // KMK -->
    @Test
    fun `merge keeps extension stores from both devices`() {
        val localStore = BackupExtensionStore(
            indexUrl = "https://example.com/local/repo.json",
            name = "Local",
            badgeLabel = "L",
            signingKey = "local-key",
            contactWebsite = "https://example.com",
            contactDiscord = null,
            isLegacy = false,
            extensionListUrl = null,
        )
        val remoteStore = BackupExtensionStore(
            indexUrl = "https://example.com/remote/repo.json",
            name = "Remote",
            badgeLabel = "R",
            signingKey = "remote-key",
            contactWebsite = "https://example.com",
            contactDiscord = null,
            isLegacy = false,
            extensionListUrl = null,
        )

        val merged = service.merge(
            local = Backup(backupManga = emptyList(), backupExtensionStores = listOf(localStore)),
            remote = Backup(backupManga = emptyList(), backupExtensionStores = listOf(remoteStore)),
        )

        merged.backup!!.backupExtensionStores.map { it.indexUrl } shouldContainExactly listOf(
            localStore.indexUrl,
            remoteStore.indexUrl,
        )
    }

    @Test
    fun `merge does not duplicate extension stores by index url`() {
        val localStore = BackupExtensionStore(
            indexUrl = "https://example.com/repo.json",
            name = "Local name",
            badgeLabel = "L",
            signingKey = "local-key",
            contactWebsite = "https://local.example.com",
            contactDiscord = null,
            isLegacy = false,
            extensionListUrl = null,
        )
        val remoteStore = BackupExtensionStore(
            indexUrl = "https://example.com/repo.json",
            name = "Remote name",
            badgeLabel = "R",
            signingKey = "remote-key",
            contactWebsite = "https://remote.example.com",
            contactDiscord = null,
            isLegacy = false,
            extensionListUrl = null,
        )

        val merged = service.merge(
            local = Backup(backupManga = emptyList(), backupExtensionStores = listOf(localStore)),
            remote = Backup(backupManga = emptyList(), backupExtensionStores = listOf(remoteStore)),
        )

        val stores = merged.backup!!.backupExtensionStores
        stores.map { it.indexUrl } shouldContainExactly listOf(localStore.indexUrl)
        stores.single().name shouldBe "Local name"
    }

    @Test
    fun `merge keeps feeds from both devices`() {
        val localFeed = BackupFeed(source = 1L, global = true, savedSearch = null)
        val remoteFeed = BackupFeed(
            source = 2L,
            global = false,
            savedSearch = BackupSavedSearch(
                name = "Popular",
                query = "q",
                filterList = "[]",
                source = 2L,
            ),
        )

        val merged = service.merge(
            local = Backup(backupManga = emptyList(), backupFeeds = listOf(localFeed)),
            remote = Backup(backupManga = emptyList(), backupFeeds = listOf(remoteFeed)),
        )

        merged.backup!!.backupFeeds.map { it.source } shouldContainExactly listOf(1L, 2L)
    }

    // KMK <--
}
