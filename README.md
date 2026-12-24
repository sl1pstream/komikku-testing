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
| Latest merge | `168d42c3ae` — *Merge branch 'fix/backup-restore' into integration/search-trackers* (dedupes restored merged references by identity and fills a missing merge URL from the parent). Previous: `9418d02fc9` — *Merge branch 'feat/reading-recap' into integration/search-trackers* (captures the finished state before the history write); `203deba848` — *Merge branch 'feat/achievements' into integration/search-trackers* (counts a score only when the tracker update succeeds, and uses the highest completion tier per manga); `de45fe5045` — *Merge branch 'feat/achievements' into integration/search-trackers* (backfill keeps the higher lifetime chapter count); `770db3f922` — *Merge branch 'feat/shizuku-uninstall' into integration/search-trackers* (reports rejected uninstalls and missing shell interface); `371fff16e8` — *Merge branch 'feat/rich-share-cards' into integration/search-trackers* (requests storage permission before saving share cards on Android 9 and older); `936b16876d` — *Merge branch 'feat/reading-recap' into integration/search-trackers* (requests storage permission before saving recap pages on Android 9 and older); `89e891196c` — *Merge branch 'feat/reading-recap' into integration/search-trackers* (chunks bulk manga and track ID queries to stay under the SQLite bind limit); `7efd40510f` — *Merge branch 'fix/sync-include-all-favorites' into integration/search-trackers* (unions trusted-extension state in merged preferences); `30810c3de7` — *Merge branch 'feat/reading-recap' into integration/search-trackers* (adds schema migration `53.sqm` for legacy history backfill); `deabe3f739` — *Merge branch 'feat/achievements' into integration/search-trackers* (skips achievement progress in incognito mode) |
| Local additions | None on this branch beyond the README: every fork change lives on a feature/fix branch; no integration-only code commits are kept |
| Branch state | All 16 local `feat/*` and `fix/*` branches merged on top of `master` (`1cda457c90`), plus follow-up fixes on `feat/achievements`, `feat/reading-recap`, `feat/rich-share-cards`, `feat/shizuku-uninstall` and `fix/sync-include-all-favorites`; newest integration commits are local only, not pushed. Pre-rebuild state saved as `backup/pre-clean-integration-1cda457c90`; pre-rebase branch tips saved as `backup/pre-rebase8-*` |
| Base | `master` at `1cda457c90`, level with upstream `komikku-app/komikku`: three new upstream commits — `#2113` (close unattended AI pull requests automatically), `#2114` (reset library times stamped before migration 48) and `#2115` (clear the library time on entries outside the library in migration 49) |
| Branches | All local `feat/*` and `fix/*` branches are merged (16 total); `backup/*` and remote-only branches excluded |
| Search | Upstream global-search fixes are in `master`; the fork's `fix/global-search-resilience` adds a 30 s per-source deadline that starts once the request gets an IO slot, a 100-result cap, no database writes for a cancelled search, and a localized timeout message. Upstream's `catch (Throwable)` still applies |
| Trackers | MangaBaka, Comick and Local all registered in one `trackers` list; user-configurable tracker order included. MangaBaka uses total chapters only for completed/cancelled series and follows the account's default list for new entries; Comick keeps imported decimal ratings |
| Recommendations | "See Recommendations" includes optional ComicK catalogue recommendations and MangaBaka similar titles (novel rows filtered); sources work for tracked and untracked manga when enabled |
| Share cards | Rich image share cards included, with Settings > Appearance > Share card options; saving a card asks for storage permission on Android 9 and older |
| Keep-alive | Opt-in battery-optimization keep-alive foreground service included in Settings > Advanced; starts on application startup when enabled |
| Achievements | 51-achievement port from Houri + local additions, with silent backfill, tier animations, sounds, and a user-configurable chapter goal. Chapter-goal progress shows actual counts above target; completion badges count titles marked Completed on a connected tracker, one tier per manga (the highest completion length wins), and tracker-connect badges count distinct trackers with saved track rows; high-volume badges at 100 / 250 / 500 / 1000 including **I know a good therapist**. A score counts only when the tracker update succeeds. The lifetime chapter counter is re-seeded from the DB on launch/restore when it is zero, and a deliberate wipe stays wiped. Backfill keeps the higher lifetime chapter count, so it never lowers an existing total. Incognito reading sessions do not count toward achievement progress |
| Covers | Custom covers are mirrored into the storage location's `covers` folder next to `downloads`, so they survive a reinstall or backup restore; covers already in the cache are migrated on the first start |
| Shizuku uninstall | Silent extension uninstalls when Shizuku is the selected installer; shows a "Shizuku is not running" toast instead when the service is stopped. Shows a toast and logs an error if an install is active or Shizuku is not ready |
| Custom range downloads | Manga screen Download menu gains a "Custom range" action (port from Yokai/TachiyomiJ2K) |
| Recap | Monthly/yearly reading Recap stories plus a Statistics shelf, 12-month bar chart and activity heatmap, backed by append-only per-session reading events (migrations `50.sqm`, `51.sqm` and `53.sqm`). Legacy history is seeded during the schema upgrade so an early reader session cannot block the first-use backfill. Pages fade the download button in only once fully loaded; capture is retried/logged, slides last longer, and saves use unique names to avoid MediaStore permission errors, and saving a page asks for storage permission on Android 9 and older. The finished state is captured before the history write, so the pause save cannot race with `onResume`. Bulk manga and track ID lookups are chunked to stay under the SQLite bind limit |
| Migrations | `49.sqm` = upstream `favorite_modified_at` insert trigger/backfill; `50.sqm` + `51.sqm` = Recap `history_event`; `52.sqm` = Comick/Houri tracker ID migration (moved from `feat/comick-tracker`'s `50.sqm` because Recap occupied 50/51); `53.sqm` = Recap legacy history backfill during the schema upgrade |
| Build | `releaseTest` APKs to be built and signed from this branch after this rebuild |

Commit hashes and the table above describe the state at the time of writing; regenerate the
branch and update this section if it drifts.

## What it contains

| Branch | Purpose |
| --- | --- |
| `master` | Fork's master, synced with upstream (now at `1cda457c90`). **Includes upstream global-search fixes** plus the three new `komikku-app/komikku` commits `#2113`–`#2115` |
| `fix/global-search-resilience` | Fork's own search fix: per-source 30 s timeout that starts once the request gets an IO slot, a 100-result-per-source cap, no database writes for a cancelled search, and a localized message when a source times out |
| `fix/sync-include-all-favorites` | Preserve extension stores, feeds and trusted-extension state in sync merge; when both sides have trusted extensions, the merged list is the union of both; the old query-widen was dropped in favour of upstream's insert trigger |
| `fix/backup-restore` | Tolerate missing fields in SY merged-entry records when restoring backups; dedupes restored merged references by identity (merge ID, source ID and manga URL) and fills a missing merge URL from the parent |
| `fix/aboutlibraries-release-test` | Include `releaseTest` in AboutLibraries collection |
| `feat/rich-share-cards` | Rich image share cards for manga; asks for storage permission before saving a card on Android 9 and older |
| `feat/keep-alive-service` | Opt-in keep-alive foreground service |
| `feat/comick-tracker` | Comick tracker, ComicK catalogue recommendations; its SQL migration is `52.sqm` here |
| `feat/mangabaka-tracker-clean` | MangaBaka tracker, plus MangaBaka similar titles in "See Recommendations" |
| `feat/tracker-ordering` | User-configurable tracker order (drag-to-reorder in Settings > Tracking) |
| `feat/local-tracker` | Local manga tracker (server-backed tracking) |
| `feat/achievements` | Houri-style achievements: 51-entry catalog, tier animations, toasts/sounds, silent backfill that keeps the higher lifetime chapter count, rotating chapter goal |
| `feat/covers-in-storage-dir` | Custom covers stored in the storage location (`covers/`) and hydrated back into the cache on display |
| `feat/shizuku-uninstall` | Silent extension uninstalls via Shizuku (port from Kahon); shows a toast when an install is already active or Shizuku is not ready |
| `feat/download-custom-range` | Custom chapter range downloading from the manga screen Download menu (port from Yokai/TachiyomiJ2K) |
| `feat/reading-recap` | Reading Recap stories + Statistics charts/backfill events (`50.sqm`, `51.sqm` and `53.sqm`); chunks bulk manga/track ID queries to stay under the SQLite bind limit; asks for storage permission before saving a page on Android 9 and older |

Conceptually the branch is just:

```
master  (upstream, 1cda457c90)
  ├─ merge fix/aboutlibraries-release-test
  ├─ merge fix/backup-restore
  ├─ merge fix/sync-include-all-favorites
  ├─ merge fix/global-search-resilience
  ├─ merge feat/covers-in-storage-dir
  ├─ merge feat/download-custom-range      ← strings conflict: kept both sides
  ├─ merge feat/shizuku-uninstall
  ├─ merge feat/keep-alive-service
  ├─ merge feat/floating-navbar
  ├─ merge feat/rich-share-cards           ← strings conflict: kept both sides
  ├─ merge feat/reading-recap              ← MangaCover.kt + strings conflicts kept both
  ├─ merge feat/achievements               ← ReaderViewModel.kt + strings conflicts kept both
  ├─ merge feat/tracker-ordering
  ├─ merge feat/mangabaka-tracker-clean    ← strings conflict: kept both sides
  ├─ merge feat/comick-tracker             ← tracker files + 50.sqm conflict; Comick moved to 52.sqm
  ├─ merge feat/local-tracker              ← tracker files: all three kept
  └─ docs: integration README
       = integration/search-trackers
```

Every feature/fix branch was rebased onto the new `master` (`1cda457c90`) before this rebuild,
so all merges are of the rewritten local branch tips.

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
   keeps `50.sqm`/`51.sqm`, Comick moves to `52.sqm`.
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
```

Resolve conflicts only on this branch: keep both sides of strings additions, keep every
tracker registered, keep the Recap migrations at `50.sqm`/`51.sqm`, and put the Comick
migration in `52.sqm`.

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
