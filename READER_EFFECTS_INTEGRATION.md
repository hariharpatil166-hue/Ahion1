# Manga Reader Effects Pack (34 Independent Modules)

Extract directly at the root of `SCORPION-MANGA-`. Every file is under:
`app/src/main/java/eu/kanade/tachiyomi/ui/reader/effects/`

## Modules Included (All Off by Default)
### Atmosphere — Weather (7, `AtmosphereSlot.WEATHER_NATURE`)
1. `LightRainModule.kt`
2. `SlidingDropletsModule.kt`
3. `DistantStormModule.kt` (rare, dim single flash on a 12.5s cycle, max 0.12 alpha)
4. `GentleSnowfallModule.kt`
5. `DriftingFogModule.kt`
6. `AutumnLeavesModule.kt`
7. `FallingSakuraModule.kt`

### Atmosphere — Nature & Night (6, `AtmosphereSlot.WEATHER_NATURE`)
8. `FirefliesModule.kt`
9. `TwinklingStarsModule.kt`
10. `RisingEmbersModule.kt`
11. `UnderwaterBubblesModule.kt`
12. `SwayingLeafShadowsModule.kt`
13. `SunbeamsDustModule.kt`

### Atmosphere — Paper & Light (7, `AtmosphereSlot.PAPER_LIGHT`)
14. `PaperGrainModule.kt` (static, 0 fps)
15. `AgedYellowedEdgesModule.kt` (static, 0 fps)
16. `SoftVignetteModule.kt` (static, 0 fps)
17. `NightWarmthFilterModule.kt` (static, 0 fps)
18. `CandlelightFlickerModule.kt` (slow breathing glow)
19. `ReadingLampSpotlightModule.kt` (static, 0 fps)
20. `FilmGrainModule.kt` (4 cached frames @ 10 fps)

### Page Turns (7)
21. `PageCurlEffectModule.kt`
22. `SlideParallaxEffectModule.kt`
23. `QuickCrossfadeEffectModule.kt` (150 ms)
24. `StackUnderlayEffectModule.kt`
25. `TwoPageBookFlipEffectModule.kt`
26. `SmoothWebtoonScrollEffectModule.kt`
27. `PanelGuidedZoomEffectModule.kt`

### Chapter Changes (5)
28. `InkSplashRevealModule.kt`
29. `ScreentoneDotWipeModule.kt`
30. `DiagonalPanelSliceModule.kt`
31. `ChapterTitleCardSlamModule.kt`
32. `CoverGrowTransitionModule.kt`

### Feedback (2)
33. `InkRippleTapModule.kt`
34. `ScreentoneBurstFinishModule.kt`

## Quick Hookup into `ReaderActivity.kt` / Viewers (4 One-Liners)

1. **Add the non-blocking overlay to `activity_reader.xml` (top layer inside root `FrameLayout`):**
```xml
<eu.kanade.tachiyomi.ui.reader.effects.ReaderEffectsOverlayView
    android:id="@+id/reader_effects_overlay"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:clickable="false"
    android:focusable="false" />
```
*(Or in a Compose reader screen, add `ReaderEffectsHostOverlay()` inside your root `Box`.)*

2. **Open the settings dialog from any Reader menu button:**
```kotlin
ReaderEffectsController.openSettings(this)
```

3. **Drive page turns from `PagerViewer` / `PageTransformer` (optional):**
```kotlin
ReaderEffectsController.onPageDrag(position)
ReaderEffectsController.applyPageTurnToView(
    context = page.context,
    view = page,
    progress = position,
    isIncoming = position > 0f,
    isRtl = isRtl,
)
```

4. **Trigger chapter transitions & feedback (zero touch interception):**
```kotlin
// On chapter load / change:
ReaderEffectsController.triggerChapterChange(title = chapter.name)

// Inside your existing tap listener (normalized 0f..1f):
ReaderEffectsController.triggerTapRipple(event.x / width, event.y / height)

// On finishing the last page of a chapter:
ReaderEffectsController.triggerChapterFinished()
```
