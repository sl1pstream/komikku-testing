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
| Latest merge | `HEAD` — *Merge branch 'feat/rich-share-cards' (use Settings no-background icon in footer) into integration/search-trackers* (`e691a7aab4`: share cards draw the app icon used in the Settings/About screen (`ic_komikku`, no background) next to the "Shared with <App>" footer text, at the same height as the source icon slot (58f), placed after the text; corrected from `ic_launcher_foreground`). Previous: sharper source icon (`0d2bdf7c60`, drawable drawn directly), larger bare icon (`36ede7c0ff`), duplicate downloads fix (`b70ac3769a`), bare source icon (`31c689face`), source display style (`785816661f`, strings conflict resolved keeping both sides), glass clip fix (`ff9763016c`), glass blur fix + slider (`0b09096d15`), floating navbar glass (`efb7ffbde0`), floating navbar (`a1ae3506f7`), summary slides + swipe-down, habits/rhythm tiles, cover logging cleanup, genre exclusion, taste tweaks, tracker fallback revert, representative fix, cover referer fix, source-ready fix, stats perf, dedupe/repair, visual overhaul, millisecond fix |
| Local additions | None on this branch beyond the README: every fork change now lives on a feature/fix branch (this rebuild took the rewritten branch tips as they were, so no integration-only code commits are kept) |
| Branch state | Local rebuild from `master` (Case B in *Merging* below, because every branch was rebased onto the new `master`); all nine feature/fix branches were rebased onto `d8119342ea` and merged here, and `feat/shizuku-uninstall` (based on the same `d8119342ea`) merged on top (`39ec897fc1`, Case A), with its Shizuku-not-running fallback (`ec1e62b9b3`) merged again (`6b54fc2b89`, Case A), then replaced by a direct "Shizuku is not running" toast (`4a5928f6b9`, merged `793e591745`, Case A), and `feat/download-custom-range` (`99159392ef`, based on the same `master`, Case A) merged on top (`41d07adbea`), with its follow-up complexity refactor (`d74cf14e6a`) merged again (`d754a44c64`, Case A). The last push was `8c2b5cb277` (this branch) / `99159392ef` (`feat/download-custom-range`), so the refactor commit, its merge, and this README update are local only; pre-rebuild state saved as `backup/pre-sync-d8119342-integration-search-trackers` (`3119ba875b`); `backup/*` and remote-only branches excluded |
| Base | `master` at `d8119342ea`, level with upstream `komikku-app/komikku` after its `#2076` (agent-skill docs) commit; app code is unchanged since `#2069` (Gradle 9.8.2, AGP 9, compileSdk 37.2, built on JDK 21); this rebuild starts from that commit directly, so no `master` merge commit is needed |
| Branches | Every currently existing local `feat/*`, `feature/*`, `fix/*`, and optional `feat/rebrand` branch merged here; `feat/rebrand`, when present, would merge first; `backup/*` and remote-only branches excluded |
| Search | Upstream global-search fixes are in `master` (batched results through a channel, `searchId` guard, pinned/disabled checks without string building, and `#2068`'s `catch (Throwable)` that logs an extension's `Error` instead of crashing); the fork's `fix/global-search-resilience` is included, with a 30 s per-source deadline that starts once the request gets an IO slot, a 100-result cap, no database writes for a cancelled search, and a localized timeout message. The branch's timeout and cancellation catches sit in front of upstream's `Throwable` catch, so both still apply. The branch's own semaphore was dropped in this rebuild: upstream's `limitedParallelism(5)` already bounds concurrency, and the semaphore made upstream's `SearchScreenModelTest` time out. Its `onDispose` override was also removed: `ioCoroutineScope` already cancels the search scope on dispose |
| Trackers | Comick, MangaBaka and Local registered; user-configurable tracker order included. MangaBaka uses total chapters only for completed/cancelled series and follows the account's default list for new entries; Comick keeps imported decimal ratings |
| Recommendations | "See Recommendations" includes optional ComicK catalogue recommendations (`comickRecommendationsEnabled`, default off; title sent when no ComicK tracking link; tracker HID when attached; title-search fallback on 404) and MangaBaka similar titles (novel rows filtered); sources work for tracked and untracked manga when enabled |
| Share cards | Rich image share cards included, with Settings > Appearance > Share card options |
| Keep-alive | Opt-in battery-optimization keep-alive foreground service included in Settings > Advanced; starts on application startup when enabled |
| Achievements | 51-achievement port from Houri + local additions, with silent backfill, tier animations, sounds, and a user-configurable chapter goal. Chapter-goal progress shows actual counts above target (e.g. `36/20`); only the bar remains full. Completion badges count titles marked Completed on a connected tracker, and tracker-connect badges count distinct trackers with saved track rows (not just signed-in accounts); length badges count chapters from the library; high-volume badges at 100 / 250 / 500 / 1000, including exotic **I know a good therapist** |
| Covers | Custom covers are mirrored into the storage location's `covers` folder next to `downloads`, so they survive a reinstall or a backup restore when the same folder is reused. Covers already in the cache are migrated on the first start, and writes, hydration and deletion are serialized and atomic |
| Shizuku uninstall | Extensions uninstall silently (no system confirmation dialog) when the Shizuku installer is selected; ported from Kahon. The selected installer is always the uninstall method: if Shizuku is not running, uninstall shows the "Shizuku is not running" toast and does nothing. Private extensions and the legacy/PackageInstaller uninstall flows are unchanged |
| Custom range downloads | The manga screen Download menu gains a "Custom range" action (port from Yokai/TachiyomiJ2K): pick a starting then ending chapter in the list and everything in between downloads (already-downloaded chapters are skipped by the downloader); the toolbar ✕ or Back cancels |
| Recap | Monthly/yearly reading Recap stories (auto-advancing pages, every page savable as an image) plus a Statistics shelf, 12-month bar chart and activity heatmap. Backed by append-only per-session reading events (finished chapters only count; partial time counts), backfilled from legacy history; the legacy `history` table is unchanged |
| Build | `releaseTest` APKs built and signed from this branch |

Commit hashes and the table above describe the state at the time of writing; regenerate the
branch and update this section if it drifts.

## What it contains

| Branch | Purpose |
| --- | --- |
| `master` | Fork's master, synced with upstream. **Includes the upstream global-search fixes** (stuck sources, leaked search threads, result-update races). |
| `fix/global-search-resilience` | Fork's own search fix: per-source 30 s timeout that starts once the request gets an IO slot, a 100-result-per-source cap, no database writes for a cancelled search, and a localized message when a source times out |
| `feat/rich-share-cards` | Rich image share cards for manga |
| `feat/keep-alive-service` | Opt-in keep-alive foreground service |
| `feat/comick-tracker` | Comick tracker, plus ComicK catalogue recommendations in "See Recommendations" |
| `feat/mangabaka-tracker-clean` | MangaBaka tracker, plus MangaBaka similar titles in "See Recommendations" |
| `feat/tracker-ordering` | User-configurable tracker order (drag-to-reorder in Settings > Tracking) |
| `feat/local-tracker` | Local manga tracker (server-backed tracking) |
| `feat/achievements` | Houri-style achievements: 51-entry catalog, tier animations, toasts/sounds, silent backfill, rotating chapter goal; Bookworm / No-life / Please Touch Grass legendary + I know a good therapist exotic |
| `feat/covers-in-storage-dir` | Custom covers stored in the storage location (`covers/`), named after the entry with a stable source+url hash, and hydrated back into the cache on display |
| `feat/shizuku-uninstall` | Silent extension uninstalls via Shizuku (port from Kahon); only when Shizuku is the selected installer and the extension is an installed package. Shows the "Shizuku is not running" toast instead of uninstalling when Shizuku is stopped |
| `feat/download-custom-range` | Custom chapter range downloading from the manga screen Download menu (port from Yokai/TachiyomiJ2K) |
| `feat/reading-recap` | Reading Recap stories + Statistics charts/backfill events (migration renumbered to `50.sqm` at this merge) |

Conceptually the branch is just:

```
master  (upstream, d8119342ea)
  ├─ merge feat/achievements
  ├─ merge feat/rich-share-cards
  ├─ merge feat/keep-alive-service
  ├─ merge fix/global-search-resilience
  ├─ merge feat/tracker-ordering
  ├─ merge feat/mangabaka-tracker-clean
  ├─ merge feat/comick-tracker
  ├─ merge feat/local-tracker      ← tracker conflicts resolved here
  ├─ merge feat/covers-in-storage-dir
  ├─ merge feat/shizuku-uninstall
  ├─ merge feat/download-custom-range
  ├─ merge feat/reading-recap
  │    = integration/search-trackers
  └─ docs: integration README
```

The branch's history was last rebuilt from `master` at `d8119342ea` (upstream `#2076`, which only changes agent-skill docs); every feature/fix branch was rebased onto that commit first, so this rebuild merges only the rewritten branches. The fork's `fix/global-search-resilience` is separate and is not part of upstream `master`. `feat/shizuku-uninstall`, also based on `d8119342ea`, was merged on top afterwards without any rebase. `feat/download-custom-range`, also based on `d8119342ea`, was merged on top after that, again without any rebase.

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
   - `app/src/main/java/eu/kanade/domain/track/service/TrackPreferences.kt`
   - `i18n-kmk/src/commonMain/moko-resources/base/strings.xml`

   Deciding to keep **every** tracker registered is a property of the *combination*, not of
   any single feature. The resolution therefore lives in this branch's merge commits, and the
   feature branches stay untouched.
3. **Compatibility proof.** If the merge is clean — or resolves to a compiling build — the
   features are known to coexist at the code level.

## What this branch is *not*

- It does **not** stay in sync with `master` or the feature branches. Git only changes it
  when you tell it to; syncing `master` does not propagate here automatically.
- It should **never** be merged back into a feature branch. Merging is one-way:
  features → integration.
- It is **not** built by CI. `.github/workflows/build_push.yml` only triggers on `master`,
  and Actions has produced no runs on this fork.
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

This normally auto-merges, because the earlier conflict resolutions are already part of this
branch's history. If the tracker files conflict again, resolve them the same way: keep every
tracker.

### Case B — a branch was rewritten (force-push / rebase)

Rewriting a branch that is already merged here leaves the old commits in this branch's
ancestry. Rebuild the integration branch from scratch instead of merging. Use local branch
names (`feat/...`) instead of `origin/...` while the rewritten branches are local only;
`origin/...` still points at the old pre-rebase tips until they are pushed:

```bash
git checkout -B integration/search-trackers master
git merge origin/feat/achievements
git merge origin/feat/rich-share-cards
git merge origin/feat/keep-alive-service
git merge origin/fix/global-search-resilience
git merge origin/feat/tracker-ordering
git merge origin/feat/mangabaka-tracker-clean
git merge origin/feat/comick-tracker
# resolve TrackerManager.kt, TrackLoginActivity.kt, SettingsTrackingScreen.kt,
# TrackPreferences.kt, NetworkHelper.kt, App.kt and strings.xml
git merge origin/feat/local-tracker
git merge origin/feat/covers-in-storage-dir
```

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

APKs land in `app/build/outputs/apk/releaseTest/`. To make them installable locally:

```bash
cd app/build/outputs/apk/releaseTest
for f in *-releaseTest-unsigned.apk; do
  out="${f/-unsigned/-signed}"
  $HOME/Android/Sdk/build-tools/<version>/apksigner sign \
    --ks ~/.android/debug.keystore \
    --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias androiddebugkey --v4-signing-enabled false \
    --out "$out" "$f"
done
```

Because the debug keystore is used, uninstall any existing `app.komikku.rt` signed with a
different key before installing.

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
