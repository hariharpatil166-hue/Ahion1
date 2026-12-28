@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.library.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.tachiyomi.ui.theme.CategoryBackgroundConfig
import eu.kanade.tachiyomi.ui.theme.CategoryBackgroundStore
import eu.kanade.tachiyomi.ui.theme.CategoryBgMode
import eu.kanade.tachiyomi.ui.theme.GenreColorPalette
import eu.kanade.tachiyomi.ui.theme.LibraryUiPreset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.Manga
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private sealed interface BgSlide {
    val key: String
    val data: Any
    val genres: List<String>?

    data class Cover(val manga: Manga) : BgSlide {
        override val key: String = "cover_${manga.id}"
        override val data: Any = manga
        override val genres: List<String>? = manga.genre
    }

    data class LocalPhoto(val path: String) : BgSlide {
        override val key: String = "photo_$path"
        override val data: Any = File(path)
        override val genres: List<String>? = null
    }
}

@Composable
fun CategoryBackgroundLayer(
    categoryId: Long?,
    categoryManga: List<LibraryManga>,
    activePreset: LibraryUiPreset,
    modifier: Modifier = Modifier,
    genreBlendEnabled: Boolean = true,
    compact: Boolean = false,
    showOnlyIfExplicit: Boolean = false,
    configOverride: CategoryBackgroundConfig? = null,
) {
    val context = LocalContext.current
    remember(context) { CategoryBackgroundStore.ensureLoaded(context) }

    val globalCfg by CategoryBackgroundStore.globalConfig.collectAsState()
    val overrides by CategoryBackgroundStore.categoryConfigs.collectAsState()

    val config = configOverride ?: CategoryBackgroundStore.resolve(categoryId, globalCfg, overrides)
    val effectiveMode = if (showOnlyIfExplicit && config.mode == CategoryBgMode.PRESET_DEFAULT) {
        CategoryBgMode.OFF
    } else {
        CategoryBackgroundStore.effectiveMode(config, activePreset)
    }
    if (effectiveMode == CategoryBgMode.OFF) return

    val disableAnimations = activePreset.spec.disableAnimations
    val slides = remember(
        effectiveMode,
        categoryId,
        categoryManga,
        config.customImagePaths,
        config.selectedCustomIndex,
        config.staticCoverMangaId,
        config.shuffle,
        config.includeCustomInCoverSlideshow,
    ) {
        buildSlides(
            mode = effectiveMode,
            categoryId = categoryId,
            categoryManga = categoryManga,
            config = config,
        )
    }
    if (slides.isEmpty()) return

    val slideSignature = remember(slides) { slides.joinToString("|") { it.key } }
    var slideIndex by remember(slideSignature, effectiveMode) { mutableIntStateOf(0) }
    val safeIndex = slideIndex.coerceIn(0, slides.lastIndex)
    val currentSlide = slides[safeIndex]

    val isSlideshow = (effectiveMode == CategoryBgMode.COVER_SLIDESHOW || effectiveMode == CategoryBgMode.CUSTOM_SLIDESHOW) &&
        slides.size > 1

    LaunchedEffect(slideSignature, config.intervalSeconds, isSlideshow, compact) {
        if (!isSlideshow) return@LaunchedEffect
        val intervalMs = (config.intervalSeconds.coerceIn(2, 120) * 1000L)
        if (compact) {
            val staggerMs = (abs((categoryId ?: 0L).toInt()) % 6) * 750L
            delay(staggerMs)
        }
        while (true) {
            delay(intervalMs)
            slideIndex = (slideIndex + 1) % slides.size
        }
    }

    val motionScale = remember { Animatable(1.09f) }
    val motionPanX = remember { Animatable(0f) }
    val useKenBurns = config.kenBurns && !disableAnimations && !compact

    LaunchedEffect(currentSlide.key, useKenBurns, config.intervalSeconds, config.blurDp) {
        val minScale = if (config.blurDp > 0) 1.09f else 1.0f
        if (!useKenBurns) {
            motionScale.snapTo(minScale)
            motionPanX.snapTo(0f)
            return@LaunchedEffect
        }
        val durationMs = (config.intervalSeconds.coerceIn(2, 120) * 1000).coerceAtLeast(2500)
        val zoomIn = safeIndex % 2 == 0
        val startScale = if (zoomIn) minScale else minScale + 0.08f
        val endScale = if (zoomIn) minScale + 0.08f else minScale
        val startPan = if (zoomIn) -10f else 10f
        val endPan = if (zoomIn) 10f else -10f
        motionScale.snapTo(startScale)
        motionPanX.snapTo(startPan)
        launch {
            motionScale.animateTo(
                targetValue = endScale,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
        }
        launch {
            motionPanX.animateTo(
                targetValue = endPan,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
        }
    }

    val isAppDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isClassic = activePreset == LibraryUiPreset.CLASSIC
    val scrimTopColor = when {
        compact -> GenreColorPalette.ObsidianSurface
        isClassic && isAppDark -> Color(0xFF0B0E14)
        isClassic -> MaterialTheme.colorScheme.background
        else -> activePreset.spec.canvasTop
    }
    val scrimBottomColor = when {
        compact -> GenreColorPalette.ObsidianBackground
        isClassic && isAppDark -> GenreColorPalette.ObsidianBackground
        isClassic -> MaterialTheme.colorScheme.background
        else -> activePreset.spec.canvasBottom
    }
    val baseDim = if (compact) {
        (config.dimAlpha * 1.12f).coerceIn(0f, 0.95f)
    } else {
        config.dimAlpha.coerceIn(0f, 0.95f)
    }
    val effectiveBlurDp = if (compact) {
        config.blurDp.coerceAtMost(14)
    } else {
        config.blurDp
    }
    val effectiveGenreAlpha = config.genreBlendOpacity.coerceIn(0f, 0.80f)

    Box(modifier = modifier.fillMaxSize()) {
        Crossfade(
            targetState = currentSlide,
            animationSpec = if (disableAnimations) {
                snap()
            } else {
                tween(durationMillis = if (compact) 700 else 1000)
            },
            label = "categoryBgCrossfade",
        ) { slide ->
            val request = remember(slide.data, context) {
                ImageRequest.Builder(context)
                    .data(slide.data)
                    .crossfade(!disableAnimations)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = motionScale.value
                        scaleY = motionScale.value
                        translationX = motionPanX.value
                    }
                    .then(
                        if (effectiveBlurDp > 0) {
                            Modifier.blur(effectiveBlurDp.dp)
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        if (genreBlendEnabled && effectiveGenreAlpha > 0.005f) {
            val fallbackGenres = remember(categoryManga) {
                categoryManga.firstOrNull { !it.manga.genre.isNullOrEmpty() }?.manga?.genre
            }
            val activeGenres = currentSlide.genres?.takeIf { it.isNotEmpty() } ?: fallbackGenres
            val genreBrush = remember(activeGenres, scrimTopColor) {
                GenreColorPalette.composeBackdropBrush(
                    genres = activeGenres,
                    baseColor = scrimTopColor,
                    blendAlpha = 0.55f,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = effectiveGenreAlpha }
                    .background(genreBrush),
            )
        }

        if (baseDim > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to scrimTopColor.copy(alpha = (baseDim * 1.12f).coerceIn(0f, 0.96f)),
                            0.45f to scrimTopColor.copy(alpha = (baseDim * 0.78f).coerceIn(0f, 0.92f)),
                            1f to scrimBottomColor.copy(alpha = (baseDim * 1.24f).coerceIn(0f, 0.98f)),
                        ),
                    ),
            )
        }
    }
}

private fun buildSlides(
    mode: CategoryBgMode,
    categoryId: Long?,
    categoryManga: List<LibraryManga>,
    config: CategoryBackgroundConfig,
): List<BgSlide> {
    val existingCustom = config.existingCustomPaths()
    return when (mode) {
        CategoryBgMode.OFF,
        CategoryBgMode.PRESET_DEFAULT,
        -> emptyList()

        CategoryBgMode.CUSTOM_IMAGE -> {
            if (existingCustom.isEmpty()) {
                emptyList()
            } else {
                val idx = config.selectedCustomIndex.coerceIn(0, existingCustom.lastIndex)
                listOf(BgSlide.LocalPhoto(existingCustom[idx]))
            }
        }

        CategoryBgMode.CUSTOM_SLIDESHOW -> {
            val base = existingCustom.map { BgSlide.LocalPhoto(it) }
            if (config.shuffle && base.size > 1) {
                base.shuffled(Random((categoryId ?: 1L) * 31L + base.size))
            } else {
                base
            }
        }

        CategoryBgMode.STATIC_COVER -> {
            val match = config.staticCoverMangaId?.let { id ->
                categoryManga.firstOrNull { it.manga.id == id }
            } ?: categoryManga.firstOrNull { !it.manga.thumbnailUrl.isNullOrBlank() }
                ?: categoryManga.firstOrNull()
            if (match != null) listOf(BgSlide.Cover(match.manga)) else emptyList()
        }

        CategoryBgMode.COVER_SLIDESHOW -> {
            val uniqueManga = LinkedHashMap<Long, Manga>()
            categoryManga.forEach { libManga ->
                if (!libManga.manga.thumbnailUrl.isNullOrBlank()) {
                    uniqueManga[libManga.manga.id] = libManga.manga
                }
            }
            if (uniqueManga.isEmpty()) {
                categoryManga.forEach { libManga ->
                    uniqueManga[libManga.manga.id] = libManga.manga
                }
            }
            val coverSlides: List<BgSlide> = uniqueManga.values.map { BgSlide.Cover(it) }
            val photoSlides: List<BgSlide> = if (config.includeCustomInCoverSlideshow) {
                existingCustom.map { BgSlide.LocalPhoto(it) }
            } else {
                emptyList()
            }
            val combined = coverSlides + photoSlides
            if (config.shuffle && combined.size > 1) {
                combined.shuffled(Random((categoryId ?: 1L) * 131L + combined.size))
            } else {
                combined
            }
        }
    }
}

@Composable
fun CategoryBackgroundPickerDialog(
    onDismissRequest: () -> Unit,
    activeCategory: Category?,
    categoryManga: List<LibraryManga>,
    activePreset: LibraryUiPreset,
    genreBlendEnabled: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    remember(context) { CategoryBackgroundStore.ensureLoaded(context) }

    val globalCfg by CategoryBackgroundStore.globalConfig.collectAsState()
    val overrides by CategoryBackgroundStore.categoryConfigs.collectAsState()

    var editingCategoryScope by remember(activeCategory?.id) {
        mutableStateOf(activeCategory != null)
    }
    val safeCat = if (editingCategoryScope) activeCategory else null
    val scopeCategoryId: Long? = safeCat?.id
    val hasCatOverride = activeCategory?.id?.let { overrides.containsKey(it) } == true
    val activeCfg = if (safeCat != null) {
        overrides[safeCat.id] ?: globalCfg
    } else {
        globalCfg
    }
    val catLabel = activeCategory?.let { if (it.isSystemCategory) "Default" else it.name } ?: "Category"
    var isImporting by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        isImporting = true
        scope.launch {
            val saved = CategoryBackgroundStore.importImagesFromUris(
                context = context,
                categoryId = scopeCategoryId,
                uris = uris,
            )
            if (saved.isNotEmpty()) {
                CategoryBackgroundStore.addCustomImages(context, scopeCategoryId, saved)
            }
            isImporting = false
        }
    }

    val effectiveMode = CategoryBackgroundStore.effectiveMode(activeCfg, activePreset)
    val intervalOptions = remember { listOf(3, 5, 6, 8, 12, 20, 30) }
    val customPhotos = activeCfg.existingCustomPaths()

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Column {
                Text(
                    text = "Background & Transparency",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Picture, cover slideshow & live opacity sliders",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activeCategory != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = safeCat == null,
                            onClick = { editingCategoryScope = false },
                            label = { Text("All Categories", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                        FilterChip(
                            selected = safeCat != null,
                            onClick = { editingCategoryScope = true },
                            label = { Text(catLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                    if (safeCat != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (hasCatOverride) {
                                    "Custom settings for \"$catLabel\""
                                } else {
                                    "Inheriting global (${globalCfg.mode.shortLabel})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (hasCatOverride) {
                                TextButton(
                                    onClick = { CategoryBackgroundStore.setCategoryConfig(context, safeCat.id, null) },
                                ) {
                                    Text("Reset")
                                }
                            }
                        }
                    }
                }

                // Live miniature preview showing dim, blur, glass bar, and card opacity together
                val previewShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(126.dp)
                        .clip(previewShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(activePreset.spec.canvasTop, activePreset.spec.canvasBottom),
                            ),
                        )
                        .border(1.dp, activePreset.spec.tabBorder, previewShape),
                ) {
                    CategoryBackgroundLayer(
                        categoryId = scopeCategoryId,
                        categoryManga = categoryManga,
                        activePreset = activePreset,
                        genreBlendEnabled = genreBlendEnabled,
                        configOverride = activeCfg,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // Mini glass bar preview
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = activePreset.spec.tabSurface.copy(alpha = activeCfg.glassBarOpacity),
                        border = BorderStroke(
                            1.dp,
                            activePreset.spec.tabBorder.copy(alpha = activePreset.spec.tabBorder.alpha * (0.25f + 0.75f * activeCfg.glassBarOpacity).coerceIn(0f, 1f)),
                        ),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .height(26.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Glass Bar ${(activeCfg.glassBarOpacity * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = activePreset.spec.onSurface,
                            )
                            Text(
                                text = if (safeCat != null) catLabel else "All",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = activePreset.spec.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    // Mini card preview
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = activePreset.spec.surface.copy(alpha = activeCfg.cardOpacity),
                        border = BorderStroke(
                            1.dp,
                            activePreset.spec.tabBorder.copy(alpha = activePreset.spec.tabBorder.alpha * (0.20f + 0.80f * activeCfg.cardOpacity).coerceIn(0f, 1f)),
                        ),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(8.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "Card ${(activeCfg.cardOpacity * 100f).roundToInt()}% · Dim ${(activeCfg.dimAlpha * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = activePreset.spec.onSurface,
                            )
                            Text(
                                text = activeCfg.summaryLabel(activePreset),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = activePreset.spec.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Quick transparency presets
                Text(
                    text = "TRANSPARENCY PRESETS",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val quickLevels = listOf(
                        "Crystal" to listOf(0.00f, 0.25f, 0.10f, 0.45f),
                        "Frosted" to listOf(0.35f, 0.58f, 0.24f, 0.72f),
                        "Balanced" to listOf(0.58f, 0.80f, 0.32f, 0.92f),
                        "Solid" to listOf(0.85f, 1.00f, 0.40f, 1.00f),
                    )
                    quickLevels.forEach { (label, vals) ->
                        val matches = abs(activeCfg.dimAlpha - vals[0]) < 0.03f &&
                            abs(activeCfg.glassBarOpacity - vals[1]) < 0.03f &&
                            abs(activeCfg.cardOpacity - vals[3]) < 0.03f
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (matches) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (matches) MaterialTheme.colorScheme.primary else Color.Transparent,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                        it.copy(
                                            dimAlpha = vals[0],
                                            glassBarOpacity = vals[1],
                                            genreBlendOpacity = vals[2],
                                            cardOpacity = vals[3],
                                        )
                                    }
                                },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 7.dp, horizontal = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 11.sp,
                                    fontWeight = if (matches) FontWeight.Bold else FontWeight.Medium,
                                    color = if (matches) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // Always-visible Transparency Sliders
                TransparencySliderRow(
                    title = "Background Dim / Overlay",
                    valueLabel = if (activeCfg.dimAlpha <= 0.005f) "0% (Clear)" else "${(activeCfg.dimAlpha * 100f).roundToInt()}%",
                    value = activeCfg.dimAlpha,
                    range = 0f..0.95f,
                    onChange = { v ->
                        CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                            it.copy(dimAlpha = v)
                        }
                    },
                )
                TransparencySliderRow(
                    title = "Glass Bar Opacity",
                    valueLabel = if (activeCfg.glassBarOpacity <= 0.005f) "0% (Clear)" else "${(activeCfg.glassBarOpacity * 100f).roundToInt()}%",
                    value = activeCfg.glassBarOpacity,
                    range = 0f..1f,
                    onChange = { v ->
                        CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                            it.copy(glassBarOpacity = v)
                        }
                    },
                )
                TransparencySliderRow(
                    title = "Genre Blend Opacity",
                    valueLabel = if (activeCfg.genreBlendOpacity <= 0.005f) "0% (Off)" else "${(activeCfg.genreBlendOpacity * 100f).roundToInt()}%",
                    value = activeCfg.genreBlendOpacity,
                    range = 0f..0.80f,
                    onChange = { v ->
                        CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                            it.copy(genreBlendOpacity = v)
                        }
                    },
                )
                TransparencySliderRow(
                    title = "Card Opacity (Hub & Panels)",
                    valueLabel = if (activeCfg.cardOpacity <= 0.005f) "0% (Clear)" else "${(activeCfg.cardOpacity * 100f).roundToInt()}%",
                    value = activeCfg.cardOpacity,
                    range = 0f..1f,
                    onChange = { v ->
                        CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                            it.copy(cardOpacity = v)
                        }
                    },
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                Text(
                    text = "BACKGROUND MODE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryBgMode.entries.chunked(3).forEach { rowModes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rowModes.forEach { mode ->
                                val selected = activeCfg.mode == mode
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                                it.copy(mode = mode)
                                            }
                                        },
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = mode.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = activeCfg.mode.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (activeCfg.mode == CategoryBgMode.CUSTOM_IMAGE ||
                    activeCfg.mode == CategoryBgMode.CUSTOM_SLIDESHOW ||
                    activeCfg.mode == CategoryBgMode.COVER_SLIDESHOW
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "MY PHOTOS (${customPhotos.size})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (customPhotos.isNotEmpty()) {
                            TextButton(
                                onClick = { CategoryBackgroundStore.clearCustomImages(context, scopeCategoryId) },
                            ) {
                                Text("Clear all")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { photoPickerLauncher.launch("image/*") },
                        enabled = !isImporting,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isImporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Saving photo(s)...")
                        } else {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pick Photo(s) from Phone")
                        }
                    }
                    if (customPhotos.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            customPhotos.forEachIndexed { idx, path ->
                                val isPicked = activeCfg.mode == CategoryBgMode.CUSTOM_IMAGE &&
                                    activeCfg.selectedCustomIndex.coerceIn(0, customPhotos.lastIndex) == idx
                                Box(
                                    modifier = Modifier
                                        .size(width = 66.dp, height = 88.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isPicked) 2.dp else 1.dp,
                                            color = if (isPicked) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable {
                                            CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                                it.copy(
                                                    selectedCustomIndex = idx,
                                                    mode = if (it.mode == CategoryBgMode.CUSTOM_SLIDESHOW || it.mode == CategoryBgMode.COVER_SLIDESHOW) {
                                                        it.mode
                                                    } else {
                                                        CategoryBgMode.CUSTOM_IMAGE
                                                    },
                                                )
                                            }
                                        },
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(File(path))
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (isPicked) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(4.dp)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable {
                                                CategoryBackgroundStore.removeCustomImage(context, scopeCategoryId, path)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = "Remove photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeCfg.mode == CategoryBgMode.STATIC_COVER) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Text(
                        text = "CHOOSE A COVER FROM THIS CATEGORY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (categoryManga.isEmpty()) {
                        Text(
                            text = "No titles in this category yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val previewItems = remember(categoryManga) { categoryManga.take(40) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            previewItems.forEach { libManga ->
                                val isPicked = activeCfg.staticCoverMangaId == libManga.manga.id
                                Box(
                                    modifier = Modifier
                                        .size(width = 66.dp, height = 92.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            width = if (isPicked) 2.dp else 1.dp,
                                            color = if (isPicked) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        .clickable {
                                            CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                                it.copy(staticCoverMangaId = libManga.manga.id)
                                            }
                                        },
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(libManga.manga)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = libManga.manga.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (isPicked) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (effectiveMode == CategoryBgMode.COVER_SLIDESHOW || effectiveMode == CategoryBgMode.CUSTOM_SLIDESHOW) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Text(
                        text = "SLIDESHOW SPEED (${activeCfg.intervalSeconds}s PER SLIDE)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        intervalOptions.forEach { sec ->
                            FilterChip(
                                selected = activeCfg.intervalSeconds == sec,
                                onClick = {
                                    CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                        it.copy(intervalSeconds = sec)
                                    }
                                },
                                label = { Text("${sec}s") },
                            )
                        }
                    }

                    BgSwitchRow(
                        title = "Shuffle slide order",
                        checked = activeCfg.shuffle,
                        onToggle = {
                            CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                it.copy(shuffle = !it.shuffle)
                            }
                        },
                    )
                    BgSwitchRow(
                        title = "Subtle zoom motion",
                        checked = activeCfg.kenBurns,
                        onToggle = {
                            CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                it.copy(kenBurns = !it.kenBurns)
                            }
                        },
                    )
                    if (effectiveMode == CategoryBgMode.COVER_SLIDESHOW) {
                        BgSwitchRow(
                            title = "Include my custom photos",
                            checked = activeCfg.includeCustomInCoverSlideshow,
                            onToggle = {
                                CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                    it.copy(includeCustomInCoverSlideshow = !it.includeCustomInCoverSlideshow)
                                }
                            },
                        )
                    }
                }

                if (effectiveMode != CategoryBgMode.OFF) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    TransparencySliderRow(
                        title = "Background Blur",
                        valueLabel = if (activeCfg.blurDp == 0) "Sharp" else "${activeCfg.blurDp} dp",
                        value = activeCfg.blurDp.toFloat(),
                        range = 0f..24f,
                        onChange = { value ->
                            CategoryBackgroundStore.updateConfig(context, scopeCategoryId) {
                                it.copy(blurDp = value.roundToInt())
                            }
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Done")
            }
        },
    )
}

@Composable
private fun TransparencySliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
        )
    }
}

@Composable
private fun BgSwitchRow(
    title: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
        )
    }
}
