# Scorpion UI Presets, Both-Ways UI & Effects, Inline Category Bar & Direct Release Pack

Every file in this ZIP mirrors its exact path inside your repository.
Extract it at the root of your repo, or upload each file manually to the path listed below.

## Files Included (8 code/workflow files)

### Create (New Files)
1. `app/src/main/java/eu/kanade/tachiyomi/ui/theme/LibraryUiPresetStore.kt`
   - 10 library presets (Classic Default, Cinematic Media Hub, and presets 01-08)
   - `SharedPreferences` + `StateFlow` persistence with global and per-category overrides
2. `app/src/main/java/eu/kanade/presentation/library/components/LibraryPresetPicker.kt`
   - `LibraryPresetQuickBar`, `LibraryPresetPickerDialog`, `LibraryPresetSettingsSection`
   - `LibraryQuickEffectsSection` (Cinematic Hub, Genre Blend, Cover Borders, Top Bar Style, Nav Bar Style, Library Effect, Category Effects, Effect Intensity)

### Replace (Existing Files)
3. `app/src/main/java/eu/kanade/presentation/library/components/LibraryTabs.kt`
   - Adds `CompactInlineCategoryTabs` for the top bar beside the 4 icons (plus empty-list safety guard)
4. `app/src/main/java/eu/kanade/tachiyomi/ui/library/FilteredLibraryBar.kt`
   - Restores a 2-tab drawer: **Libraries** (with compact Quick Filters) | **UI & Effects** (all UI presets, Top Bar Style, Cover Borders, Cinematic Hub, Genre Blend, Nav Bar Style, Library/Category Effects & Intensity)
   - Updates `FilteredLibraryTopBar` to place the scrollable category bar right beside the 4-icon capsule in both **Top-Right Corner (4 Icons)** and **Top-Left Corner (4 Icons)** styles
5. `app/src/main/java/eu/kanade/presentation/library/components/LibraryContent.kt`
   - Applies UI presets, canvas decoration, quick preset bar, optional `externalPagerState`, and `hideCategoryTabs` (prevents duplicate category bars)
6. `app/src/main/java/eu/kanade/presentation/library/LibrarySettingsDialog.kt`
   - Adds the 6th **UI & FX** tab with both the 10-preset visual picker and quick UI/Effects controls
7. `app/src/main/java/eu/kanade/tachiyomi/ui/library/LibraryTab.kt`
   - Hoists `libraryPagerState`, syncs all stores (`CinematicUiStore`, `AmbientEffectStore`, `LibraryUiExtrasStore`, `LibraryUiPresetStore`), wires inline category bar beside the 4 top icons, and passes preset + quick-effects hooks
8. `.github/workflows/build_apk.yml`
   - Auto-increments version, signs with your existing 4 secrets (`SIGNING_KEY`, `ALIAS`, `KEY_STORE_PASSWORD`, `KEY_PASSWORD`), and publishes a live GitHub Release directly on push to `main`, `v*` tags, or manual runs

## Unchanged Files (Kept Fully Compatible)
- `AmbientEffectsOverlay.kt` (no changes — your Settings screen keeps working with all shared `StateFlow` stores)
- `GenreColorPalette.kt` (no changes)
- `CinematicLibraryHub.kt` (no changes)
- `LibraryPreferences.kt`, `LibraryViewModel.kt`, `app/build.gradle.kts`, `.github/workflows/release.yml`

## Where You Can Toggle UI & Effects ("Both Ways")
1. **App Settings** (unchanged, still synced via shared stores)
2. **Library Drawer -> `UI & Effects` tab** (1 swipe from the left or tap Menu icon)
3. **Filter button -> `UI & FX` tab** (1 tap from top bar)
4. **Quick Preset Bar** directly inside the library (toggleable on/off)

## Category Bar Beside Top 4 Icons
- Activate **Top-Right Corner (4 Icons)** or **Top-Left Corner (4 Icons)** from **Drawer -> `UI & Effects` -> Top Bar Style** (or **Filter -> `UI & FX` -> Top Bar Style**, or App Settings).
- In regular library view, the category bar automatically moves beside the 4-icon capsule (`[Categories] [4 Icons]` or `[4 Icons] [Categories]`) and hides the duplicate row below.
- Search, selection mode, and Cinematic Media Hub keep their full-width header/pills cleanly.

## GitHub Release Check
- Under **Settings -> Actions -> General -> Workflow permissions**, confirm **Read and write permissions** is enabled.
- If your default branch is `master` instead of `main`, change `- main` to `- master` in `.github/workflows/build_apk.yml`.
