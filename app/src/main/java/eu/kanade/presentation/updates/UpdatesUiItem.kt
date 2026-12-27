@file:Suppress("ktlint:standard:max-line-length")

package eu.kanade.presentation.updates

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.presentation.components.relativeDateText
import eu.kanade.presentation.manga.components.ChapterDownloadAction
import eu.kanade.presentation.manga.components.ChapterDownloadIndicator
import eu.kanade.presentation.manga.components.DotSeparatorText
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.presentation.util.chapterTitleOrNumber
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.updates.UpdatesItem
import eu.kanade.tachiyomi.ui.updates.UpdatesNovelGroup
import kotlinx.datetime.LocalDate
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.roundedfilled.Bookmark
import mihon.icons.materialsymbols.roundedfilled.Circle
import tachiyomi.domain.updates.model.UpdatesWithRelations
import tachiyomi.i18n.MR
import tachiyomi.i18n.novel.TDMR
import tachiyomi.presentation.core.components.material.DISABLED_ALPHA
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.selectedBackground

internal fun LazyListScope.updatesLastUpdatedItem(
    lastUpdated: Long,
) {
    item(key = "updates-lastUpdated") {
        UpdatesLastUpdatedHeader(
            lastUpdated = lastUpdated,
            modifier = Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null),
        )
    }
}

@Composable
internal fun UpdatesLastUpdatedHeader(
    lastUpdated: Long,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 6.dp),
    ) {
        Text(
            text = stringResource(MR.strings.updates_last_update_info, relativeTimeSpanString(lastUpdated)),
            fontStyle = FontStyle.Italic,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private data class UpdatesDateSection(
    val date: LocalDate?,
    val items: List<UpdatesItem>,
)

internal fun LazyListScope.updatesUiItems(
    uiModels: List<UpdatesUiModel>,
    selectionMode: Boolean,
    onUpdateSelected: (UpdatesItem, Boolean, Boolean) -> Unit,
    onClickCover: (UpdatesItem) -> Unit,
    onClickUpdate: (UpdatesItem) -> Unit,
    onDownloadChapter: (List<UpdatesItem>, ChapterDownloadAction) -> Unit,
    onDeleteLog: (UpdatesItem) -> Unit = {},
) {
    val sections = mutableListOf<UpdatesDateSection>()
    var currentDate: LocalDate? = null
    var currentItems = mutableListOf<UpdatesItem>()
    for (model in uiModels) {
        when (model) {
            is UpdatesUiModel.Header -> {
                if (currentItems.isNotEmpty()) {
                    sections.add(UpdatesDateSection(currentDate, currentItems))
                    currentItems = mutableListOf()
                }
                currentDate = model.date
            }
            is UpdatesUiModel.Item -> {
                currentItems.add(model.item)
            }
        }
    }
    if (currentItems.isNotEmpty()) {
        sections.add(UpdatesDateSection(currentDate, currentItems))
    }

    sections.forEachIndexed { secIdx, section ->
        if (section.date != null) {
            item(key = "updatesHeader-${section.date}-$secIdx") {
                val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val accent = if (isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(13.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent),
                    )
                    Text(
                        text = relativeDateText(section.date).uppercase(),
                        color = accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                    )
                }
            }
        }

        item(key = "updatesCard-${section.date}-$secIdx") {
            val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
            val cardBg = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface
            val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    section.items.forEachIndexed { idx, updatesItem ->
                        UpdatesUiItem(
                            update = updatesItem.update,
                            selected = updatesItem.selected,
                            readProgress = updatesItem.update.lastPageRead
                                .takeIf { !updatesItem.update.read && it > 0L }
                                ?.let {
                                    if (updatesItem.isNovel) {
                                        stringResource(
                                            TDMR.strings.chapter_progress_novel,
                                            it.toInt(),
                                        )
                                    } else {
                                        stringResource(
                                            MR.strings.chapter_progress,
                                            it + 1,
                                        )
                                    }
                                },
                            onLongClick = {
                                onUpdateSelected(updatesItem, !updatesItem.selected, true)
                            },
                            onClick = {
                                when {
                                    selectionMode -> onUpdateSelected(updatesItem, !updatesItem.selected, false)
                                    else -> onClickUpdate(updatesItem)
                                }
                            },
                            onClickCover = { onClickCover(updatesItem) }.takeIf { !selectionMode },
                            onDownloadChapter = { action: ChapterDownloadAction ->
                                onDownloadChapter(listOf(updatesItem), action)
                            }.takeIf { !selectionMode },
                            onDeleteLog = { onDeleteLog(updatesItem) }.takeIf { !selectionMode },
                            downloadStateProvider = updatesItem.downloadStateProvider,
                            downloadProgressProvider = updatesItem.downloadProgressProvider,
                        )
                        if (idx < section.items.lastIndex) {
                            HorizontalDivider(
                                color = dividerColor,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun UpdatesUiItem(
    update: UpdatesWithRelations,
    selected: Boolean,
    readProgress: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickCover: (() -> Unit)?,
    onDownloadChapter: ((ChapterDownloadAction) -> Unit)?,
    onDeleteLog: (() -> Unit)? = null,
    downloadStateProvider: () -> Download.State,
    downloadProgressProvider: () -> Int,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val unreadBlue = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0284C7)
    val unreadDot = if (isDark) Color(0xFF38BDF8) else Color(0xFF0EA5E9)
    val textAlpha = if (update.read) DISABLED_ALPHA else 1f

    Row(
        modifier = modifier
            .selectedBackground(selected)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    onLongClick()
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            )
            .height(62.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Square(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp)),
            data = update.coverData,
            onClick = onClickCover,
        )

        Column(
            modifier = Modifier
                .padding(horizontal = MaterialTheme.padding.medium)
                .weight(1f),
        ) {
            Text(
                text = update.mangaTitle,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = LocalContentColor.current.copy(alpha = textAlpha),
                overflow = TextOverflow.Ellipsis,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                var textHeight by remember { mutableIntStateOf(0) }
                if (!update.read) {
                    Icon(
                        imageVector = MaterialSymbols.RoundedFilled.Circle,
                        contentDescription = stringResource(MR.strings.unread),
                        modifier = Modifier
                            .height(8.dp)
                            .padding(end = 4.dp),
                        tint = unreadDot,
                    )
                }
                if (update.bookmark) {
                    Icon(
                        imageVector = MaterialSymbols.RoundedFilled.Bookmark,
                        contentDescription = stringResource(MR.strings.action_filter_bookmarked),
                        modifier = Modifier
                            .sizeIn(maxHeight = with(LocalDensity.current) { textHeight.toDp() - 2.dp }),
                        tint = unreadDot,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Text(
                    text = LocalContext.current.chapterTitleOrNumber(update.chapterName, update.chapterNumber),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (update.read) LocalContentColor.current.copy(alpha = DISABLED_ALPHA) else unreadBlue,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { textHeight = it.size.height },
                    modifier = Modifier
                        .weight(weight = 1f, fill = false),
                )
                if (readProgress != null) {
                    DotSeparatorText()
                    Text(
                        text = readProgress,
                        maxLines = 1,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalContentColor.current.copy(alpha = DISABLED_ALPHA),
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        ChapterDownloadIndicator(
            enabled = onDownloadChapter != null,
            modifier = Modifier.padding(start = 4.dp),
            downloadStateProvider = downloadStateProvider,
            downloadProgressProvider = downloadProgressProvider,
            onClick = { onDownloadChapter?.invoke(it) },
        )

        if (onDeleteLog != null) {
            IconButton(onClick = onDeleteLog) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Remove update log",
                )
            }
        }
    }
}

internal fun LazyListScope.updatesNovelGroups(
    groups: List<UpdatesNovelGroup>,
    onClickGroup: (Long) -> Unit,
    onDeleteGroup: (UpdatesNovelGroup) -> Unit = {},
) {
    if (groups.isEmpty()) return
    item(key = "updates-novel-groups-card") {
        val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val cardBg = if (isDark) Color(0xFF141823) else MaterialTheme.colorScheme.surface
        val cardBorder = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        val dividerColor = if (isDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                groups.forEachIndexed { idx, group ->
                    UpdatesNovelGroupItem(
                        group = group,
                        onClick = { onClickGroup(group.mangaId) },
                        onDeleteGroup = { onDeleteGroup(group) },
                    )
                    if (idx < groups.lastIndex) {
                        HorizontalDivider(
                            color = dividerColor,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdatesNovelGroupItem(
    group: UpdatesNovelGroup,
    onClick: () -> Unit,
    onDeleteGroup: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val unreadBlue = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0284C7)
    val unreadDot = if (isDark) Color(0xFF38BDF8) else Color(0xFF0EA5E9)

    Row(
        modifier = modifier
            .combinedClickable(onClick = onClick)
            .height(62.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MangaCover.Square(
            modifier = Modifier
                .padding(vertical = 8.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(10.dp)),
            data = group.coverUrl,
        )
        Column(
            modifier = Modifier
                .padding(horizontal = MaterialTheme.padding.medium)
                .weight(1f),
        ) {
            Text(
                text = group.mangaTitle,
                maxLines = 1,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (group.hasUnreadChapters) {
                    Icon(
                        imageVector = MaterialSymbols.RoundedFilled.Circle,
                        contentDescription = null,
                        modifier = Modifier
                            .height(8.dp)
                            .padding(end = 4.dp),
                        tint = unreadDot,
                    )
                }
                Text(
                    text = pluralStringResource(
                        TDMR.plurals.updates_new_chapters_latest_batch,
                        group.chapterCount,
                        group.chapterCount,
                    ),
                    maxLines = 1,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (group.hasUnreadChapters) unreadBlue else LocalContentColor.current.copy(alpha = DISABLED_ALPHA),
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onDeleteGroup) {
            Icon(
                imageVector = Icons.Outlined.Delete,
                contentDescription = "Remove update logs",
            )
        }
    }
}
