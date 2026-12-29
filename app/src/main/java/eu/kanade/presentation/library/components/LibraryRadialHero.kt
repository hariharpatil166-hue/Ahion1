package eu.kanade.presentation.library.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.ui.library.LibraryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaCover
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * SharedPreferences-backed settings for switching between:
 * - Radial Circle Hero UI (true)
 * - Previous Center-Featured Equally-Spaced Grid UI (false)
 * with per-category disable support and customizable circle size (70% .. 160%, default 125%).
 */
object LibraryRadialPrefs {
    private const val PREFS_NAME = "library_radial_ui_prefs"
    private const val KEY_USE_RADIAL = "use_radial_circle_ui"
    private const val KEY_CIRCLE_SCALE = "radial_circle_scale_percent"
    private const val KEY_DISABLED_CATEGORIES = "radial_disabled_categories"

    const val MIN_SCALE_PERCENT = 70
    const val MAX_SCALE_PERCENT = 160
    const val DEFAULT_SCALE_PERCENT = 125

    private var loaded = false

    private val _useRadialCircleUi = MutableStateFlow(true)
    val useRadialCircleUi: StateFlow<Boolean> = _useRadialCircleUi.asStateFlow()

    private val _circleScalePercent = MutableStateFlow(DEFAULT_SCALE_PERCENT)
    val circleScalePercent: StateFlow<Int> = _circleScalePercent.asStateFlow()

    private val _disabledCategoryIds = MutableStateFlow<Set<Long>>(emptySet())
    val disabledCategoryIds: StateFlow<Set<Long>> = _disabledCategoryIds.asStateFlow()

    private val _activeCategoryId = MutableStateFlow<Long?>(null)
    val activeCategoryId: StateFlow<Long?> = _activeCategoryId.asStateFlow()

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _useRadialCircleUi.value = prefs.getBoolean(KEY_USE_RADIAL, true)
        _circleScalePercent.value = prefs
            .getInt(KEY_CIRCLE_SCALE, DEFAULT_SCALE_PERCENT)
            .coerceIn(MIN_SCALE_PERCENT, MAX_SCALE_PERCENT)
        val rawSet = prefs.getStringSet(KEY_DISABLED_CATEGORIES, emptySet()).orEmpty()
        _disabledCategoryIds.value = rawSet.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun setActiveCategoryId(categoryId: Long?) {
        _activeCategoryId.value = categoryId
    }

    fun setUseRadialCircleUi(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        _useRadialCircleUi.value = enabled
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_USE_RADIAL, enabled)
            .apply()
    }

    fun setCategoryRadialEnabled(context: Context, categoryId: Long, enabled: Boolean) {
        ensureLoaded(context)
        val updated = _disabledCategoryIds.value.toMutableSet()
        if (enabled) {
            updated.remove(categoryId)
        } else {
            updated.add(categoryId)
        }
        _disabledCategoryIds.value = updated
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_DISABLED_CATEGORIES, updated.map { it.toString() }.toSet())
            .apply()
    }

    fun setCircleScalePercent(context: Context, percent: Int) {
        ensureLoaded(context)
        val clamped = percent.coerceIn(MIN_SCALE_PERCENT, MAX_SCALE_PERCENT)
        _circleScalePercent.value = clamped
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_CIRCLE_SCALE, clamped)
            .apply()
    }
}

internal data class RadialLibrarySplit(
    val centerItem: LibraryItem?,
    val orbitItems: List<LibraryItem>,
    val remainingItems: List<LibraryItem>,
)

/**
 * Splits library items into:
 * - [centerItem]: highest-ranked manga (lowest rank number) or most recently read if unranked
 * - [orbitItems]: up to [maxOrbitCount] next highest-ranked / most recently read mangas forming a circle
 * - [remainingItems]: the rest of the library shown in the equally-spaced grid below
 */
internal fun splitForRadialHero(
    items: List<LibraryItem>,
    entryRanks: Map<Long, Int>,
    maxOrbitCount: Int = 6,
): RadialLibrarySplit {
    if (items.size < 2) {
        return RadialLibrarySplit(
            centerItem = null,
            orbitItems = emptyList(),
            remainingItems = items,
        )
    }

    val prioritized = items.sortedWith(
        compareBy<LibraryItem> { entryRanks[it.libraryManga.manga.id] ?: Int.MAX_VALUE }
            .thenByDescending { it.libraryManga.lastRead?.toEpochMilliseconds() ?: Long.MIN_VALUE },
    )

    val center = prioritized.first()
    val orbit = prioritized.drop(1).take(maxOrbitCount)
    val heroIds = buildSet {
        add(center.libraryManga.manga.id)
        orbit.forEach { add(it.libraryManga.manga.id) }
    }
    val remaining = items.filter { it.libraryManga.manga.id !in heroIds }

    return RadialLibrarySplit(
        centerItem = center,
        orbitItems = orbit,
        remainingItems = remaining,
    )
}

/**
 * Displays the highest-ranked manga in the center with surrounding mangas arranged in a circle.
 * Includes a compact Circle UI Switch in the top-right corner so it can be turned off directly.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryRadialHero(
    centerItem: LibraryItem,
    orbitItems: List<LibraryItem>,
    entryRanks: Map<Long, Int>,
    selection: Set<Long>,
    collapseProgress: Float,
    circleScalePercent: Int = LibraryRadialPrefs.DEFAULT_SCALE_PERCENT,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    onDisableCircleUi: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val progress = collapseProgress.coerceIn(0f, 1f)
    val density = LocalDensity.current
    val sizeMultiplier = (circleScalePercent / 100f).coerceIn(0.7f, 1.6f)

    // Shrink & slide-up values driven directly by scroll progress
    val scrollScale = 1f - (0.52f * progress) // 1.0 -> 0.48
    val slideUpPx = with(density) { (84.dp * progress).toPx() }
    val alpha = (1f - progress * 0.85f).coerceIn(0.15f, 1f)

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val accentBlue = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
    val pillBg = if (isDark) Color(0xCC141823) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f * (1f - progress * 0.5f))
    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val centerExpanded = (118.dp * sizeMultiplier).coerceIn(82.dp, 176.dp)
        val centerCollapsed = (76.dp * sizeMultiplier).coerceIn(54.dp, 112.dp)
        val orbitExpanded = (72.dp * sizeMultiplier).coerceIn(50.dp, 108.dp)
        val orbitCollapsed = (46.dp * sizeMultiplier).coerceIn(34.dp, 68.dp)

        val maxSafeRadius = ((maxWidth - orbitExpanded) / 2f - 10.dp).coerceAtLeast(80.dp)
        val expandedRadius = minOf(132.dp * sizeMultiplier, maxSafeRadius)
        val collapsedRadius = (expandedRadius * 0.44f).coerceAtLeast(48.dp)

        val orbitRadiusDp: Dp = lerp(expandedRadius, collapsedRadius, progress)
        val orbitRadiusPx = with(density) { orbitRadiusDp.toPx() }
        val centerSize: Dp = lerp(centerExpanded, centerCollapsed, progress)
        val orbitSize: Dp = lerp(orbitExpanded, orbitCollapsed, progress)
        val containerHeight = (expandedRadius * 2f) + orbitExpanded + 40.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(containerHeight)
                .graphicsLayer {
                    scaleX = scrollScale
                    scaleY = scrollScale
                    translationY = -slideUpPx
                    this.alpha = alpha
                },
            contentAlignment = Alignment.Center,
        ) {
            // Subtle orbital ring + ambient glow behind the center manga
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = center,
                        radius = orbitRadiusPx * 1.35f,
                    ),
                    radius = orbitRadiusPx * 1.35f,
                    center = center,
                )
                drawCircle(
                    color = ringColor,
                    radius = orbitRadiusPx,
                    center = center,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }

            // Orbiting mangas arranged evenly in a 360-degree circle around the center
            val count = orbitItems.size
            orbitItems.forEachIndexed { index, item ->
                val angleRad = (2.0 * PI * index / count) - (PI / 2.0)
                val offsetX = (cos(angleRad) * orbitRadiusPx).roundToInt()
                val offsetY = (sin(angleRad) * orbitRadiusPx).roundToInt()

                val manga = item.libraryManga.manga
                val isSelected = manga.id in selection
                val rank = entryRanks[manga.id]

                RadialMangaNode(
                    item = item,
                    rank = rank,
                    isSelected = isSelected,
                    size = orbitSize,
                    isCenter = false,
                    onClick = { onClick(item.libraryManga) },
                    onLongClick = { onLongClick(item.libraryManga) },
                    modifier = Modifier.offset { IntOffset(offsetX, offsetY) },
                )
            }

            // Center featured (highest-ranked) manga
            val centerManga = centerItem.libraryManga.manga
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RadialMangaNode(
                    item = centerItem,
                    rank = entryRanks[centerManga.id],
                    isSelected = centerManga.id in selection,
                    size = centerSize,
                    isCenter = true,
                    onClick = { onClick(centerItem.libraryManga) },
                    onLongClick = { onLongClick(centerItem.libraryManga) },
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .widthIn(max = 160.dp),
                ) {
                    Text(
                        text = centerManga.title,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            // Quick Circle UI Switch tucked in top-right corner
            if (onDisableCircleUi != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 1.dp, bottom = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Circle",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentBlue,
                        )
                        Switch(
                            checked = true,
                            onCheckedChange = { checked ->
                                if (!checked) onDisableCircleUi()
                            },
                            modifier = Modifier.scale(0.72f),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF0D1017),
                                checkedTrackColor = accentBlue,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RadialMangaNode(
    item: LibraryItem,
    rank: Int?,
    isSelected: Boolean,
    size: Dp,
    isCenter: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val manga = item.libraryManga.manga
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.secondary
        isCenter -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val borderWidth = if (isCenter || isSelected) 2.5.dp else 1.5.dp

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = MangaCover(
                mangaId = manga.id,
                sourceId = manga.source,
                isMangaFavorite = manga.favorite,
                url = manga.thumbnailUrl,
                lastModified = manga.coverLastModified,
            ),
            contentDescription = manga.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .shadow(
                    elevation = if (isCenter) 10.dp else 4.dp,
                    shape = CircleShape,
                    clip = false,
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(borderWidth, borderColor, CircleShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
        )

        if (rank != null) {
            RankBadge(
                rank = rank,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp),
            )
        } else if (item.badges.unreadCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp),
            ) {
                UnreadBadge(count = item.badges.unreadCount)
            }
        }
    }
}
