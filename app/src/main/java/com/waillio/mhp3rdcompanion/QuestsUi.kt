package com.waillio.mhp3rdcompanion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.waillio.mhp3rdcompanion.data.*

internal fun filterQuests(
    quests: List<Quest>,
    query: String,
    stars: Int?,
    category: QuestCategoryFilter = QuestCategoryFilter.ALL
): List<Quest> {
    return filterQuests(
        quests,
        query,
        QuestFilterState(
            category = category,
            stars = stars?.let { setOf(it) }.orEmpty()
        )
    )
}

internal fun questProgressionStepsForFilter(
    progression: QuestProgressionData,
    state: QuestFilterState
): List<QuestProgressionStep> {
    if (state.stars.size != 1) return emptyList()
    val star = state.stars.single()
    val candidates = progression.steps.filter { step ->
        step.star == star &&
            (state.category == QuestCategoryFilter.ALL || when (state.category) {
                QuestCategoryFilter.VILLAGE -> step.scope == "VILLAGE"
                QuestCategoryFilter.GUILD -> step.scope in setOf("GUILD_LOW", "GUILD_HIGH")
                else -> false
            }) &&
            (state.rank == QuestRankFilter.ALL || step.rank == state.rank.name)
    }
    val scopes = candidates.map { it.scope }.distinct()
    if (scopes.size != 1) return emptyList()
    return candidates.sortedBy { if (it.phase == "KEY_SET") 0 else 1 }
}

internal fun QuestProgressionData.roleForQuest(questId: String): QuestProgressionRole? = roleFor(questId)

internal fun filterQuests(
    quests: List<Quest>,
    query: String,
    state: QuestFilterState
): List<Quest> {
    val normalized = query.trim()
    return quests.filter { quest ->
        (state.category.productionCategory() == null || quest.category == state.category.productionCategory()) &&
            state.rank.matchesRank(quest.rank) &&
            (state.stars.isEmpty() || quest.stars in state.stars) &&
            (normalized.isBlank() || listOf(quest.name, quest.objective, quest.location, quest.target)
                .any { it.contains(normalized, ignoreCase = true) })
    }.sortedWith(compareBy<Quest>(
        { if (it.category.equals("Village", ignoreCase = true)) 0 else 1 },
        { it.stars },
        { it.canonicalNumber ?: Int.MAX_VALUE },
        { it.name.lowercase() }
    ))
}

internal fun validQuestStars(
    quests: List<Quest>,
    query: String,
    category: QuestCategoryFilter
): List<Int> = filterQuests(quests, query, null, category).map { it.stars }.distinct().sorted()

internal fun availableQuestRanks(quests: List<Quest>, category: QuestCategoryFilter): List<QuestRankFilter> =
    QuestFilterIndex(quests).availableRanks(category)

internal fun availableQuestStars(
    quests: List<Quest>,
    category: QuestCategoryFilter,
    rank: QuestRankFilter = QuestRankFilter.ALL
): List<Int> = QuestFilterIndex(quests).availableStars(category, rank)

private fun Quest.categoryDisplayLabel(): String = when {
    category.equals("Guild", ignoreCase = true) -> QuestCategoryFilter.GUILD.displayLabel()
    category.equals("Village", ignoreCase = true) -> QuestCategoryFilter.VILLAGE.displayLabel()
    category.equals("Hot Spring", ignoreCase = true) -> QuestCategoryFilter.HOT_SPRING.displayLabel()
    category.equals("Drink", ignoreCase = true) -> QuestCategoryFilter.DRINK.displayLabel()
    category.equals("Event", ignoreCase = true) -> QuestCategoryFilter.EVENT.displayLabel()
    else -> category
}

private fun Quest.rankDisplayLabel(): String = when (rank.uppercase()) {
    "HIGH", "HIGH RANK" -> QuestRankFilter.HIGH.displayLabel()
    "LOW", "LOW RANK" -> QuestRankFilter.LOW.displayLabel()
    else -> rank
}

internal fun Quest.contextLabel(): String = listOfNotNull(
    rank.takeIf { it.isNotBlank() },
    location.takeIf { it.isNotBlank() }
).joinToString(" · ")

@Composable
internal fun QuestBadge(quest: Quest, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(width = 72.dp, height = 46.dp).testTag("quest-badge-${quest.id}"),
        color = AppColors.Crimson,
        contentColor = Color(0xFFFFE8B0),
        shape = AppDimens.ButtonShape,
        border = BorderStroke(1.dp, AppColors.Gold)
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("★${quest.stars}", style = AppType.ButtonLabel, maxLines = 1, softWrap = false)
            // Keep both human-readable dimensions visible in the compact badge.
            // A separate line avoids truncating "Village · Low Rank" while
            // preserving the reusable badge's established footprint.
            Text(
                quest.categoryDisplayLabel(),
                style = AppType.Metadata.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 10.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            quest.rankDisplayLabel().takeIf { it.isNotBlank() }?.let { rankLabel ->
                Text(
                    rankLabel,
                    style = AppType.Metadata.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, lineHeight = 10.sp),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuestProgressionRoleBadge(role: QuestProgressionRole, questId: String, modifier: Modifier = Modifier) {
    val label = when (role) {
        QuestProgressionRole.KEY -> "KEY"
        QuestProgressionRole.URGENT -> "URGENT"
        QuestProgressionRole.OPTIONAL_FINAL_CHALLENGE -> "OPTIONAL"
    }
    Surface(
        modifier = modifier.testTag("quest-role-badge-${label.lowercase()}-$questId"),
        color = if (role in setOf(QuestProgressionRole.KEY, QuestProgressionRole.URGENT)) AppColors.Crimson else AppColors.NightRaised,
        contentColor = AppColors.Parchment,
        shape = AppDimens.ButtonShape,
        border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = .8f))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            style = AppType.Metadata.copy(fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false
        )
    }
}

internal enum class QuestOutlineStyle { NONE, KEY_SOLID, PREREQUISITE_DASHED }

internal fun questOutlineStyle(isKeyQuest: Boolean, isPrerequisiteOnly: Boolean): QuestOutlineStyle = when {
    isKeyQuest -> QuestOutlineStyle.KEY_SOLID
    isPrerequisiteOnly -> QuestOutlineStyle.PREREQUISITE_DASHED
    else -> QuestOutlineStyle.NONE
}

private fun Modifier.questProgressionOutline(style: QuestOutlineStyle): Modifier =
    if (style == QuestOutlineStyle.NONE) this else drawWithContent {
        drawContent()
        val pathEffect = if (style == QuestOutlineStyle.PREREQUISITE_DASHED) {
            PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 5.dp.toPx()))
        } else null
        val outline = AppDimens.CardShape.createOutline(size, layoutDirection, this)
        val path = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        }
        drawPath(path, AppColors.Crimson, style = Stroke(width = 3.dp.toPx(), pathEffect = pathEffect))
    }

@Composable
private fun QuestTargetIcons(
    quest: Quest,
    monstersById: Map<String, Monster>,
    smallMonstersById: Map<String, SmallMonster>
) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        quest.objectiveTargetMonsterIds.distinct().forEach { monsterId ->
            monstersById[monsterId]?.let { monster ->
                MonsterArtworkImage(monster, Modifier.size(29.dp))
            }
        }
        quest.objectiveTargetSmallMonsterIds.distinct().forEach { smallMonsterId ->
            smallMonstersById[smallMonsterId]?.let { monster ->
                SmallMonsterIconImage(monster, Modifier.size(29.dp))
            }
        }
    }
}

@Composable
internal fun QuestRow(
    quest: Quest,
    monstersById: Map<String, Monster>,
    smallMonstersById: Map<String, SmallMonster>,
    displayTerminology: DisplayTerminology = DisplayTerminology(),
    progression: QuestProgressionData = QuestProgressionData.empty(),
    questNamesById: Map<String, Quest> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val objective = displayTerminology.objectiveByStableId[quest.id]
        ?: quest.objective.takeIf { it.isNotBlank() }
    val role = progression.roleFor(quest.id)
    val isKey = quest.id in progression.keyQuestIds
    val isPrerequisite = quest.id in progression.questIdsThatUnlockKeys
    val outlineStyle = questOutlineStyle(isKey, isPrerequisite && !isKey)
    ParchmentSurface(
        modifier.fillMaxWidth()
            .questProgressionOutline(outlineStyle)
            .semantics { stateDescription = outlineStyle.name }
            .testTag("quest-row-${quest.id}")
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            QuestBadge(quest)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        quest.name,
                        color = AppColors.Ink,
                        style = AppType.CardTitle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (role == null) Modifier.weight(1f) else Modifier.widthIn(max = 240.dp)
                    )
                    role?.let { QuestProgressionRoleBadge(it, quest.id) }
                    if (role != null) Spacer(Modifier.weight(1f))
                }
                objective?.let { Text(it, color = AppColors.Ink.copy(alpha = .78f), style = AppType.Metadata, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Text(quest.location, color = AppColors.Crimson, style = AppType.Metadata, maxLines = 1)
                if (role == QuestProgressionRole.OPTIONAL_FINAL_CHALLENGE) {
                    Text("Available after all other Village quests", color = AppColors.Ink.copy(alpha = .68f), style = AppType.Metadata, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (progression.questIdsThatUnlockKeys.contains(quest.id)) {
                    Text("Unlocks a Key Quest", color = AppColors.Ink.copy(alpha = .68f), style = AppType.Metadata, maxLines = 1)
                }
                progression.prerequisiteFor(quest.id)?.let { prerequisiteQuestId ->
                    val prerequisiteQuest = questNamesById[prerequisiteQuestId]
                    if (prerequisiteQuest != null) {
                        val ending = if (prerequisiteQuest.name.lastOrNull() in setOf('.', '!', '?')) "" else "."
                        Text("To unlock this quest: complete ${prerequisiteQuest.name}$ending", color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (quest.objectiveTargetMonsterIds.isNotEmpty() || quest.objectiveTargetSmallMonsterIds.isNotEmpty()) {
                Spacer(Modifier.width(7.dp))
                QuestTargetIcons(quest, monstersById, smallMonstersById)
            }
        }
    }
}

/** Existing quest information is reused as the destination for Supply Box
 * parent rows.  Supply Box adds no factual fields to the Quest model. */
@Composable
internal fun QuestDetailScreen(quest: Quest, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(AppDimens.ScreenPadding).testTag("screen-quest-${quest.id}"),
        verticalArrangement = Arrangement.spacedBy(AppDimens.CardGap)
    ) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(5.dp))
            Text(stringResource(R.string.action_back), style = AppType.ButtonLabel)
        }
        SectionCard(quest.name, modifier = Modifier.fillMaxWidth()) {
            QuestBadge(quest)
            if (quest.objective.isNotBlank()) Text(quest.objective, color = AppColors.Ink, style = AppType.Body)
            if (quest.location.isNotBlank()) Text(quest.location, color = AppColors.Crimson, style = AppType.Metadata)
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun QuestBrowser(
    quests: List<Quest>,
    query: String,
    selectedRank: QuestRankFilter,
    selectedStars: Set<Int>,
    selectedCategory: QuestCategoryFilter,
    listState: LazyListState,
    monsters: List<Monster>,
    smallMonsters: List<SmallMonster>,
    displayTerminology: DisplayTerminology = DisplayTerminology(),
    progression: QuestProgressionData,
    keyQuestsOnly: Boolean,
    onKeyQuestsOnly: (Boolean) -> Unit,
    onApplyFilters: (QuestFilterState) -> Unit
) {
    val monstersById = remember(monsters) { monsters.associateBy { it.id } }
    val smallMonstersById = remember(smallMonsters) { smallMonsters.associateBy { it.id } }
    val questNamesById = remember(quests) { quests.associateBy { it.id } }
    val filterIndex = remember(quests) { QuestFilterIndex(quests) }
    val appliedState = remember(selectedCategory, selectedRank, selectedStars) {
        normalizeQuestFilter(QuestFilterState(selectedCategory, selectedRank, selectedStars), filterIndex)
    }
    val filtered = remember(quests, query, appliedState, progression, keyQuestsOnly) {
        val regularResults = filterQuests(quests, query, appliedState)
        if (keyQuestsOnly) regularResults.filter { it.id in progression.keyQuestIds } else regularResults
    }
    val progressionSteps = remember(progression, appliedState) { questProgressionStepsForFilter(progression, appliedState) }
    var filterDialogOpen by remember { mutableStateOf(false) }
    var draftState by remember { mutableStateOf(QuestFilterState()) }
    val summary = questFilterSummary(appliedState)
    val activeDimensions = questFilterDimensionCount(appliedState)
    val filterControlsVisible = rememberLocalFilterToolbarVisibility(listState)

    Column(Modifier.fillMaxSize().testTag("quest-browser")) {
        AnimatedVisibility(
            visible = filterControlsVisible,
            enter = expandVertically(),
            exit = shrinkVertically(),
            modifier = Modifier.testTag("quest-filter-controls")
        ) {
            FlowRow(
                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
            AppFilterChip(
                selected = activeDimensions > 0,
                onClick = {
                    draftState = appliedState
                    filterDialogOpen = true
                },
                text = if (activeDimensions == 0) "Filters" else "Filters ($activeDimensions)",
                leadingIcon = { Icon(Icons.Default.FilterList, null, modifier = Modifier.size(17.dp)) },
                trailingIcon = { Icon(Icons.Default.ExpandMore, null, modifier = Modifier.size(17.dp)) },
                modifier = Modifier.testTag("quest-filters-button")
            )
            AppFilterChip(
                selected = keyQuestsOnly,
                onClick = { onKeyQuestsOnly(!keyQuestsOnly) },
                text = "Key quests only",
                modifier = Modifier.testTag("quest-key-only-filter")
            )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("quest-list"),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(AppDimens.CompactRowGap),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item(key = "quest-context-and-progression") {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(summary, color = AppColors.Parchment, style = AppType.Metadata, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("quest-filter-summary"))
                        if (activeDimensions > 0) {
                            IconButton(onClick = { onApplyFilters(QuestFilterState()) }, modifier = Modifier.size(32.dp).testTag("quest-filter-clear")) {
                                Icon(Icons.Default.Close, "Clear quest filters", tint = AppColors.Gold, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            questCountLabel(filtered.size),
                            color = AppColors.Gold,
                            style = AppType.Metadata,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("quest-count")
                        )
                    }
                    if (progressionSteps.isNotEmpty()) {
                        QuestProgressionSummary(
                            steps = progressionSteps,
                            progression = progression,
                            questNamesById = questNamesById
                        )
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(key = "quest-empty-state") {
                    Text(stringResource(R.string.search_empty_title) + ". " + stringResource(R.string.search_empty_body), color = AppColors.ParchmentDeep, style = AppType.Body)
                }
            } else {
                items(filtered, key = { it.id }) { quest ->
                    QuestRow(quest, monstersById, smallMonstersById, displayTerminology, progression, questNamesById)
                }
            }
        }
    }

    if (filterDialogOpen) {
        QuestFilterDialog(
            draft = draftState,
            index = filterIndex,
            onDraftChange = { draftState = normalizeQuestFilter(it, filterIndex) },
            onDismiss = { filterDialogOpen = false },
            onApply = {
                onApplyFilters(normalizeQuestFilter(draftState, filterIndex))
                filterDialogOpen = false
            }
        )
    }
}

@Composable
private fun QuestProgressionSummary(
    steps: List<QuestProgressionStep>,
    progression: QuestProgressionData,
    questNamesById: Map<String, Quest>
) {
    val tierStep = steps.first()
    val tierLabel = when (tierStep.scope) {
        "VILLAGE" -> "Village"
        "GUILD_LOW" -> "Guild Low"
        else -> "Guild High"
    }
    ParchmentSurface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp).testTag("quest-progression-summary"),
        alpha = .96f,
        contentColor = AppColors.Ink,
        border = BorderStroke(1.dp, AppColors.ParchmentDeep.copy(alpha = .85f))
    ) {
        Column(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("$tierLabel · ★${tierStep.star}", color = AppColors.Crimson,
                style = AppType.Metadata.copy(fontWeight = FontWeight.Bold), maxLines = 1)
            val keyCount = steps.firstOrNull { it.phase == "KEY_SET" }?.keyQuestIds?.size ?: 0
            if (keyCount > 0) {
                Text("Complete all $keyCount Key Quests", style = AppType.Metadata.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
            } else {
                Text("No Key Quest set is listed for this tier", style = AppType.Metadata, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val urgentSummaries = steps.mapNotNull { step ->
                step.urgent?.let { urgent ->
                    urgent.summaryLabel
                        ?: urgent.companionQuestId?.let { questNamesById[it]?.name }
                        ?: urgent.objectiveSummary
                } ?: step.blockedUrgentId?.let { blockedId ->
                    progression.blockedUrgents.firstOrNull { it.id == blockedId }?.objectiveSummary
                }
            }
            urgentSummaries.takeIf { it.isNotEmpty() }?.let { names ->
                Text(
                    if (names.size > 1) "Urgent: ${names.joinToString(" → ")}" else "Urgent: ${names.single()}",
                    style = AppType.Metadata,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("quest-progression-urgent-summary")
                )
            }
            steps.firstOrNull { it.advancesTo != null }?.advancesTo?.let { target ->
                Text("Advances to: $target", style = AppType.Metadata.copy(fontSize = 10.sp),
                    color = AppColors.Ink.copy(alpha = .72f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun MapNodeIcon(category: MapNodeCategory, modifier: Modifier = Modifier) {
    val source = mapNodeIconSource(category)
    Image(
        painter = BitmapPainter(ImageBitmap.imageResource(R.drawable.map_node_icons), srcOffset = source.first, srcSize = source.second),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

internal fun normalizeQuestFilter(state: QuestFilterState, index: QuestFilterIndex): QuestFilterState {
    val validRanks = index.availableRanks(state.category)
    val rank = if (validRanks.size > 1 && state.rank in validRanks) state.rank else QuestRankFilter.ALL
    val validStars = index.availableStars(state.category, rank).toSet()
    return state.copy(rank = rank, stars = state.stars.intersect(validStars))
}

internal fun questFilterDimensionCount(state: QuestFilterState): Int =
    listOf(state.category != QuestCategoryFilter.ALL, state.rank != QuestRankFilter.ALL, state.stars.isNotEmpty()).count { it }

internal fun questFilterSummary(state: QuestFilterState): String {
    val parts = buildList {
        if (state.category != QuestCategoryFilter.ALL) add(state.category.displayLabel())
        if (state.rank != QuestRankFilter.ALL) add(state.rank.displayLabel())
        if (state.stars.isNotEmpty()) add(formatQuestStars(state.stars))
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "All quests"
}

private fun formatQuestStars(stars: Set<Int>): String {
    val ordered = stars.sorted()
    if (ordered.isEmpty()) return ""
    val ranges = mutableListOf<String>()
    var start = ordered.first()
    var previous = start
    ordered.drop(1).forEach { value ->
        if (value == previous + 1) {
            previous = value
        } else {
            ranges += if (start == previous) "$start" else "$start–$previous"
            start = value
            previous = value
        }
    }
    ranges += if (start == previous) "$start" else "$start–$previous"
    return "★${ranges.joinToString(", ")}"
}

private fun questCountLabel(count: Int): String = if (count == 1) "1 quest" else "$count quests"

internal fun questFilterStarLabel(star: Int): String = "★$star"

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun QuestFilterDialog(
    draft: QuestFilterState,
    index: QuestFilterIndex,
    onDraftChange: (QuestFilterState) -> Unit,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val ranks = index.availableRanks(draft.category)
    val stars = index.availableStars(draft.category, draft.rank)
    TrackedDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ParchmentSurface(
            modifier = Modifier.fillMaxWidth(.9f).widthIn(max = 560.dp)
                .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * .92f)
                .wrapContentHeight()
                .testTag("quest-filter-dialog"),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, AppColors.ParchmentDeep.copy(alpha = .85f))
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp).verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FilterList, null, tint = AppColors.Ink, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Filter Quests", color = AppColors.Ink, style = AppType.CardTitle, modifier = Modifier.weight(1f).testTag("quest-filter-dialog-title"))
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp).testTag("quest-filter-close")) {
                        Icon(Icons.Default.Close, "Close filters", tint = AppColors.Ink, modifier = Modifier.size(20.dp))
                    }
                }
                QuestFilterDialogSection("Quest type", "quest-filter-type-section") {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        QuestCategoryFilter.entries.forEach { category ->
                            QuestFilterChoice(
                                label = category.displayLabel(),
                                selected = draft.category == category,
                                tag = "quest-filter-type-${category.name.lowercase()}"
                            ) {
                                onDraftChange(draft.copy(category = category))
                            }
                        }
                    }
                }
                if (ranks.size > 1) {
                    QuestFilterDialogSection("Rank", "quest-filter-rank-section") {
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            QuestRankFilter.entries.forEach { rank ->
                                QuestFilterChoice(
                                    label = rank.displayLabel(),
                                    selected = draft.rank == rank,
                                    tag = "quest-filter-rank-${rank.name.lowercase()}"
                                ) {
                                    onDraftChange(draft.copy(rank = rank))
                                }
                            }
                        }
                    }
                }
                QuestFilterDialogSection("Stars", "quest-filter-stars-section") {
                    FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        QuestFilterChoice(
                            label = "All",
                            selected = draft.stars.isEmpty(),
                            tag = "quest-filter-star-all"
                        ) { onDraftChange(draft.copy(stars = emptySet())) }
                        stars.forEach { star ->
                            QuestFilterChoice(
                                label = questFilterStarLabel(star),
                                selected = star in draft.stars,
                                tag = "quest-filter-star-$star"
                            ) {
                                val next = if (star in draft.stars) draft.stars - star else draft.stars + star
                                onDraftChange(draft.copy(stars = next))
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onDraftChange(QuestFilterState()) }, modifier = Modifier.testTag("quest-filter-reset")) {
                        Text("Reset", color = AppColors.Ink, style = AppType.ButtonLabel)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onApply,
                        modifier = Modifier.widthIn(min = 108.dp).testTag("quest-filter-apply"),
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Crimson, contentColor = Color(0xFFFFE8B0)),
                        shape = AppDimens.ButtonShape
                    ) { Text("Apply", style = AppType.ButtonLabel) }
                }
            }
        }
    }
}

@Composable
private fun QuestFilterDialogSection(title: String, tag: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag(tag)) {
        Text(title, color = AppColors.Ink, style = AppType.Metadata.copy(fontWeight = FontWeight.Bold))
        content()
    }
}

@Composable
private fun QuestFilterChoice(
    label: String,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = AppType.Metadata, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip) },
        modifier = modifier.height(34.dp).testTag(tag),
        shape = AppDimens.ButtonShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = AppColors.Crimson,
            selectedLabelColor = Color(0xFFFFE8B0),
            containerColor = AppColors.Parchment.copy(alpha = .55f),
            labelColor = AppColors.Ink
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = AppColors.ParchmentDeep.copy(alpha = .72f),
            selectedBorderColor = AppColors.Gold
        )
    )
}
