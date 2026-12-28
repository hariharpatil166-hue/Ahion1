@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.library.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.category.visualName
import eu.kanade.tachiyomi.ui.theme.CategoryBarConfig
import eu.kanade.tachiyomi.ui.theme.CategoryBarStyle
import tachiyomi.domain.category.model.Category
import tachiyomi.presentation.core.components.material.TabText

@Composable
internal fun LibraryTabs(
    categories: List<Category>,
    pagerState: PagerState,
    getItemCountForCategory: (Category) -> Int?,
    onTabItemClick: (Int) -> Unit,
) {
    if (categories.isEmpty()) return
    val currentPageIndex = pagerState.currentPage.coerceIn(0, categories.lastIndex)
    PrimaryScrollableTabRow(
        selectedTabIndex = currentPageIndex,
        edgePadding = 0.dp,
    ) {
        categories.forEachIndexed { index, category ->
            Tab(
                selected = currentPageIndex == index,
                onClick = { onTabItemClick(index) },
                text = {
                    TabText(
                        text = category.visualName,
                        badgeCount = getItemCountForCategory(category),
                    )
                },
                unselectedContentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun StyledCategoryTabs(
    categories: List<Category>,
    pagerState: PagerState,
    getItemCountForCategory: (Category) -> Int?,
    onTabItemClick: (Int) -> Unit,
    barConfig: CategoryBarConfig,
    barSurfaceColor: Color,
    barBorderColor: Color,
    accentColor: Color,
    onSurfaceColor: Color,
    barOpacity: Float,
    presetCornerDp: Int,
    disableAnimations: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (categories.isEmpty()) return
    val clampedOpacity = barOpacity.coerceIn(0f, 1f)
    val borderScale = (0.25f + 0.75f * clampedOpacity).coerceIn(0f, 1f)
    val corner = barConfig.resolveCornerDp(presetCornerDp).dp
    val effectiveMargin = when (barConfig.style) {
        CategoryBarStyle.STANDARD -> barConfig.floatingMarginDp.coerceAtMost(12).dp
        CategoryBarStyle.MINIMAL_UNDERLINE -> 0.dp
        else -> barConfig.floatingMarginDp.dp
    }
    val effectiveBorder = if (barConfig.showBorder && clampedOpacity > 0.01f) {
        BorderStroke(1.dp, barBorderColor.copy(alpha = barBorderColor.alpha * borderScale))
    } else if (barConfig.showBorder) {
        BorderStroke(1.dp, barBorderColor.copy(alpha = barBorderColor.alpha * 0.35f))
    } else {
        null
    }

    when (barConfig.style) {
        CategoryBarStyle.STANDARD -> {
            val currentPageIndex = pagerState.currentPage.coerceIn(0, categories.lastIndex)
            Surface(
                shape = RoundedCornerShape(corner),
                color = barSurfaceColor.copy(alpha = clampedOpacity),
                border = effectiveBorder,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = effectiveMargin, vertical = 4.dp),
            ) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = currentPageIndex,
                    containerColor = Color.Transparent,
                    edgePadding = 0.dp,
                    divider = {},
                ) {
                    categories.forEachIndexed { index, category ->
                        Tab(
                            selected = currentPageIndex == index,
                            onClick = { onTabItemClick(index) },
                            text = {
                                TabText(
                                    text = category.visualName,
                                    badgeCount = getItemCountForCategory(category),
                                )
                            },
                            unselectedContentColor = onSurfaceColor,
                        )
                    }
                }
            }
        }
        CategoryBarStyle.CAPSULE_CHIPS,
        CategoryBarStyle.MINIMAL_UNDERLINE,
        -> {
            CompactInlineCategoryTabs(
                categories = categories,
                pagerState = pagerState,
                getItemCountForCategory = getItemCountForCategory,
                onTabItemClick = onTabItemClick,
                accentColor = accentColor,
                onSurfaceColor = onSurfaceColor,
                cornerRadius = corner,
                disableAnimations = disableAnimations,
                barStyle = barConfig.style,
                pillHeightDp = barConfig.density.heightDp.dp,
                fontSizeSp = barConfig.density.fontSizeSp,
                itemHPadDp = barConfig.density.hPadDp.dp,
                showBorder = barConfig.showBorder,
                chipSurfaceColor = barSurfaceColor,
                chipBorderColor = barBorderColor,
                barOpacity = clampedOpacity,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = effectiveMargin, vertical = 2.dp),
            )
        }
        CategoryBarStyle.FLOATING_PILL,
        CategoryBarStyle.FLOATING_CARD,
        CategoryBarStyle.COMPACT_CHIPS,
        -> {
            val elevation = when {
                disableAnimations || clampedOpacity < 0.10f -> 0.dp
                barConfig.style == CategoryBarStyle.FLOATING_CARD -> 6.dp
                barConfig.style == CategoryBarStyle.FLOATING_PILL -> 4.dp
                else -> 1.dp
            }
            Surface(
                shape = RoundedCornerShape(corner),
                color = barSurfaceColor.copy(alpha = clampedOpacity),
                border = effectiveBorder,
                shadowElevation = elevation,
                modifier = modifier
                    .fillMaxWidth()
                    .padding(horizontal = effectiveMargin, vertical = 4.dp),
            ) {
                CompactInlineCategoryTabs(
                    categories = categories,
                    pagerState = pagerState,
                    getItemCountForCategory = getItemCountForCategory,
                    onTabItemClick = onTabItemClick,
                    accentColor = accentColor,
                    onSurfaceColor = onSurfaceColor,
                    cornerRadius = corner,
                    disableAnimations = disableAnimations,
                    barStyle = barConfig.style,
                    pillHeightDp = if (barConfig.style == CategoryBarStyle.COMPACT_CHIPS) {
                        (barConfig.density.heightDp - 4).coerceAtLeast(26).dp
                    } else {
                        barConfig.density.heightDp.dp
                    },
                    fontSizeSp = barConfig.density.fontSizeSp,
                    itemHPadDp = barConfig.density.hPadDp.dp,
                    showBorder = barConfig.showBorder,
                    chipSurfaceColor = barSurfaceColor,
                    chipBorderColor = barBorderColor,
                    barOpacity = clampedOpacity,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun CompactInlineCategoryTabs(
    categories: List<Category>,
    pagerState: PagerState,
    getItemCountForCategory: (Category) -> Int?,
    onTabItemClick: (Int) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onSurfaceColor: Color = MaterialTheme.colorScheme.onSurface,
    cornerRadius: Dp = 18.dp,
    disableAnimations: Boolean = false,
    modifier: Modifier = Modifier,
    barStyle: CategoryBarStyle = CategoryBarStyle.FLOATING_PILL,
    pillHeightDp: Dp = 34.dp,
    fontSizeSp: Int = 12,
    itemHPadDp: Dp = 10.dp,
    showBorder: Boolean = true,
    chipSurfaceColor: Color = MaterialTheme.colorScheme.surface,
    chipBorderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    barOpacity: Float = 0.80f,
) {
    if (categories.isEmpty()) return
    val currentPageIndex = pagerState.currentPage.coerceIn(0, categories.lastIndex)
    val listState = rememberLazyListState()
    val clampedOpacity = barOpacity.coerceIn(0f, 1f)
    val borderScale = (0.25f + 0.75f * clampedOpacity).coerceIn(0f, 1f)

    LaunchedEffect(currentPageIndex, categories.size) {
        if (categories.isNotEmpty() && currentPageIndex in categories.indices) {
            if (disableAnimations) {
                listState.scrollToItem(currentPageIndex)
            } else {
                listState.animateScrollToItem(currentPageIndex)
            }
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(if (barStyle == CategoryBarStyle.CAPSULE_CHIPS) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(
            items = categories,
            key = { _, category -> "inline_cat_${category.id}" },
        ) { index, category ->
            val selected = currentPageIndex == index
            val count = getItemCountForCategory(category)
            if (barStyle == CategoryBarStyle.MINIMAL_UNDERLINE) {
                Column(
                    modifier = Modifier
                        .height(pillHeightDp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onTabItemClick(index) }
                        .padding(horizontal = itemHPadDp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = category.visualName,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = fontSizeSp.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accentColor else onSurfaceColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (count != null) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = (fontSizeSp - 2).coerceAtLeast(9).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) accentColor.copy(alpha = 0.90f) else onSurfaceColor.copy(alpha = 0.52f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .width(if (selected) 26.dp else 0.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (selected) accentColor else Color.Transparent),
                    )
                }
            } else {
                val pillShape = RoundedCornerShape(cornerRadius)
                val bgColor = when {
                    selected -> accentColor.copy(alpha = (0.18f + 0.14f * clampedOpacity).coerceIn(0.16f, 0.36f))
                    barStyle == CategoryBarStyle.CAPSULE_CHIPS -> chipSurfaceColor.copy(alpha = (clampedOpacity * 0.78f).coerceIn(0f, 0.94f))
                    else -> Color.Transparent
                }
                val borderStroke = when {
                    !showBorder -> null
                    selected -> BorderStroke(1.dp, accentColor.copy(alpha = 0.70f))
                    barStyle == CategoryBarStyle.CAPSULE_CHIPS -> BorderStroke(
                        1.dp,
                        chipBorderColor.copy(alpha = chipBorderColor.alpha * borderScale),
                    )
                    else -> null
                }
                Surface(
                    shape = pillShape,
                    color = bgColor,
                    border = borderStroke,
                    modifier = Modifier
                        .height(pillHeightDp)
                        .clip(pillShape)
                        .clickable { onTabItemClick(index) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = itemHPadDp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = category.visualName,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = fontSizeSp.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) accentColor else onSurfaceColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (count != null) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = (fontSizeSp - 2).coerceAtLeast(9).sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) accentColor.copy(alpha = 0.90f) else onSurfaceColor.copy(alpha = 0.52f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
