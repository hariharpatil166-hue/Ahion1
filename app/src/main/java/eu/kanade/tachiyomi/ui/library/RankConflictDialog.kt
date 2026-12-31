package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class RankConflictChoice {
    /** Share targetRank with existing entries (tie allowed; nobody else moves). */
    JOIN_RANK,

    /** Take targetRank exclusively; push existing entries at targetRank and below down by +1. */
    TAKE_AND_SHIFT,
}

sealed interface RankApplyResult {
    data class Applied(
        val ranks: Map<Long, Int>,
        val shiftedCount: Int = 0,
    ) : RankApplyResult

    data class Conflict(
        val targetRank: Int,
        val conflictingMangaIds: List<Long>,
    ) : RankApplyResult
}

/**
 * Resolves leaderboard rank assignment (#0/#1 = best, higher number = lower rank).
 * Coerces negative values to 0 to match FilteredLibraryStore.setEntryRanks.
 */
fun resolveRankUpdate(
    current: Map<Long, Int>,
    targetIds: Set<Long>,
    targetRank: Int,
    choice: RankConflictChoice? = null,
): RankApplyResult {
    if (targetIds.isEmpty()) return RankApplyResult.Applied(current)
    val safeRank = targetRank.coerceAtLeast(0)

    // Exclude selected manga so re-saving their own rank never triggers a false conflict
    val conflicts = current
        .filter { (id, r) -> id !in targetIds && r == safeRank }
        .keys
        .toList()

    if (conflicts.isEmpty() || choice == RankConflictChoice.JOIN_RANK) {
        val updated = current.toMutableMap()
        targetIds.forEach { updated[it] = safeRank }
        return RankApplyResult.Applied(ranks = updated, shiftedCount = 0)
    }

    if (choice == null) {
        return RankApplyResult.Conflict(
            targetRank = safeRank,
            conflictingMangaIds = conflicts,
        )
    }

    // TAKE_AND_SHIFT:
    // If moving a single entry UP from an exclusive old rank (e.g., #13 -> #10), shift only
    // #10..#12 so entries below #13 stay untouched and don't create a gap.
    // Otherwise (unranked, tied, moving down, or multi-select), shift all r >= safeRank by +1.
    val singleId = targetIds.singleOrNull()
    val oldRank = singleId?.let { current[it] }
    val hasPeersAtOldRank = oldRank != null &&
        current.any { (id, r) -> id != singleId && r == oldRank }
    val upperBound = if (oldRank != null && safeRank < oldRank && !hasPeersAtOldRank) {
        oldRank
    } else {
        null
    }

    var shiftedCount = 0
    val updated = current.toMutableMap()
    for ((id, r) in current) {
        if (id in targetIds) continue
        if (r >= safeRank && (upperBound == null || r < upperBound)) {
            updated[id] = r + 1
            shiftedCount++
        }
    }
    targetIds.forEach { updated[it] = safeRank }

    return RankApplyResult.Applied(ranks = updated, shiftedCount = shiftedCount)
}

@Composable
fun RankConflictDialog(
    targetLabel: String,
    targetRank: Int,
    conflictingTitles: List<String>,
    onDismissRequest: () -> Unit,
    onJoinRank: () -> Unit,
    onTakeAndShift: () -> Unit,
) {
    val existingPreview = remember(conflictingTitles) {
        if (conflictingTitles.size <= 3) {
            conflictingTitles.joinToString(", ")
        } else {
            conflictingTitles.take(3).joinToString(", ") + " +${conflictingTitles.size - 3} more"
        }
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Rank #$targetRank is already taken") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$existingPreview already holds rank #$targetRank. Choose how to place $targetLabel:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = onTakeAndShift,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Upgrade to #$targetRank (push others down)")
                }
                OutlinedButton(
                    onClick = onJoinRank,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Join rank #$targetRank (tie)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        },
    )
}
