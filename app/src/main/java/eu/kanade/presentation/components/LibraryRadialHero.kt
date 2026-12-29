package eu.kanade.presentation.library.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.ui.library.LibraryItem
import tachiyomi.domain.library.model.LibraryManga
import tachiyomi.domain.manga.model.MangaCover
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
 * As [collapseProgress] moves from 0f (top) to 1f (scrolled down), the circle smoothly shrinks
 * inward and slides upward.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryRadialHero(
    centerItem: LibraryItem,
    orbitItems: List<LibraryItem>,
    entryRanks: Map<Long, Int>,
    selection: Set<Long>,
    collapseProgress: Float,
    onClick: (LibraryManga) -> Unit,
    onLongClick: (LibraryManga) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = collapseProgress.coerceIn(0f, 1f)
    val density = LocalDensity.current

    // Shrink & slide-up values driven directly by scroll progress
    val scale = 1f - (0.52f * progress) // 1.0 -> 0.48
    val slideUpPx = with(density) { (76.dp * progress).toPx() }
    val alpha = (1f - progress * 0.85f).coerceIn(0.15f, 1f)

    val orbitRadiusDp: Dp = lerp(124.dp, 54.dp, progress)
    val orbitRadiusPx = with(density) { orbitRadiusDp.toPx() }
    val centerSize: Dp = lerp(112.dp, 76.dp, progress)
    val orbitSize: Dp = lerp(68.dp, 46.dp, progress)

    val ringColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f * (1f - progress * 0.5f))
    val glowColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(352.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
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
                    .widthIn(max = 148.dp),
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
