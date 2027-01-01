package eu.kanade.tachiyomi.data.download

import android.content.Context
import com.hippo.unifile.UniFile
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.util.lang.Hash.md5
import eu.kanade.tachiyomi.util.storage.DiskUtil
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.storage.displayablePath
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.Chapter
import tachiyomi.domain.download.service.DownloadPreferences
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.MR
import tachiyomi.source.local.isLocal
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException

/**
 * This class is used to provide the directories where the downloads should be saved.
 * It uses the following path scheme: /<root downloads dir>/<source name>/<manga>/<chapter>
 *
 * @param context the application context.
 */
class DownloadProvider(
    private val context: Context,
    private val storageManager: StorageManager = Injekt.get(),
    private val libraryPreferences: LibraryPreferences = Injekt.get(),
    // SY -->
    private val downloadPreferences: DownloadPreferences = Injekt.get(),
    // SY <--
) {

    private val downloadsDir: UniFile?
        get() = storageManager.getDownloadsDirectory()

    /**
     * Returns the download directory for a manga. For internal use only.
     *
     * @param mangaTitle the title of the manga to query.
     * @param source the source of the manga.
     */
    internal fun getMangaDir(mangaTitle: String, source: Source): Result<UniFile> {
        val downloadsDir = downloadsDir
        if (downloadsDir == null) {
            logcat(LogPriority.ERROR) { "Failed to create download directory" }
            return Result.failure(
                IOException(context.stringResource(MR.strings.storage_failed_to_create_download_directory)),
            )
        }

        val sourceDirName = getSourceDirName(source)
        val sourceDir = downloadsDir.createDirectory(sourceDirName)
        if (sourceDir == null) {
            val displayablePath = downloadsDir.displayablePath + "/$sourceDirName"
            logcat(LogPriority.ERROR) { "Failed to create source download directory: $displayablePath" }
            return Result.failure(
                IOException(context.stringResource(MR.strings.storage_failed_to_create_directory, displayablePath)),
            )
        }

        val mangaDirName = getMangaDirName(mangaTitle)
        val mangaDir = sourceDir.createDirectory(mangaDirName)
        if (mangaDir == null) {
            val displayablePath = sourceDir.displayablePath + "/$mangaDirName"
            logcat(LogPriority.ERROR) { "Failed to create manga download directory: $displayablePath" }
            return Result.failure(
                IOException(context.stringResource(MR.strings.storage_failed_to_create_directory, displayablePath)),
            )
        }

        return Result.success(mangaDir)
    }

    /**
     * Returns the download directory for a source if it exists.
     *
     * @param source the source to query.
     */
    fun findSourceDir(source: Source): UniFile? {
        // KMK -->
        return if (source.isLocal()) {
            storageManager.getLocalSourceDirectory()
        } else {
            // KMK <--
            downloadsDir?.findFile(getSourceDirName(source))
        }
    }

    /**
     * Returns the download directory for a manga if it exists.
     *
     * @param mangaTitle the title of the manga to query.
     * @param source the source of the manga.
     */
    fun findMangaDir(mangaTitle: String, source: Source): UniFile? {
        val sourceDir = findSourceDir(source)
        return sourceDir?.findFile(getMangaDirName(mangaTitle))
    }

    /**
     * Returns the download directory for a chapter if it exists.
     *
     * @param chapterName the name of the chapter to query.
     * @param chapterScanlator scanlator of the chapter to query
     * @param mangaTitle the title of the manga to query.
     * @param source the source of the chapter.
     */
    fun findChapterDir(
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        mangaTitle: String,
        source: Source,
        // KMK -->
        chapterNumber: Double = -1.0,
        // KMK <--
    ): UniFile? {
        val mangaDir = findMangaDir(mangaTitle, source)
        return mangaDir?.let {
            findChapterDirInMangaDir(it, chapterName, chapterScanlator, chapterUrl, chapterNumber)
        }
    }

    // KMK -->
    /** Finds a chapter by its generated filename, then by stable URL hash or unambiguous title and number. */
    fun findChapterDirInMangaDir(
        mangaDir: UniFile,
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        chapterNumber: Double = -1.0,
    ): UniFile? {
        val validNames = getValidChapterDirNames(chapterName, chapterScanlator, chapterUrl)
        validNames.firstNotNullOfOrNull { mangaDir.findFile(it) }?.let { return it }

        val files = mangaDir.listFiles().orEmpty().filter { it.isFile || it.isDirectory }
        val matchedName = findLikelyChapterDirName(
            chapterName = chapterName,
            chapterUrl = chapterUrl,
            chapterNumber = chapterNumber,
            directoryNames = files.mapNotNull { it.name },
        ) ?: return null
        return files.firstOrNull { it.name == matchedName }
    }

    /**
     * Returns a downloaded entry whose name still identifies [chapterName], even if source metadata
     * changed its display prefix or scanlator. URL hashes are preferred; without one, a recognized
     * chapter number must also match. Numberless title matches are accepted only when unambiguous.
     */
    fun findLikelyChapterDirName(
        chapterName: String,
        chapterUrl: String,
        chapterNumber: Double,
        directoryNames: Collection<String>,
    ): String? {
        val names = directoryNames.distinct()
        if (names.isEmpty()) return null

        if (chapterUrl.isNotBlank()) {
            val urlHash = "_${md5(chapterUrl).take(6)}"
            names.filter { it.removeSuffix(".cbz").endsWith(urlHash, ignoreCase = true) }
                .singleOrNull()
                ?.let { return it }
        }

        val normalizedChapterName = normalizeChapterDirName(chapterName)
        if (normalizedChapterName.isBlank()) return null
        val titleMatches = names.filter { name ->
            val normalizedName = normalizeChapterDirName(name.removeSuffix(".cbz"))
            " $normalizedChapterName " in " $normalizedName "
        }

        val chapterNumberString = chapterNumber
            .takeIf { it.isFinite() && it >= 0.0 }
            ?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() }

        if (chapterNumberString != null) {
            return titleMatches.filter { containsChapterNumberMarker(it, chapterNumberString) }.singleOrNull()
        }

        return titleMatches.singleOrNull()
    }

    private fun normalizeChapterDirName(value: String): String = buildString(value.length) {
        value.lowercase().forEach { char ->
            append(if (char.isLetterOrDigit()) char else ' ')
        }
    }.trim().replace(Regex("\\s+"), " ")

    private fun containsChapterNumberMarker(value: String, number: String): Boolean {
        val escapedNumber = Regex.escape(number)
        val numberBoundary = "(?<![A-Za-z0-9])$escapedNumber(?![A-Za-z0-9]|\\.[0-9])"
        val patterns = listOf(
            Regex("(?i)(?:^|[^A-Za-z0-9])(?:ep(?:isode)?|chapter)\\.?\\s*$numberBoundary"),
            Regex("(?i)\\(\\s*ch(?:apter)?\\.?\\s*$numberBoundary\\s*\\)"),
        )
        return patterns.any { it.containsMatchIn(value.removeSuffix(".cbz")) }
    }
    // KMK <--

    /**
     * Returns a list of downloaded directories for the chapters that exist.
     *
     * @param chapters the chapters to query.
     * @param manga the manga of the chapter.
     * @param source the source of the chapter.
     */
    fun findChapterDirs(chapters: List<Chapter>, manga: Manga, source: Source): Pair<UniFile?, List<UniFile>> {
        val mangaDir = findMangaDir(/* SY --> */ manga.ogTitle /* SY <-- */, source) ?: return null to emptyList()
        return mangaDir to chapters.mapNotNull { chapter ->
            // KMK -->
            if (source.isLocal()) {
                val splitUrl = chapter.url.split('/', limit = 2)
                if (splitUrl.size < 2) {
                    null
                } else {
                    val (mangaDirName, chapterDirName) = splitUrl
                    mangaDir.findFile(chapterDirName)
                        ?: storageManager.getLocalSourceDirectory()?.findFile(mangaDirName)?.findFile(chapterDirName)
                }
            } else {
                // KMK <--
                // KMK -->
                findChapterDirInMangaDir(
                    mangaDir,
                    chapter.name,
                    chapter.scanlator,
                    chapter.url,
                    chapter.chapterNumber,
                )
                // KMK <--
            }
        }
    }

    // SY -->
    /**
     * Returns a list of all files in manga directory
     *
     * @param chapters the chapters to query.
     * @param manga the manga of the chapter.
     * @param source the source of the chapter.
     */
    fun findUnmatchedChapterDirs(
        chapters: List<Chapter>,
        manga: Manga,
        source: Source,
    ): List<UniFile> {
        val mangaDir = findMangaDir(/* SY --> */ manga.ogTitle /* SY <-- */, source) ?: return emptyList()
        return mangaDir.listFiles().orEmpty().asList().filter {
            chapters.find { chp ->
                getValidChapterDirNames(chp.name, chp.scanlator, chp.url).any { dir ->
                    mangaDir.findFile(dir) != null
                }
            } == null ||
                it.name?.endsWith(Downloader.TMP_DIR_SUFFIX) == true
        }
    }
    // SY <--

    /**
     * Returns the download directory name for a source.
     *
     * @param source the source to query.
     */
    fun getSourceDirName(source: Source): String {
        return DiskUtil.buildValidFilename(
            source.toString(),
            disallowNonAscii = libraryPreferences.disallowNonAsciiFilenames.get(),
        )
    }

    /**
     * Returns the download directory name for a manga.
     *
     * @param mangaTitle the title of the manga to query.
     */
    fun getMangaDirName(mangaTitle: String): String {
        return DiskUtil.buildValidFilename(
            mangaTitle,
            disallowNonAscii = libraryPreferences.disallowNonAsciiFilenames.get(),
        )
    }

    /**
     * Returns the chapter directory name for a chapter.
     *
     * @param chapterName the name of the chapter to query.
     * @param chapterScanlator scanlator of the chapter to query.
     * @param chapterUrl url of the chapter to query.
     */
    fun getChapterDirName(
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
        disallowNonAsciiFilenames: Boolean = libraryPreferences.disallowNonAsciiFilenames.get(),
        // SY -->
        includeChapterUrlHash: Boolean = downloadPreferences.includeChapterUrlHash.get(),
        // SY <--
    ): String {
        var dirName = sanitizeChapterName(chapterName)
        if (!chapterScanlator.isNullOrBlank()) {
            dirName = chapterScanlator + "_" + dirName
        }
        // Subtract 7 bytes for hash and underscore, 4 bytes for .cbz
        dirName = DiskUtil.buildValidFilename(dirName, DiskUtil.MAX_FILE_NAME_BYTES - 11, disallowNonAsciiFilenames)
        /* SY --> */ if (includeChapterUrlHash) /* SY <-- */ dirName += "_" + md5(chapterUrl).take(6)
        return dirName
    }

    /**
     * Returns list of names that might have been previously used as
     * the directory name for a chapter.
     * Add to this list if naming pattern ever changes.
     *
     * @param chapterName the name of the chapter to query.
     * @param chapterScanlator scanlator of the chapter to query.
     * @param chapterUrl url of the chapter to query.
     */
    private fun getLegacyChapterDirNames(
        chapterName: String,
        chapterScanlator: String?,
        chapterUrl: String,
    ): List<String> {
        val sanitizedChapterName = sanitizeChapterName(chapterName)
        val chapterNameV1 = DiskUtil.buildValidFilename(
            when {
                !chapterScanlator.isNullOrBlank() -> "${chapterScanlator}_$sanitizedChapterName"
                else -> sanitizedChapterName
            },
        )

        // Get the filename that would be generated if the user were
        // using the other value for the disallow non-ASCII or non-hash
        // filenames setting. This ensures that chapters downloaded
        // before the user changed the setting can still be found.
        val otherChapterDirName =
            getChapterDirName(
                chapterName,
                chapterScanlator,
                chapterUrl,
                !libraryPreferences.disallowNonAsciiFilenames.get(),
                // SY -->
                !downloadPreferences.includeChapterUrlHash.get(),
                // SY <--
            )

        return buildList(2) {
            // Chapter name without hash (unable to handle duplicate
            // chapter names)
            add(chapterNameV1)
            add(otherChapterDirName)
        }
    }

    /**
     * Return the new name for the chapter (in case it's empty or blank)
     *
     * @param chapterName the name of the chapter
     */
    private fun sanitizeChapterName(chapterName: String): String {
        return chapterName.ifBlank {
            "Chapter"
        }
    }

    fun isChapterDirNameChanged(oldChapter: Chapter, newChapter: Chapter): Boolean {
        return getChapterDirName(oldChapter.name, oldChapter.scanlator, oldChapter.url) !=
            getChapterDirName(newChapter.name, newChapter.scanlator, newChapter.url)
    }

    /**
     * Returns valid downloaded chapter directory names.
     *
     * @param chapterName the name of the chapter.
     * @param chapterScanlator the scanlator group for the chapter, if any.
     * @param chapterUrl the unique URL of the chapter.
     */
    fun getValidChapterDirNames(chapterName: String, chapterScanlator: String?, chapterUrl: String): List<String> {
        val chapterDirName = getChapterDirName(chapterName, chapterScanlator, chapterUrl)
        val legacyChapterDirNames = getLegacyChapterDirNames(chapterName, chapterScanlator, chapterUrl)

        return buildList {
            // Folder of images
            add(chapterDirName)
            // Archived chapters
            add("$chapterDirName.cbz")

            // any legacy names
            legacyChapterDirNames.forEach {
                add(it)
                add("$it.cbz")
            }
        }
    }
}
