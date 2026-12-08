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
| Latest merge | `34ff4e40a` — *Merge branch 'feat/keep-alive-service' into integration/search-trackers*; `feat/achievements` `26e006b1f` preserves chapter-goal counts above target; all currently existing `feat/*`, `feature/*`, `fix/*`, and optional `feat/rebrand` branches are checked; `feat/rebrand` is absent; `master` remains merged at `3b0a0b632a` |
| Local additions | `feat/achievements` tracker completion/reopened fixes `a5fd170f20` + chapter-goal overflow display `26e006b1f`; `feat/keep-alive-service` startup adjustment `5682d803c`, integration copy `b6ea06d21`; source feature checkout committed separately |
| Branch state | Pushed to origin; all local non-backup branches synced; `backup/*`, removed rebrand/checker, and remote-only branches excluded |
| Base | `master` at `a4e8a62831`, synced with upstream `komikku-app/komikku`; `master` was merged here as `3b0a0b632a` |
| Branches | Every currently existing local `feat/*`, `feature/*`, `fix/*`, and optional `feat/rebrand` branch merged here; `feat/rebrand`, when present, would merge first; `backup/*` and remote-only branches excluded |
| Search | Upstream global-search fixes are in `master`; the fork's `fix/global-search-resilience` is included, with the per-source deadline started after the request acquires a permit and a localized timeout message |
| Trackers | Comick, MangaBaka and Local registered; user-configurable tracker order included |
| Share cards | Rich image share cards included, with Settings > Appearance > Share card options |
| Keep-alive | Opt-in battery-optimization keep-alive foreground service included in Settings > Advanced; starts on application startup when enabled |
| Achievements | 47-achievement port from Houri, with silent backfill, tier animations, sounds, and a user-configurable chapter goal. Chapter-goal progress shows actual counts above target (e.g. `36/20`); only the bar remains full. Completion badges count titles marked Completed on a connected tracker; length badges count chapters from the library |
| Covers | Custom covers are mirrored into the storage location's `covers` folder next to `downloads`, so they survive a reinstall or a backup restore when the same folder is reused. Covers already in the cache are migrated on the first start, and writes, hydration and deletion are serialized and atomic |
| Build | `releaseTest` APKs built and signed from this branch |

Commit hashes and the table above describe the state at the time of writing; regenerate the
branch and update this section if it drifts.

## What it contains

| Branch | Purpose |
| --- | --- |
| `master` | Fork's master, synced with upstream. **Includes the upstream global-search fixes** (stuck sources, leaked search threads, result-update races). |
| `fix/global-search-resilience` | Fork's own search fix: per-source timeouts (deadline starts once the request holds a permit), cancellation on dispose, result cap, semaphore-limited IO, and a localized message when a source times out |
| `feat/rich-share-cards` | Rich image share cards for manga |
| `feat/keep-alive-service` | Opt-in keep-alive foreground service |
| `feat/comick-tracker` | Comick tracker |
| `feat/mangabaka-tracker-clean` | MangaBaka tracker |
| `feat/tracker-ordering` | User-configurable tracker order (drag-to-reorder in Settings > Tracking) |
| `feat/local-tracker` | Local manga tracker (server-backed tracking) |
| `feat/achievements` | Houri-style achievements: 47-entry catalog, tier animations, toasts/sounds, silent backfill, rotating chapter goal |
| `feat/covers-in-storage-dir` | Custom covers stored in the storage location (`covers/`), named after the entry with a stable source+url hash, and hydrated back into the cache on display |

Conceptually the branch is just:

```
master  (upstream, a4e8a62831)
  ├─ merge feat/achievements
  ├─ merge feat/rich-share-cards
  ├─ merge feat/keep-alive-service
  ├─ merge fix/global-search-resilience
  ├─ merge feat/tracker-ordering
  ├─ merge feat/mangabaka-tracker-clean
  ├─ merge feat/comick-tracker
  ├─ merge feat/local-tracker      ← tracker conflicts resolved here
  ├─ merge feat/covers-in-storage-dir
  │    = integration/search-trackers
  └─ docs: integration README
```

The branch's history was last rebuilt from `master` at `75966120e7`; this update merges
`master` at `a4e8a62831` and the rebased feature/fix branches on top of that history. The
fork's `fix/global-search-resilience` is separate and is not part of upstream `master`.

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
ancestry. Rebuild the integration branch from scratch instead of merging:

```bash
git checkout -B integration/search-trackers master
git merge origin/feat/rich-share-cards
git merge origin/feat/keep-alive-service
git merge origin/fix/global-search-resilience
git merge origin/feat/tracker-ordering
git merge origin/feat/mangabaka-tracker-clean
git merge origin/feat/comick-tracker
# resolve TrackerManager.kt, TrackLoginActivity.kt, SettingsTrackingScreen.kt,
# TrackPreferences.kt and strings.xml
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
