@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.tachiyomi.ui.reader.effects

import eu.kanade.tachiyomi.ui.reader.effects.modules.chapter.ChapterTitleCardSlamModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.chapter.CoverGrowTransitionModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.chapter.DiagonalPanelSliceModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.chapter.InkSplashRevealModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.chapter.ScreentoneDotWipeModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.feedback.InkRippleTapModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.feedback.ScreentoneBurstFinishModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.nature.FirefliesModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.nature.RisingEmbersModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.nature.SunbeamsDustModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.nature.SwayingLeafShadowsModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.nature.TwinklingStarsModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.nature.UnderwaterBubblesModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns.PageCurlEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns.PanelGuidedZoomEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns.QuickCrossfadeEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns.SlideParallaxEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns.SmoothWebtoonScrollEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns.StackUnderlayEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.pageturns.TwoPageBookFlipEffectModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight.AgedYellowedEdgesModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight.CandlelightFlickerModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight.FilmGrainModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight.NightWarmthFilterModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight.PaperGrainModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight.ReadingLampSpotlightModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.paperlight.SoftVignetteModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.weather.AutumnLeavesModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.weather.DistantStormModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.weather.DriftingFogModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.weather.FallingSakuraModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.weather.GentleSnowfallModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.weather.LightRainModule
import eu.kanade.tachiyomi.ui.reader.effects.modules.weather.SlidingDropletsModule

object ReaderEffectsRegistry {

    // 7 Weather modules (AtmosphereSlot.WEATHER_NATURE)
    val weatherModules: List<AtmosphereEffectModule> = listOf(
        LightRainModule,
        SlidingDropletsModule,
        DistantStormModule,
        GentleSnowfallModule,
        DriftingFogModule,
        AutumnLeavesModule,
        FallingSakuraModule,
    )

    // 6 Nature & Night modules (AtmosphereSlot.WEATHER_NATURE)
    val natureModules: List<AtmosphereEffectModule> = listOf(
        FirefliesModule,
        TwinklingStarsModule,
        RisingEmbersModule,
        UnderwaterBubblesModule,
        SwayingLeafShadowsModule,
        SunbeamsDustModule,
    )

    val weatherAndNatureModules: List<AtmosphereEffectModule> = weatherModules + natureModules

    // 7 Paper & Light modules (AtmosphereSlot.PAPER_LIGHT)
    val paperLightModules: List<AtmosphereEffectModule> = listOf(
        PaperGrainModule,
        AgedYellowedEdgesModule,
        SoftVignetteModule,
        NightWarmthFilterModule,
        CandlelightFlickerModule,
        ReadingLampSpotlightModule,
        FilmGrainModule,
    )

    // All 20 Atmosphere modules
    val atmosphereModules: List<AtmosphereEffectModule> = weatherAndNatureModules + paperLightModules

    // 7 Page Turn modules
    val pageTurnModules: List<PageTurnEffectModule> = listOf(
        PageCurlEffectModule,
        SlideParallaxEffectModule,
        QuickCrossfadeEffectModule,
        StackUnderlayEffectModule,
        TwoPageBookFlipEffectModule,
        SmoothWebtoonScrollEffectModule,
        PanelGuidedZoomEffectModule,
    )

    // 5 Chapter Change modules
    val chapterChangeModules: List<ChapterChangeEffectModule> = listOf(
        InkSplashRevealModule,
        ScreentoneDotWipeModule,
        DiagonalPanelSliceModule,
        ChapterTitleCardSlamModule,
        CoverGrowTransitionModule,
    )

    // 2 Feedback modules
    val feedbackModules: List<FeedbackEffectModule> = listOf(
        InkRippleTapModule,
        ScreentoneBurstFinishModule,
    )

    // Total: 34 independent effect modules
    val allModules: List<ReaderEffectModule> =
        atmosphereModules + pageTurnModules + chapterChangeModules + feedbackModules

    private val modulesById: Map<String, ReaderEffectModule> = allModules.associateBy { it.id }

    fun byId(id: String): ReaderEffectModule? = modulesById[id]
}
