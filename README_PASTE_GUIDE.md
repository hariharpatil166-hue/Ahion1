# Scorpion Transparency Controls & Category Bar Options Pack (v4)

Extract at your repository root, or upload each file to its exact path below.

## What's New in v4
### 1. True Transparency Sliders (Global & Per-Category)
Found under **`BG`** pill in the quick bar, **Drawer -> `UI & Effects` -> `Background & Transparency`**, or **Filter -> `UI & FX` -> `Background & Transparency`**:
- **Quick Transparency Presets:** `Crystal`, `Frosted`, `Balanced`, `Solid`
- **Background Dim / Overlay (`0%–95%`):** `0%` leaves the picture/slideshow sharp and bright with zero scrim overlay
- **Glass Bar Opacity (`0%–100%`):** Top bar, 4-icon capsule, category bar, quick preset bar, and Hub pills
- **Genre Blend Opacity (`0%–80%`):** Strength of the genre-tinted color wash over backgrounds
- **Card Opacity (`0%–100%`):** Opacity of Cinematic Hub cards, Hero spotlight card, and preview panels

### 2. Category Bar Style Options (Just Like Navigation Bar)
Found under the **`Tabs`** pill in the quick bar, **Drawer -> `UI & Effects` -> `Category Bar Style`**, or **Filter -> `UI & FX` -> `Category Bar Style`**:
- **6 Styles:** `Standard Bar`, `Floating Pill`, `Floating Card`, `Floating Chips` (no bar behind chips), `Minimal Underline` (clean text + accent line), `Compact Chips`
- **4 Positions:** `Auto`, `Top`, `Bottom (Thumb Zone)`, `Beside Top 4 Icons`
- **4-Icon Side (when inline):** `Auto`, `4 Icons Right`, `4 Icons Left`
- **Size / Density:** `Compact`, `Normal`, `Cozy`
- **Item Counts:** `Auto` (app setting), `Always Show`, `Always Hide`
- **Corner Radius** (`0–28 dp` or Auto), **Side Margin** (`0–20 dp`), **Show Border** toggle, **Glass Bar Opacity** slider, and **Reset**

## Files Included (13 code/workflow files)
### New Files (Create)
1. `app/src/main/java/eu/kanade/tachiyomi/ui/theme/CategoryBarStyleStore.kt`
2. `app/src/main/java/eu/kanade/presentation/library/components/CategoryBarStyleDialog.kt`

### Create or Replace
3. `app/src/main/java/eu/kanade/tachiyomi/ui/theme/CategoryBackgroundStore.kt`
4. `app/src/main/java/eu/kanade/presentation/library/components/CategoryBackgroundUi.kt`
5. `app/src/main/java/eu/kanade/tachiyomi/ui/theme/LibraryUiPresetStore.kt`
6. `app/src/main/java/eu/kanade/presentation/library/components/LibraryPresetPicker.kt`
7. `app/src/main/java/eu/kanade/presentation/library/components/LibraryTabs.kt`
8. `app/src/main/java/eu/kanade/presentation/library/components/LibraryContent.kt`
9. `app/src/main/java/eu/kanade/presentation/library/LibrarySettingsDialog.kt`
10. `app/src/main/java/eu/kanade/tachiyomi/ui/library/FilteredLibraryBar.kt`
11. `app/src/main/java/eu/kanade/tachiyomi/ui/library/LibraryTab.kt`
12. `app/src/main/java/eu/kanade/presentation/library/components/CinematicLibraryHub.kt`
13. `.github/workflows/build_apk.yml`

## Unchanged Files
`AmbientEffectsOverlay.kt`, `GenreColorPalette.kt`, `LibraryPreferences.kt`, `LibraryViewModel.kt`, `app/build.gradle.kts`, and `.github/workflows/release.yml` require no changes.
