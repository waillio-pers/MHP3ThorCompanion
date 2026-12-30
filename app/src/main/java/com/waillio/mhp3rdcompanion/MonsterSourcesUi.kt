package com.waillio.mhp3rdcompanion

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.waillio.mhp3rdcompanion.data.*

@Composable
internal fun MonsterSourceRows(
    sources: List<MaterialSource>,
    onMonster: (String) -> Unit
) {
    if (sources.isEmpty()) return
    val projection = remember(sources) { sources.monsterPresentationProjection() }
    var showAll by rememberSaveable { mutableStateOf(false) }
    SourceGroupHeader(
        "Monster Rewards · ${projection.monsterCount} ${if (projection.monsterCount == 1) "monster" else "monsters"}"
    )
    val visible = if (projection.monsterCount > 6) projection.monsters.take(6) else projection.monsters
    Column(Modifier.fillMaxWidth().testTag("item-monster-rewards-groups"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        visible.forEach { group ->
            MonsterSourceGroupCard(group, onMonster)
        }
        if (projection.monsterCount > 6) {
            PreviewFooter(
                moreLabel = "+${projection.monsterCount - 6} more",
                actionLabel = "View all ${projection.monsterCount}",
                tag = "item-monster-rewards-view-all",
                moreTag = "item-monster-rewards-more",
                onAction = { showAll = true }
            )
        }
    }
    if (showAll) {
        MonsterSourceViewAllDialog(
            projection = projection,
            onDismiss = { showAll = false },
            onMonster = { id ->
                showAll = false
                onMonster(id)
            }
        )
    }
}

@Composable
internal fun SmallMonsterSourceRows(
    sources: List<MaterialSource>,
    onSmallMonster: (String) -> Unit
) {
    if (sources.isEmpty()) return
    val projection = remember(sources) { sources.smallMonsterPresentationProjection() }
    var showAll by rememberSaveable { mutableStateOf(false) }
    SourceGroupHeader(
        "Small Monster · ${projection.monsterCount} ${if (projection.monsterCount == 1) "monster" else "monsters"}"
    )
    Column(
        Modifier.fillMaxWidth().testTag("item-small-monster-sources-groups"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        projection.monsters.take(smallMonsterVisibleGroupCount(projection.monsterCount)).forEach { group ->
            SmallMonsterSourceGroupCard(group, onSmallMonster)
        }
        if (projection.monsterCount > SMALL_MONSTER_INLINE_LIMIT) {
            PreviewFooter(
                moreLabel = "+${projection.monsterCount - SMALL_MONSTER_INLINE_LIMIT} more",
                actionLabel = "View all ${projection.monsterCount}",
                tag = "item-small-monster-sources-view-all",
                moreTag = "item-small-monster-sources-more",
                onAction = { showAll = true }
            )
        }
    }
    if (showAll) {
        SmallMonsterSourceViewAllDialog(
            projection = projection,
            onDismiss = { showAll = false },
            onSmallMonster = { id ->
                showAll = false
                onSmallMonster(id)
            }
        )
    }
}

@Composable
private fun SmallMonsterSourceGroupCard(
    group: SmallMonsterSourceMonsterProjection,
    onSmallMonster: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    ParchmentSurface(modifier.fillMaxWidth().testTag("item-small-monster-source-group-${group.smallMonsterId}")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable { onSmallMonster(group.smallMonsterId) }
                    .testTag("item-small-monster-source-monster-${group.smallMonsterId}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(group.monsterName, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${group.entries.size} reward ${if (group.entries.size == 1) "entry" else "entries"}",
                        color = AppColors.Ink.copy(alpha = .68f), style = AppType.Metadata, maxLines = 1
                    )
                }
                Icon(Icons.Default.ChevronRight, "Open ${group.monsterName}", tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(3.dp))
            group.methods.forEach { method ->
                Text(
                    method.label,
                    color = AppColors.Ink,
                    style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 1.dp)
                        .testTag("item-small-monster-source-method-${group.smallMonsterId}-${method.method}"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                method.directEntries.forEach { entry -> SmallMonsterSourceEntryRow(entry, group.smallMonsterId, onSmallMonster) }
                method.conditionGroups.forEachIndexed { index, condition ->
                    Text(
                        condition.label ?: "Special condition",
                        color = AppColors.Ink.copy(alpha = .78f),
                        style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.fillMaxWidth().padding(start = 5.dp, top = 2.dp, bottom = 1.dp)
                            .testTag("item-small-monster-source-condition-${group.smallMonsterId}-${method.method}-$index"),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    condition.entries.forEach { entry -> SmallMonsterSourceEntryRow(entry, group.smallMonsterId, onSmallMonster) }
                }
            }
        }
    }
}

@Composable
private fun SmallMonsterSourceEntryRow(
    entry: SmallMonsterSourceContextEntryProjection,
    smallMonsterId: String,
    onSmallMonster: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable { onSmallMonster(smallMonsterId) }
            .padding(start = 7.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            .testTag("item-small-monster-source-${entry.rawRelationIdentity}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val rank = entry.context
        if (rank != null) {
            Surface(
                color = when (rank) {
                    RewardContext.LOW -> Color(0xFFD6E4F3)
                    RewardContext.HIGH -> Color(0xFFF0D0C8)
                    else -> AppColors.ParchmentDeep.copy(alpha = .52f)
                },
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    smallMonsterContextLabel(rank),
                    color = when (rank) {
                        RewardContext.LOW -> AppColors.Steel
                        RewardContext.HIGH -> AppColors.Crimson
                        else -> AppColors.Ink
                    },
                    style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    maxLines = 1
                )
            }
        }
        Text(
            buildList {
                entry.chance?.let { add("$it%") }
                entry.quantity?.takeIf { it != 1 }?.let { add("×$it") }
            }.joinToString(" · "),
            color = AppColors.Crimson,
            style = AppType.Metadata,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SmallMonsterSourceViewAllDialog(
    projection: SmallMonsterItemSourceProjection,
    onDismiss: () -> Unit,
    onSmallMonster: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    TrackedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ParchmentSurface(
            modifier = Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f)
                .testTag("item-small-monster-sources-modal"),
            border = AppDimens.CardBorder.let { BorderStroke(it, AppColors.ParchmentDeep) }
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 5.dp, top = 8.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Small Monster · ${projection.monsterCount} monsters",
                        color = AppColors.Ink,
                        style = AppType.SectionTitle,
                        modifier = Modifier.weight(1f).testTag("item-small-monster-sources-modal-title")
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).testTag("item-small-monster-sources-modal-close")) {
                        Icon(Icons.Default.Close, "Close Small Monster sources", tint = AppColors.Ink)
                    }
                }
                HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .55f))
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).testTag("item-small-monster-sources-modal-list"),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(projection.monsters, key = { it.smallMonsterId }) { group ->
                        SmallMonsterSourceGroupCard(group, onSmallMonster)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonsterSourceGroupCard(
    group: MonsterRewardMonsterProjection,
    onMonster: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    ParchmentSurface(modifier.fillMaxWidth().testTag("item-monster-source-group-${group.monsterId}")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable { onMonster(group.monsterId) }
                    .testTag("item-monster-source-monster-${group.monsterId}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(group.monsterName, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${group.entries.size} reward ${if (group.entries.size == 1) "entry" else "entries"}",
                        color = AppColors.Ink.copy(alpha = .68f), style = AppType.Metadata, maxLines = 1
                    )
                }
                Icon(Icons.Default.ChevronRight, "Open ${group.monsterName}", tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(3.dp))
            group.methods.forEach { method ->
                Text(
                    method.label,
                    color = AppColors.Ink,
                    style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 1.dp)
                        .testTag("item-monster-source-method-${group.monsterId}-${method.method}-${method.condition.orEmpty()}"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                method.entries.forEach { entry ->
                    MonsterRewardEntryRow(entry)
                }
            }
        }
    }
}

@Composable
private fun MonsterRewardEntryRow(entry: MonsterRewardEntryProjection) {
    Row(
        Modifier.fillMaxWidth().padding(start = 7.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
            .testTag("item-monster-reward-entry-${entry.rawRelationIdentity}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val rank = entry.rank
        if (rank != null) {
            Surface(
                color = when (rank) {
                    RewardContext.LOW -> Color(0xFFD6E4F3)
                    RewardContext.HIGH -> Color(0xFFF0D0C8)
                    else -> AppColors.ParchmentDeep.copy(alpha = .52f)
                },
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.padding(end = 6.dp)
            ) {
                Text(
                    rank.monsterRewardCompactLabel(),
                    color = when (rank) {
                        RewardContext.LOW -> AppColors.Steel
                        RewardContext.HIGH -> AppColors.Crimson
                        else -> AppColors.Ink
                    },
                    style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    maxLines = 1
                )
            }
        }
        Text(
            buildString {
                entry.chance?.let { append(it).append('%') }
                entry.quantity?.let { append(if (isNotEmpty()) " · " else "").append('×').append(it) }
            },
            color = AppColors.Crimson,
            style = AppType.Metadata,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
    }
}

private fun RewardContext.monsterRewardCompactLabel(): String = when (this) {
    RewardContext.LOW -> "LR"
    RewardContext.HIGH -> "HR"
    RewardContext.GUILD_1_2 -> "Guild ★1–2"
    RewardContext.VILLAGE_2_SPECIAL -> "Village 2★ Special"
}

@Composable
private fun MonsterSourceViewAllDialog(
    projection: MonsterItemSourceProjection,
    onDismiss: () -> Unit,
    onMonster: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)
    TrackedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ParchmentSurface(
            modifier = Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f)
                .testTag("item-monster-rewards-modal"),
            border = AppDimens.CardBorder.let { BorderStroke(it, AppColors.ParchmentDeep) }
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 5.dp, top = 8.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Monster Rewards · ${projection.monsterCount} monsters",
                        color = AppColors.Ink,
                        style = AppType.SectionTitle,
                        modifier = Modifier.weight(1f).testTag("item-monster-rewards-modal-title")
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).testTag("item-monster-rewards-modal-close")) {
                        Icon(Icons.Default.Close, "Close Monster Rewards", tint = AppColors.Ink)
                    }
                }
                HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .55f))
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).testTag("item-monster-rewards-modal-list"),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(projection.monsters, key = { it.monsterId }) { group ->
                        MonsterSourceGroupCard(group, onMonster)
                    }
                }
            }
        }
    }
}

@Composable
internal fun InvasionRewardsCard(
    monsterId: String,
    rewards: List<InvasionReward>,
    materialsByGameItemId: Map<Int, Material>,
    expanded: Boolean,
    onMaterial: (String) -> Unit,
    onToggle: () -> Unit
) {
    if (rewards.isEmpty()) return
    Column(
        Modifier.fillMaxWidth()
            .clip(AppDimens.CardShape)
            .background(AppColors.Parchment).gamePanel(GamePanel.Paper)
            .border(AppDimens.CardBorder, AppColors.ParchmentDeep, AppDimens.CardShape)
            .testTag("monster-invasion-rewards-$monsterId")
    ) {
        Row(
            Modifier.fillMaxWidth()
                .height(34.dp)
                .background(AppColors.Crimson)
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp)
                .testTag("monster-invasion-rewards-toggle-$monsterId"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Invasion Rewards", color = Color(0xFFFFE8B0), style = AppType.SectionTitle, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse Invasion Rewards" else "Expand Invasion Rewards",
                tint = Color(0xFFFFE8B0),
                modifier = Modifier.size(22.dp)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                Modifier.fillMaxWidth().padding(6.dp)
                    .testTag("monster-invasion-rewards-content-$monsterId")
            ) {
                rewards.groupBy { it.context }.toSortedMap().forEach { (context, rows) ->
                    Text(invasionContextLabel(context), color = AppColors.Crimson, style = AppType.Metadata, modifier = Modifier.padding(vertical = 2.dp), maxLines = 1)
                    rows.forEach { reward ->
                        val material = materialsByGameItemId[reward.gameItemId]
                        Row(
                            Modifier.fillMaxWidth()
                                .then(material?.let { item -> Modifier.clickable { onMaterial(item.id) } } ?: Modifier)
                                .padding(vertical = 2.dp)
                                .testTag("monster-invasion-reward-entry-$monsterId-${reward.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ItemIcon(reward.gameItemId, material?.name, Modifier.size(24.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(material?.name ?: "Item ${reward.gameItemId}", color = AppColors.Ink, style = AppType.Metadata, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(reward.quantity.takeIf { it != 1 }?.let { "×$it" }, reward.invasionChanceForDisplay()).joinToString(" · "), color = AppColors.Crimson, style = AppType.Metadata, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

private fun InvasionReward.invasionChanceForDisplay(): String = when (probabilityBand) {
    InvasionProbabilityBand.AT_LEAST_20 -> ">=20%"
    InvasionProbabilityBand.TEN_TO_UNDER_20 -> "10–<20%"
    InvasionProbabilityBand.FIVE_TO_UNDER_10 -> "5–<10%"
    InvasionProbabilityBand.TWO_TO_UNDER_5 -> "2–<5%"
    InvasionProbabilityBand.UNDER_2 -> "<2%"
}

internal fun Modifier.hitzoneTableLines(weights: List<Float>, drawBottom: Boolean = false): Modifier = drawBehind {
    val totalWeight = weights.sum().coerceAtLeast(1f)
    var accumulated = 0f
    weights.dropLast(1).forEach { weight ->
        accumulated += weight
        val x = size.width * accumulated / totalWeight
        drawLine(
            color = AppColors.ParchmentDeep.copy(alpha = .68f),
            start = androidx.compose.ui.geometry.Offset(x, 0f),
            end = androidx.compose.ui.geometry.Offset(x, size.height),
            strokeWidth = 1.dp.toPx()
        )
    }
    if (drawBottom) {
        val y = (size.height - .5.dp.toPx()).coerceAtLeast(0f)
        drawLine(
            color = AppColors.ParchmentDeep.copy(alpha = .5f),
            start = androidx.compose.ui.geometry.Offset(0f, y),
            end = androidx.compose.ui.geometry.Offset(size.width, y),
            strokeWidth = 1.dp.toPx()
        )
    }
}

@Composable
internal fun RowScope.MonsterTableCell(text: String, weight: Float, header: Boolean = false) {
    Text(
        text,
        color = AppColors.Ink.copy(alpha = if (header) .72f else 1f),
        style = if (header) AppType.Metadata.copy(fontWeight = FontWeight.Bold) else AppType.Body,
        modifier = Modifier.weight(weight).padding(horizontal = 3.dp),
        maxLines = 2
    )
}
