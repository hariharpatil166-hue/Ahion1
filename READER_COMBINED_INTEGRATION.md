# Scorpion Manga Reader — Combined Effects + 20 UI Presets Pack

Extract directly at your repository root (`SCORPION-MANGA-`). All 48 Kotlin files sit cleanly under:
- `app/src/main/java/eu/kanade/tachiyomi/ui/reader/ReaderCombinedOverlayView.kt` *(unified bridge)*
- `app/src/main/java/eu/kanade/tachiyomi/ui/reader/effects/` *(40 files · 34 independent effect modules)*
- `app/src/main/java/eu/kanade/tachiyomi/ui/reader/themes/` *(7 files · 20 config-driven UI presets)*

Zero extra Gradle dependencies; does not overwrite library UI files, `AmbientEffectsOverlay.kt`, or `.github/workflows/build_apk.yml`.

## What's Wired Together Automatically
- **`FX` button** opens the 34-module Effects picker (`Weather`, `Nature`, `Paper & Light`, `Page Turns`, `Chapters`, `Feedback`).
- **`UI` button** opens the 20-preset Reader Theme picker (`All (20)`, `Paper & Light`, `Dark`, `Stylized`, `Ergonomic`).
- **E-Ink (#18)** automatically freezes animated reader effects (`forceReduceMotion = resolvedPreset.disableMotion`).
- **AMOLED (#2)** auto-hide pauses while either the Effects dialog or Preset picker is open.
- **Zero page tinting:** UI presets never apply filters, tints, blur, or scrims over `mangaPageContent`. All 20 atmosphere effects default to OFF and stay faint in the center when enabled.
- **Reactive XML wrapper:** Updating `currentPage`, `chapterTitle`, `mangaTitle`, `totalPages`, or `mangaId` recomposes automatically.

## 1-Tag Setup (`activity_reader.xml`)
Add as the top child inside the root `FrameLayout`:
```xml
<eu.kanade.tachiyomi.ui.reader.ReaderCombinedOverlayView
    android:id="@+id/reader_combined_overlay"
    android:layout_width="match_parent"
    android:layout_height="match_parent" />
```
*(Or in Compose, wrap your viewer in `ReaderCombinedHost(...) { YourMangaPages() }`.)*

## Connect in `ReaderActivity.kt`
```kotlin
readerCombinedOverlay.updateState(
    mangaId = manga.id,
    mangaTitle = manga.title,
    chapterTitle = chapter.name,
    currentPage = currentPage,
    totalPages = totalPages,
)
readerCombinedOverlay.onNavigateBack = { finish() }
readerCombinedOverlay.onPageSeek = { page -> /* jump viewer to page */ }
readerCombinedOverlay.onPrevChapter = { /* load prev chapter */ }
readerCombinedOverlay.onNextChapter = { /* load next chapter */ }

// Center tap (essential for Zen #11 & AMOLED #2):
readerCombinedOverlay.toggleChrome()

// Feed cover for Cover Match (#14):
readerCombinedOverlay.updateCover(coverDrawable, manga.genre)

// Optional effect triggers (zero touch interception):
readerCombinedOverlay.triggerChapterChange(title = chapter.name)
readerCombinedOverlay.triggerTapRipple(event.x / width, event.y / height)
readerCombinedOverlay.triggerChapterFinished()
readerCombinedOverlay.onPageDrag(position)
readerCombinedOverlay.applyPageTurnToView(pageView, position, position > 0f, isRtl)

// Open either dialog directly from your own menu:
readerCombinedOverlay.openEffects()
readerCombinedOverlay.openPresets()
```
