# integration/search-trackers

> **This README describes only this branch.** `integration/search-trackers` is a personal
> build branch of [sl1pstream/komikku-testing](https://github.com/sl1pstream/komikku-testing),
> a fork of [komikku-app/komikku](https://github.com/komikku-app/komikku).
> For the app itself, its features and its documentation, see the upstream project.

This branch is **not** a feature branch. It is a disposable, on-demand build target whose
only job is to combine the fork's `master` with in-flight feature and fix branches into a
single installable APK, so they can be tested together before any of them is merged upstream.

---

## Current state

| Item | Value |
| --- | --- |
| Latest merge | `5d86cb8573` -> ... -> `f0458e36b7` — clean rebuild on `master`: all 16 feature/fix branches merged in order (`fix/aboutlibraries-release-test`, `fix/backup-restore`, `fix/sync-include-all-favorites`, `fix/global-search-resilience`, `feat/covers-in-storage-dir`, `feat/download-custom-range`, `feat/shizuku-uninstall`, `feat/keep-alive-service`, `feat/floating-navbar`, `feat/rich-share-cards`, `feat/reading-recap`, `feat/achievements`, `feat/tracker-ordering`, `feat/mangabaka-tracker-clean`, `feat/comick-tracker`, `feat/local-tracker`), then `fix/startup` (new suspend API) last. Follow-up compile fix: `37c875cdad` (integration). Latest merge: `459091566a` — all 9 branches refreshed against `master` (`69e708a6c7`) and merged into integration (`fix/global-search-resilience`, `fix/aboutlibraries-release-test`, `feat/tracker-ordering`, `feat/mangabaka-tracker-clean`, `feat/local-tracker`, `feat/keep-alive-service`, `feat/download-custom-range`, `feat/covers-in-storage-dir`, `feat/comick-tracker`); tracker-order follow-up `0a1956cba7` remains included. Newest merge: `384f1747bc` — `feat/library-merged-filter` (Library Filter tab "Merged titles" filter); `master` `69e708a6c7` was already merged. Latest merge: `6ac549f491` — `feat/reading-recap` (Statistics "Read duration" list per manga below Daily activity, above Entries). Newest merge: `2b0b787990` — `feat/reading-recap` (titles in the monthly chart drop-down open the manga screen). Latest merge: `de255196a9` — `feat/reading-recap` (selected month and drop-down stay open after returning from a manga). Latest merge: `352167f5b3` — `master` (`100b42d9f7`, upstream export fixes) and all 18 refreshed branches merged into integration. Newest merge: `fb664bd791` — `master` (`1c6d17b6fa`, version 1.14.3 and Weblate translations) and all 18 refreshed branches merged into integration. Latest merge: `dc3bf5995c` — `feat/reading-recap` (first open of the monthly chart details now expands vertically). Latest merge: `0a2885d300` — `feat/reading-recap` (Statistics no longer waits for source initialization; cover requests wait instead and recap calculations run off the main thread). Latest merge: `e57646245a` — `feat/reading-recap` (recap shelf has stacked "Your [month]" and "Previous recaps" buttons matching the yearly tile height; "Previous recaps" opens a list of past months with reading activity). Latest merge: `769c28a119` — `feat/reading-recap` (Previous recaps uses a plain list without accent-colored buttons; Statistics recap shelf header reads "Recaps"). Latest merge: `72ec6c0b62` — `feat/reading-recap` (the two recap shelf buttons are pill-shaped). Latest merge: `fc22b98a5e` — `feat/reading-recap` (page 2 of monthly and yearly recaps no longer shows the "RECAP" eyebrow or the period headline). Latest merge: `5f8fa8aa84` — `feat/reading-recap` (Series finished page removed; the Series finished stat now shows on page 2). Latest merge: `1ccc902a23` — `feat/reading-recap` (the Series finished stat on page 2 is a plain text line instead of a tile). Newest merge: `d045f1203e` — `feat/library-stale-filter` (Library "Stale" tri-state filter with a configurable threshold in days/weeks/months/years, default 30 days; conflicts with the Merged filter kept both filters). Latest merge: `525d7826d8` — `feat/library-stale-filter` (Stale filter moved directly under Completed). Latest merge: `5b6c580026` — `feat/floating-navbar` (glass-themed toasts: Settings > Appearance toggle when Floating navigation bar and Frosted glass navigation bar are on; blurred pill at the standard toast height with fade in/out). Latest merge: `5e967d17ca` — `feat/floating-navbar` (glass-themed toasts keep the same 1dp border as the frosted-glass navigation bar). Newest merge: `06477290b1` — `feat/floating-navbar` (glass-themed toasts sit above the floating navigation bar). Newest merge: `10ec06c81b` — `feat/global-search-language-filter` (global search language filter chip: multi-select drop-down of the enabled sources' languages, excluded languages are not searched). Newest merge: `4fadfec4bc` — `feat/global-search-language-filter` (the drop-down shows language names in the device's language, e.g. "Japanese" instead of "日本語"). Newest merge: `83e25f7a01` — `feat/global-search-language-filter` (each language entry shows its flag emoji before the name). Newest merge: `cd378114e9` — `fix/merged-covers` (merged library titles now show their cover images). Newest merge: `8e6c1d8691` — `fix/download-identity-matching` (downloaded chapters are matched by identity: chapter number is passed into the download directory lookups, with a URL-hash/title fallback; conflict resolution kept integration's `isChapterDownloadedOnDisk` API and added the chapter number to it). Latest merge: `f5975e959c` — `feat/floating-navbar` (one glass style picker — Normal (default), Frosted glass, Liquid glass — used for both the floating navigation bar and the toasts; liquid glass is a refraction shader ported from Morphe Manager: it bends and magnifies what is behind its edge like a lens, adds chromatic edge dispersion, a light rim and a clear tint, with the glass blur setting applied on top; on Android 12 and older it falls back to frosted). Newest merge: `e183fde90c` — `feat/floating-navbar` (liquid glass replaced with the Morphe Manager refraction shader, used by the floating navigation bar and the toasts). Newest merge: `9bfc0e9a9a` — `feat/floating-navbar` (liquid glass has no outline around it, and its tint is laid over the page color like Morphe Manager). Newest merge: `dbe3701e3f` — `feat/floating-navbar` (the glass blur setting shows only for Frosted glass; liquid glass has no blur). Newest merge: 6bc9ee4096 — `feat/floating-navbar` (liquid glass has a darker, slightly stronger tint in light mode so the bar and toasts stand out more). Newest merge: 09ef6a3f5a — `feat/floating-navbar` (liquid glass tint in light mode is darker and stronger: 12% text colour mixed in and tint boost raised to 0.12). Newest merge: `49567fd341` — `feat/floating-navbar` (light-mode liquid glass keeps its bottom glow faint and the toast is lighter than the bar) |
| Local additions | One integration-only commit, `37c875cdad`: compile fixes for the new suspend API (SyncService duplicate import, `installedExtensionsFlow.first()`, `SourceManager.sources.first()`, restored `isNsfwForDiscord`) |
| Branch state | All 21 `feat/*` and `fix/*` branches were updated against `master` (`1c6d17b6fa`) and merged into integration. Pre-rebuild state saved as `backup/pre-remerge-integration-720ff8506f` |
| Base | `master` at `1c6d17b6fa`, synced with upstream `komikku-app/komikku` (includes the version 1.14.3 bump and Weblate translations `0e0b63075f`). The Mihon suspend-API commits are not on upstream `master` yet; they arrive through `fix/startup` |
| Branches | 21 merged: 12 local branches (`feat/achievements`, `feat/floating-navbar`, `feat/global-search-language-filter`, `feat/library-merged-filter`, `feat/library-stale-filter`, `feat/reading-recap`, `feat/rich-share-cards`, `feat/shizuku-uninstall`, `fix/backup-restore`, `fix/download-identity-matching`, `fix/startup`, `fix/sync-include-all-favorites`) and 9 that exist only on `origin` (listed above); `backup/*` excluded |
| Search | Upstream global-search fixes are in `master`; the fork's `fix/global-search-resilience` adds a 30 s per-source deadline that starts once the request gets an IO slot, a 100-result cap, no database writes for a cancelled search, and a localized timeout message. Upstream's `catch (Throwable)` still applies. `feat/global-search-language-filter` adds a "Languages" chip next to Pinned, All and Has results: a multi-select drop-down of the languages of the user's enabled sources ("Multi-language" and "Other" included as entries, default all); excluded languages are not searched, and the selection is saved in the `global_search_languages` preference. The drop-down shows each language in the device's language (e.g. "Japanese"), not its native name, with its flag emoji before the name |
| Library filter | Filter tab has a "Merged" tri-state filter (All / Only / Exclude), placed right under Downloaded, for library entries using the Merge feature (`source == MERGED_SOURCE_ID`); it counts toward the active-filter badge. Implemented on `feat/library-merged-filter`. A "Stale" tri-state filter (All / Only stale / Hide stale), placed directly under Completed, uses the newest chapter release date and a configurable threshold (number plus days/weeks/months/years, default 30 days); titles with no chapter release date are not counted as stale. Implemented on `feat/library-stale-filter` |
| Trackers | MangaBaka, Comick and Local all registered in one `trackers` list; user-configurable tracker order included, and the Library filter Tracked section follows the same order. MangaBaka uses total chapters only for completed/cancelled series, follows the account's default list for new entries, and rounds search result ratings to two decimals; Comick keeps imported decimal ratings |
| Recommendations | "See Recommendations" includes optional ComicK catalogue recommendations and MangaBaka similar titles (novel rows filtered); sources work for tracked and untracked manga when enabled |
| Share cards | Rich image share cards included, with Settings > Appearance > Share card options; saving a card asks for storage permission on Android 9 and older |
| Keep-alive | Opt-in battery-optimization keep-alive foreground service included in Settings > Advanced; starts on application startup when enabled |
| Achievements | 51-achievement port from Houri + local additions, with silent backfill, tier animations, sounds, and a user-configurable chapter goal. Chapter-goal progress shows actual counts above target; completion badges count titles marked Completed on a connected tracker, one tier per manga (the highest completion length wins), and tracker-connect badges count distinct trackers with saved track rows; high-volume badges at 100 / 250 / 500 / 1000 including **I know a good therapist**. A score counts only when the tracker update succeeds. The lifetime chapter counter is re-seeded from the DB on launch/restore when it is zero, and a deliberate wipe stays wiped. Backfill keeps the higher lifetime chapter count, so it never lowers an existing total. Incognito reading sessions do not count toward achievement progress |
| Covers | Custom covers are mirrored into the storage location's `covers` folder next to `downloads`, so they survive a reinstall or backup restore; covers already in the cache are migrated on the first start |
| Shizuku uninstall | Silent extension uninstalls when Shizuku is the selected installer; shows a "Shizuku is not running" toast instead when the service is stopped. Shows a toast and logs an error if an install is active or Shizuku is not ready |
| Custom range downloads | Manga screen Download menu gains a "Custom range" action (port from Yokai/TachiyomiJ2K) |
| Recap | Monthly/yearly reading Recap stories plus a Statistics shelf, 12-month bar chart and activity heatmap, backed by append-only per-session reading events. The monthly bar chart scales bars from zero to a rounded axis top (1/2/3/4/5/6/8/10 times a power of ten), and tapping a bar dims the other bars (animated) and opens an inline drop-down with the month total and top 5 titles with cover icons; incognito reading is excluded (migrations `50.sqm`, `51.sqm` and `52.sqm`). Legacy history is seeded during the schema upgrade so an early reader session cannot block the first-use backfill. Pages fade the download button in only once fully loaded; capture is retried/logged, slides last longer, and saves use unique names to avoid MediaStore permission errors, and saving a page asks for storage permission on Android 9 and older. The finished state is captured before the history write, so the pause save cannot race with `onResume`. Bulk manga and track ID lookups are chunked to stay under the SQLite bind limit. Statistics also shows a "Read duration" section per manga, below Daily activity and above Entries, scaled to the longest title (no tabs). Titles in the monthly chart drop-down are clickable and open the manga screen, and the selected month and drop-down stay open when the user comes back. The recap shelf (header "Recaps") has stacked "Your [month]" and "Previous recaps" buttons beside the yearly tile, and "Previous recaps" opens a plain list of past months with reading activity |
| Migrations | `49.sqm` = upstream `favorite_modified_at` insert trigger/backfill; `50.sqm` = Recap `history_event`; `51.sqm` = Recap `chapter_number` repair; `52.sqm` = Recap legacy history backfill; `53.sqm` = Comick/Houri tracker ID migration (moved from `feat/comick-tracker`'s `50.sqm` because Recap occupied 50-52) |
| Build | `assembleReleaseTest` verified after the clean rebuild; unsigned APKs signed as `-signed` with `scripts/sign-release-test-apks.sh` |

Commit hashes and the table above describe the state at the time of writing; regenerate the
branch and update this section if it drifts.

## What it contains

| Branch | Purpose |
| --- | --- |
| `master` | Fork's master, synced with upstream (now at `1c6d17b6fa`). **Includes upstream global-search fixes and export fixes** |
| `fix/global-search-resilience` | Fork's own search fix: per-source 30 s timeout that starts once the request gets an IO slot, a 100-result-per-source cap, no database writes for a cancelled search, and a localized message when a source times out |
| `fix/sync-include-all-favorites` | Preserve extension stores, feeds and trusted-extension state in sync merge; when both sides have trusted extensions, the merged list is the union of both; the old query-widen was dropped in favour of upstream's insert trigger |
| `fix/backup-restore` | Tolerate missing fields in SY merged-entry records when restoring backups; dedupes restored merged references by identity (merge ID, source ID and manga URL) and fills a missing merge URL from the parent |
| `fix/aboutlibraries-release-test` | Include `releaseTest` in AboutLibraries collection |
| `fix/download-identity-matching` | Match downloaded chapters by identity: pass the chapter number into the download directory lookups (`findChapterDir`, `findLikelyChapterDirName`) with a URL-hash/title fallback, so renamed or re-downloaded chapters resolve to the right folder; integrates with the `isChapterDownloadedOnDisk` API |
| `feat/rich-share-cards` | Rich image share cards for manga; asks for storage permission before saving a card on Android 9 and older |
| `feat/keep-alive-service` | Opt-in keep-alive foreground service |
| `feat/floating-navbar` | Floating navigation bar (on by default): pill tab bar floating over the bottom edge, with adjustable glass blur for frosted glass (Settings > Appearance). A single glass style menu — Normal (default), Frosted glass, Liquid glass — applies to both the floating navigation bar and the toasts. Toasts in a glass style render as a blurred pill above the floating navigation bar with fade in/out; liquid glass is a refraction shader ported from Morphe Manager (bends and magnifies the content behind its edge like a lens, with chromatic dispersion and a clear tint (the bar darker and slightly stronger in light mode, the toast lighter), no bright glow at the bottom on light pages, and no outline around the glass and no blur; Android 13+ only, falls back to frosted on older versions) |
| `feat/global-search-language-filter` | Global search "Languages" chip: multi-select drop-down of the enabled sources' languages; excluded languages are not searched; migration search unchanged |
| `feat/comick-tracker` | Comick tracker, ComicK catalogue recommendations; its SQL migration is `53.sqm` here |
| `feat/mangabaka-tracker-clean` | MangaBaka tracker, plus MangaBaka similar titles in "See Recommendations" |
| `feat/tracker-ordering` | User-configurable tracker order (drag-to-reorder in Settings > Tracking); the same order is used in the Tracked section of the Library filter tab |
| `feat/local-tracker` | Local manga tracker (server-backed tracking) |
| `feat/achievements` | Houri-style achievements: 51-entry catalog, tier animations, toasts/sounds, silent backfill that keeps the higher lifetime chapter count, rotating chapter goal |
| `feat/covers-in-storage-dir` | Custom covers stored in the storage location (`covers/`) and hydrated back into the cache on display |
| `feat/shizuku-uninstall` | Silent extension uninstalls via Shizuku (port from Kahon); shows a toast when an install is already active or Shizuku is not ready |
| `feat/download-custom-range` | Custom chapter range downloading from the manga screen Download menu (port from Yokai/TachiyomiJ2K) |
| `feat/reading-recap` | Reading Recap stories + Statistics charts/backfill events (`50.sqm`, `51.sqm` and `52.sqm`); chunks bulk manga/track ID queries to stay under the SQLite bind limit; asks for storage permission before saving a page on Android 9 and older |
| `feat/library-merged-filter` | Library Filter tab: "Merged" tri-state filter (under Downloaded) (All / Only / Exclude) for merged library entries |
| `feat/library-stale-filter` | Library Filter tab: "Stale" tri-state filter directly under Completed, with a configurable threshold (number plus days/weeks/months/years, default 30 days); titles with no chapter release date are not counted as stale |
| `fix/startup` | Mihon suspend-API commits (`Load extensions off the main thread`, `Wait for extensions to load before the list is propagated`, `Make the source manager surface suspend`), merged last because it changes the shared source/extension API |

Conceptually the branch is just:

```
master  (upstream, 69e708a6c7)
  ├─ merge fix/aboutlibraries-release-test
  ├─ merge fix/backup-restore
  ├─ merge fix/sync-include-all-favorites
  ├─ merge fix/global-search-resilience
  ├─ merge feat/covers-in-storage-dir
  ├─ merge feat/download-custom-range      ← strings conflict: kept both sides
  ├─ merge feat/shizuku-uninstall          ← strings conflict: kept both sides
  ├─ merge feat/keep-alive-service
  ├─ merge feat/floating-navbar
  ├─ merge feat/rich-share-cards           ← strings conflict: kept both sides
  ├─ merge feat/reading-recap              ← MangaCover.kt + strings conflicts kept both
  ├─ merge feat/achievements               ← ReaderViewModel.kt + strings conflict kept both
  ├─ merge feat/tracker-ordering
  ├─ merge feat/mangabaka-tracker-clean    ← NetworkHelper + strings conflicts kept both
  ├─ merge feat/comick-tracker             ← tracker files + 50.sqm conflict; Comick moved to 53.sqm
  ├─ merge feat/local-tracker              ← tracker files: all three kept
  ├─ merge fix/startup                     ← ComickPagingSource conflict: kept the clean tracker version
  ├─ fix(integration): compile issues from clean branch remerge
  ├─ merge feat/library-merged-filter
  └─ docs: integration README
       = integration/search-trackers
```

The 9 local branches are on the current `master` (`69e708a6c7`). The 9 origin-only branches
are merged from their `origin/*` tips because no local branch exists for them; their changes
are combined with current `master` in these merge commits.

## Why this branch exists

Three jobs, none of which the feature branches can do on their own:

1. **One combined artifact.** A single APK with all features present, so their interactions
   can actually be tested (for example: global search while trackers are logged in, or share
   cards while the keep-alive service is running).
2. **A home for cross-branch conflicts.** The tracker branches each register a tracker and
   edit the same files, most notably:
   - `app/src/main/java/eu/kanade/tachiyomi/data/track/TrackerManager.kt`
   - `app/src/main/java/eu/kanade/tachiyomi/ui/setting/track/TrackLoginActivity.kt`
   - `app/src/main/java/eu/kanade/presentation/more/settings/screen/SettingsTrackingScreen.kt`
   - `app/src/main/java/eu/kanade/tachiyomi/data/backup/create/creators/PreferenceBackupCreator.kt`
   - `app/src/main/java/eu/kanade/tachiyomi/data/backup/restore/restorers/PreferenceRestorer.kt`
   - `core/common/src/main/kotlin/eu/kanade/tachiyomi/network/NetworkHelper.kt`
   - `i18n-kmk/src/commonMain/moko-resources/base/strings.xml`

   Deciding to keep **every** tracker registered is a property of the *combination*, not of
   any single feature. The resolution therefore lives in this branch's merge commits, and the
   feature branches stay untouched. SQLDelight migrations are likewise resolved here: Recap
   keeps `50.sqm`–`52.sqm`, Comick moves to `53.sqm`.
3. **Compatibility proof.** If the merge is clean — or resolves to a compiling build — the
   features are known to coexist at the code level.

## What this branch is *not*

- It does **not** stay in sync with `master` or the feature branches. Git only changes it
  when you tell it to; syncing `master` does not propagate here automatically.
- It should **never** be merged back into a feature branch. Merging is one-way:
  features → integration.
- It is **not** built by CI. `.github/workflows/build_push.yml` only triggers on `master`.
- It is disposable. Deleting and recreating it costs a few commands.

## Updating it

### Case A — `master` or a feature branch gained commits

```bash
git fetch origin
git checkout integration/search-trackers
git merge origin/master                      # when master changed
git merge origin/feat/comick-tracker         # when this feature changed
./gradlew assembleReleaseTest
```

Rebase/update feature branches on `master` separately when that is desired; it is not required
for this integration-only merge.

### Case B — a branch was rewritten (force-push / rebase)

Rewriting a branch that is already merged here leaves the old commits in this branch's
ancestry. Rebuild the integration branch from scratch instead of merging. Use local branch
names (`feat/...`) instead of `origin/...` while the rewritten branches are local only:

```bash
git branch backup/pre-clean-integration-<base> integration/search-trackers
git checkout -B integration/search-trackers master
git merge fix/aboutlibraries-release-test
git merge fix/backup-restore
git merge fix/sync-include-all-favorites
git merge fix/global-search-resilience
git merge feat/covers-in-storage-dir
git merge feat/download-custom-range
git merge feat/shizuku-uninstall
git merge feat/keep-alive-service
git merge feat/floating-navbar
git merge feat/rich-share-cards
git merge feat/reading-recap
git merge feat/achievements
git merge feat/tracker-ordering
git merge feat/mangabaka-tracker-clean
git merge feat/comick-tracker
git merge feat/local-tracker
git merge fix/startup                        # new suspend API, merge last
```

Resolve conflicts only on this branch: keep both sides of strings additions, keep every
tracker registered, keep the Recap migrations at `50.sqm`–`52.sqm`, and put the Comick
migration in `53.sqm`.

### Case C — only a subset is wanted

Just don't merge the branch you don't need, or recreate the integration branch from the
branches you do want.

### Tip: remember conflict resolutions

```bash
git config --global rerere.enabled true
```

With `rerere` enabled, Git replays the previous tracker-file resolutions automatically the
next time the same conflicts appear.

## Building

The verification build for this branch is the `releaseTest` build type
(application id suffix `.rt`, unsigned output):

```bash
ANDROID_HOME=$HOME/Android/Sdk ./gradlew assembleReleaseTest
```

APKs land in `app/build/outputs/apk/releaseTest/`. To make them installable locally, sign them
with the infrastructure described in the root README / Psydoku's `scripts/sign-release-test-apks.sh`.

## Verifying the combination

```bash
# only the fork's global-search fix should differ among these search files
git diff --stat master HEAD -- \
  app/src/main/java/eu/kanade/tachiyomi/ui/browse/feed/FeedScreenModel.kt \
  app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/feed/SourceFeedScreenModel.kt \
  app/src/main/java/eu/kanade/tachiyomi/ui/browse/source/globalsearch/SearchScreenModel.kt \
  app/src/main/java/exh/recs/RecommendsScreenModel.kt

# everything that differs should be the fork features above (+ this README)
git diff --stat master HEAD
```

## Rules of thumb

- Merge branches **into** this branch; never the other way around.
- Treat it as a build artifact, not a contribution. Push it to `origin` only when requested;
  it is a personal build branch, never a pull request.
- Regenerate it whenever a constituent branch changes, then rebuild and retest.
- Build and sign the `releaseTest` APKs after every rebuild; keep the `-unsigned` outputs and
  write the signed copies as `-signed`.
