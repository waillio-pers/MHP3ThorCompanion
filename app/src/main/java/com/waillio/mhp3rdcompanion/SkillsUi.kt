package com.waillio.mhp3rdcompanion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waillio.mhp3rdcompanion.data.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

private fun SkillThreshold.displayPoints(): String = if (points > 0) "+$points" else points.toString()

private fun orderedSkillThresholds(skill: SkillTree): List<SkillThreshold> =
    skill.thresholds.filter { it.points > 0 }.sortedByDescending { it.points } +
        skill.thresholds.filter { it.points < 0 }.sortedByDescending { it.points }

internal fun skillsFilterVisibilityAfterScroll(
    currentlyVisible: Boolean,
    accumulatedDeltaPx: Float,
    thresholdPx: Float
): Boolean = filterToolbarVisibilityAfterScroll(currentlyVisible, accumulatedDeltaPx, thresholdPx)

internal fun filterToolbarVisibilityAfterScroll(
    currentlyVisible: Boolean,
    accumulatedDeltaPx: Float,
    thresholdPx: Float
): Boolean = when {
    currentlyVisible && accumulatedDeltaPx >= thresholdPx -> false
    !currentlyVisible && accumulatedDeltaPx <= -thresholdPx -> true
    else -> currentlyVisible
}

@Composable
internal fun rememberLocalFilterToolbarVisibility(listState: LazyListState, paused: Boolean = false): Boolean {
    val thresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    var visible by remember(listState) {
        mutableStateOf(
            listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < thresholdPx
        )
    }
    LaunchedEffect(listState, thresholdPx, paused) {
        if (paused) return@LaunchedEffect
        var lastIndex = listState.firstVisibleItemIndex
        var lastOffset = listState.firstVisibleItemScrollOffset
        var accumulated = 0f
        var lastDirection = 0
        var currentVisible = visible
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val delta = when {
                    index == lastIndex -> (offset - lastOffset).toFloat()
                    index > lastIndex -> thresholdPx
                    else -> -thresholdPx
                }
                val direction = delta.compareTo(0f)
                if (direction != 0 && lastDirection != 0 && direction != lastDirection) accumulated = 0f
                if (direction != 0) lastDirection = direction
                accumulated += delta
                val nextVisible = filterToolbarVisibilityAfterScroll(currentVisible, accumulated, thresholdPx)
                if (nextVisible != currentVisible) {
                    currentVisible = nextVisible
                    visible = nextVisible
                    accumulated = 0f
                }
                lastIndex = index
                lastOffset = offset
            }
    }
    return visible
}

@Composable
internal fun SkillsBrowser(
    skills: List<SkillTree>,
    query: String,
    listState: LazyListState,
    expandedSkillTreeId: String?,
    focusSkillTreeId: String?,
    decorationSkillRelations: List<DecorationSkillRelation>,
    materials: List<Material>,
    onExpandedChange: (String?) -> Unit,
    onFocusConsumed: () -> Unit,
    onMaterial: (String) -> Unit
) {
    var showPalico by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(focusSkillTreeId) { if (focusSkillTreeId != null) showPalico = false }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compactToolbar = maxWidth < 380.dp
        val tabStyle = if (compactToolbar) AppType.ButtonLabel.copy(fontSize = 12.sp) else AppType.ButtonLabel
        val tabs: @Composable () -> Unit = {
            AppFilterChip(text = "Hunter Skills", selected = !showPalico, onClick = { showPalico = false },
                labelStyle = tabStyle, modifier = Modifier.testTag("hunter-skills-tab"))
            Spacer(Modifier.width(4.dp))
            AppFilterChip(text = "Palico Skills", selected = showPalico, onClick = { showPalico = true },
                labelStyle = tabStyle, modifier = Modifier.testTag("palico-skills-tab"))
        }
        if (showPalico) {
            PalicoSkillsBrowser(query, tabs, compactToolbar)
        } else {
            HunterSkillsBrowser(skills, query, listState, expandedSkillTreeId, focusSkillTreeId,
                decorationSkillRelations, materials, onExpandedChange, onFocusConsumed, onMaterial, tabs, compactToolbar)
        }
    }
}

internal fun palicoUnlockText(unlock: PalicoUnlock): String = when (unlock) {
    PalicoUnlock.InitiallyAvailable -> "Available from the start"
    is PalicoUnlock.Level -> "Palico level ${unlock.minimum}"
    is PalicoUnlock.Affection -> "Affection ${unlock.minimum}"
    is PalicoUnlock.HuntAny -> "Hunt ${unlock.monsters.joinToString(" or ")} with the Palico you want to train"
    is PalicoUnlock.All -> unlock.requirements.joinToString(" and ") { palicoUnlockText(it) }
    PalicoUnlock.Unknown -> "Not yet confirmed"
}

/** Both skill lists freeze their toolbar while the alphabet index is in use. */
@Composable
private fun rememberSkillToolbarVisibility(listState: LazyListState): Pair<Boolean, (Boolean) -> Unit> {
    var scrubbing by remember(listState) { mutableStateOf(false) }
    var frozenVisibility by remember(listState) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) frozenVisibility = null
        }
    }
    val scrollVisibility = rememberLocalFilterToolbarVisibility(listState, paused = scrubbing || frozenVisibility != null)
    return (frozenVisibility ?: scrollVisibility) to { dragging ->
        if (dragging) frozenVisibility = scrollVisibility
        scrubbing = dragging
    }
}

@Composable
private fun SkillCategoryButton(label: String, tag: String, compact: Boolean, labelModifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.height(AppDimens.FilterHeight).testTag(tag),
        border = BorderStroke(1.dp, AppColors.Gold.copy(alpha = .6f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.Gold),
        contentPadding = PaddingValues(horizontal = if (compact) 6.dp else 11.dp, vertical = 5.dp),
        shape = AppDimens.ButtonShape
    ) {
        Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
        Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
        Text(label, style = if (compact) AppType.ButtonLabel.copy(fontSize = 12.sp) else AppType.ButtonLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = labelModifier)
    }
}

@Composable
private fun PalicoSkillsBrowser(query: String, tabs: @Composable () -> Unit, compactToolbar: Boolean) {
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var showCategories by rememberSaveable { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val (toolbarVisible, onScrubbingChange) = rememberSkillToolbarVisibility(listState)
    val visible = remember(query, category) {
        palicoSkills.filter { (category == null || it.category.name == category) &&
            (query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) ||
                it.japaneseName.contains(query.trim(), ignoreCase = true)) }
            .sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
    }
    Column(Modifier.fillMaxSize().testTag("palico-skills-browser")) {
        AnimatedVisibility(visible = toolbarVisible, enter = expandVertically(), exit = shrinkVertically()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            Row(Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth).padding(horizontal = 2.dp, vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) { tabs(); Spacer(Modifier.width(6.dp)) }
                SkillCategoryButton(category?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Categories", "palico-category-filter-button", compactToolbar) { showCategories = true }
            }
            }
        }
        if (showCategories) AlertDialog(
            modifier = Modifier.dialogUserActivityModifier().testTag("palico-category-filter-dialog"),
            onDismissRequest = { showCategories = false },
            title = { DialogWindowActivityTracker(); Text("Filter skills by category", color = AppColors.Ink) },
            text = { Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                PalicoSkillCategory.entries.forEach { entry ->
                    Row(Modifier.fillMaxWidth().clickable { category = if (category == entry.name) null else entry.name }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = category == entry.name, onCheckedChange = { category = if (it) entry.name else null },
                            colors = CheckboxDefaults.colors(checkedColor = AppColors.Crimson, uncheckedColor = AppColors.Ink.copy(alpha = .65f), checkmarkColor = AppColors.Parchment))
                        Text(entry.name.lowercase().replaceFirstChar { it.uppercase() }, color = AppColors.Ink)
                    }
                }
            } },
            confirmButton = { TextButton(colors = PaperControls.actionColors(), onClick = { showCategories = false }) { Text("Done") } },
            dismissButton = { TextButton(colors = PaperControls.actionColors(), onClick = { category = null }) { Text("Clear") } },
            containerColor = AppColors.Parchment
        )
        Box(Modifier.fillMaxSize()) {
        val letters = remember(visible) { visible.mapNotNull { it.name.trim().firstOrNull()?.uppercaseChar() }.distinct().sorted() }
        LazyColumn(Modifier.fillMaxSize().padding(end = if (letters.isNotEmpty()) 34.dp else 0.dp).testTag("palico-skills-list"), state = listState,
            verticalArrangement = Arrangement.spacedBy(AppDimens.CompactRowGap), contentPadding = PaddingValues(bottom = 14.dp)) {
            item {
                ParchmentSurface(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text("Information is still being checked and may differ from the game.", color = AppColors.Ink, style = AppType.Metadata)
                        Spacer(Modifier.height(6.dp))
                        Text("How Palico skills work", color = AppColors.Ink, style = AppType.CardTitle)
                        Text("Unlock a skill, then spend Palico Points to learn it. Learned skills use memory. For hunt requirements, bring the Palico you want to train.", color = AppColors.Ink, style = AppType.Body)
                    }
                }
            }
            if (visible.isEmpty()) item { Text("No skills match your search.", color = AppColors.Parchment) }
            items(visible, key = { it.id }) { skill ->
                ParchmentSurface(Modifier.fillMaxWidth().clickable {
                    expanded = if (expanded == skill.id) null else skill.id
                }.testTag("palico-skill-${skill.id}")) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(skill.name, color = AppColors.Ink, style = AppType.CardTitle, modifier = Modifier.weight(1f))
                            Icon(if (expanded == skill.id) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
                        }
                        Text("${skill.points} Palico Points · ${skill.memory} Memory", color = AppColors.Ink, style = AppType.Metadata)
                        Text(skill.effect, color = AppColors.Ink, style = AppType.Body)
                        if (expanded == skill.id) {
                            Text("Unlock: ${palicoUnlockText(skill.unlock)}", color = AppColors.Ink,
                                style = AppType.Body, modifier = Modifier.padding(top = 7.dp).testTag("palico-skill-unlock-${skill.id}"))
                        }
                    }
                }
            }
        }
        if (letters.isNotEmpty()) {
            val scope = rememberCoroutineScope()
            val selected by remember(visible, listState) { derivedStateOf { visible.getOrNull((listState.firstVisibleItemIndex - 1).coerceAtLeast(0))?.name?.firstOrNull()?.uppercaseChar() } }
            AlphabetScrubber(letters = letters, selectedLetter = selected,
                onDraggingChange = onScrubbingChange,
                onJump = { letter -> visible.indexOfFirst { it.name.trim().firstOrNull()?.uppercaseChar() == letter }.takeIf { it >= 0 }?.let { index -> scope.launch { listState.scrollToItem(index + 1) } } },
                modifier = Modifier.align(Alignment.CenterEnd).testTag("palico-alphabet-scrubber"))
        }
        }
    }
}

@Composable
internal fun HunterSkillsBrowser(
    skills: List<SkillTree>,
    query: String,
    listState: LazyListState,
    expandedSkillTreeId: String?,
    focusSkillTreeId: String?,
    decorationSkillRelations: List<DecorationSkillRelation>,
    materials: List<Material>,
    onExpandedChange: (String?) -> Unit,
    onFocusConsumed: () -> Unit,
    onMaterial: (String) -> Unit,
    tabs: @Composable () -> Unit,
    compactToolbar: Boolean
) {
    val categories = remember { SkillCategory.values().toList() }
    var categoryMask by rememberSaveable { mutableIntStateOf(0) }
    var showCategoryFilter by rememberSaveable { mutableStateOf(false) }
    val (categoryFilterVisible, onScrubbingChange) = rememberSkillToolbarVisibility(listState)
    val selectedCategories = remember(categoryMask) {
        categories.filterIndexed { index, _ -> categoryMask and (1 shl index) != 0 }
            .mapTo(linkedSetOf()) { it.name }
    }
    val filtered = remember(skills, query, selectedCategories) {
        val q = query.trim()
        filterSkillTreesByCategories(skills, selectedCategories).filter { skill ->
            q.isBlank() || listOf(skill.displayName, skill.tmoDisplayName, skill.jpName)
                .plus(skill.thresholds.map { it.activatedSkillName })
                .any { value -> value.contains(q, ignoreCase = true) }
        }.sortedBy { it.displayName.lowercase() }
    }
    val categorySummary = remember(selectedCategories) {
        categories.filter { it.name in selectedCategories }.joinToString(", ") { it.label }
            .ifBlank { "Categories" }
    }
    val materialsById = remember(materials) { materials.associateBy { it.id } }
    val skillsById = remember(skills) { skills.associateBy { it.stableSkillTreeId } }
    LaunchedEffect(focusSkillTreeId, filtered) {
        val focus = focusSkillTreeId ?: return@LaunchedEffect
        val index = filtered.indexOfFirst { it.stableSkillTreeId == focus }
        if (index >= 0) {
            // Two header items precede the rows: the explanation and its spacer.
            listState.animateScrollToItem(index + 1)
            onExpandedChange(focus)
        }
        onFocusConsumed()
    }
    Column(Modifier.fillMaxSize().testTag("skills-browser")) {
        AnimatedVisibility(
            visible = categoryFilterVisible,
            enter = expandVertically(),
            exit = shrinkVertically(),
            modifier = Modifier.testTag("skills-category-filter-row")
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).widthIn(min = maxWidth).padding(horizontal = 2.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) { tabs(); Spacer(Modifier.width(6.dp)) }
            SkillCategoryButton(categorySummary, "skills-category-filter-button", compactToolbar, Modifier.testTag("skills-active-categories")) { showCategoryFilter = true }
            }
            }
        }
        if (showCategoryFilter) {
            SkillCategoryFilterDialog(
                categories = categories,
                selectedCategories = selectedCategories,
                onToggle = { category -> categoryMask = categoryMask xor (1 shl category.ordinal) },
                onClearFilters = { categoryMask = 0 },
                onDismiss = { showCategoryFilter = false }
            )
        }
        if (filtered.isEmpty()) {
            EmptyState(Icons.Default.SearchOff, "No skills found", "Try another query or change the selected categories")
        } else {
            Box(Modifier.fillMaxSize().testTag("skills-content")) {
                val letters = remember(filtered) { skillInitialLetters(filtered) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(end = if (letters.isNotEmpty()) 34.dp else 0.dp).testTag("skills-list"),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(AppDimens.CompactRowGap),
                    contentPadding = PaddingValues(bottom = 14.dp)
                ) {
                item(key = "skills-explanation") {
                    if (query.isBlank()) ParchmentSurface(Modifier.fillMaxWidth().testTag("skills-explanation-card")) {
                        Column(Modifier.padding(10.dp)) {
                            Text("How skills work", color = AppColors.Ink, style = AppType.CardTitle)
                            Text(
                                "Skill Points from equipment add together. A Skill has no effect until an activation threshold is reached. Some Skill Trees can also activate negative effects.",
                                color = AppColors.Ink.copy(alpha = .82f), style = AppType.Body,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                    }
                }
                items(filtered, key = { it.stableSkillTreeId }) { skill ->
                    val expanded = expandedSkillTreeId == skill.stableSkillTreeId
                    val thresholds = orderedSkillThresholds(skill)
                    ParchmentSurface(
                        Modifier.fillMaxWidth()
                            .clickable {
                                onExpandedChange(if (expanded) null else skill.stableSkillTreeId)
                            }
                            .testTag("skill-row-${skill.stableSkillTreeId}")
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(skill.displayName, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (skill.tmoDisplayName != skill.displayName) {
                                        Text(skill.tmoDisplayName, color = AppColors.Ink.copy(alpha = .58f), style = AppType.Metadata, maxLines = 1)
                                    }
                                }
                                if (skill.specialMechanics.isNotEmpty()) {
                                    Text("SPECIAL", color = AppColors.Crimson, style = AppType.Metadata, modifier = Modifier.padding(start = 5.dp))
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(start = 5.dp)) {
                                        thresholds.forEach { threshold ->
                                            Text(
                                                threshold.displayPoints(),
                                                color = if (threshold.points < 0) AppColors.Crimson else PaperControls.positive,
                                                style = AppType.ButtonLabel,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null, tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
                            }
                            if (expanded) {
                                Column(Modifier.fillMaxWidth().padding(top = 7.dp).testTag("skill-expanded-${skill.stableSkillTreeId}")) {
                                    Text(skill.inGameDescription, color = AppColors.Ink.copy(alpha = .86f), style = AppType.Body)
                                    skill.specialMechanics.forEach { special ->
                                        Column(Modifier.padding(top = 8.dp).testTag("skill-special-${special.type}")) {
                                            Text(special.name, color = AppColors.Ink, style = AppType.CardTitle)
                                            Text("SPECIAL", color = AppColors.Crimson, style = AppType.Metadata)
                                            Text(special.effectSummary, color = AppColors.Ink.copy(alpha = .84f), style = AppType.Metadata, modifier = Modifier.padding(top = 2.dp))
                                        }
                                    }
                                    thresholds.forEach { threshold ->
                                        Column(Modifier.padding(top = 8.dp).testTag("skill-threshold-${skill.stableSkillTreeId}-${threshold.points}")) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(threshold.displayPoints(), color = if (threshold.points < 0) AppColors.Crimson else PaperControls.positive, style = AppType.ButtonLabel, modifier = Modifier.widthIn(min = 42.dp))
                                                Text(threshold.activatedSkillName, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 2)
                                            }
                                            Text(threshold.effectSummary, color = AppColors.Ink.copy(alpha = .84f), style = AppType.Metadata, modifier = Modifier.padding(top = 2.dp))
                                        }
                                    }
                                    SkillJewelsSection(
                                        skill = skill,
                                        relations = decorationSkillRelations,
                                        materialsById = materialsById,
                                        skillsById = skillsById,
                                        onMaterial = onMaterial
                                    )
                                }
                            }
                        }
                    }
                }
            }
                if (letters.isNotEmpty()) {
                    val visibleLetter by remember(filtered, listState) {
                        derivedStateOf {
                            filtered.getOrNull((listState.firstVisibleItemIndex - 1).coerceAtLeast(0))
                                ?.displayName?.trim()?.firstOrNull()?.uppercaseChar()
                        }
                    }
                    val scope = rememberCoroutineScope()
                    AlphabetScrubber(
                        letters = letters,
                        selectedLetter = visibleLetter,
                        onDraggingChange = onScrubbingChange,
                        onJump = { letter ->
                            firstSkillIndexForLetter(filtered, letter).takeIf { it >= 0 }?.let { index ->
                                scope.launch { listState.scrollToItem(index + 1) }
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterEnd).testTag("skills-alphabet-scrubber")
                    )
                }
            }
        }
    }
}

@Composable
private fun SkillCategoryFilterDialog(
    categories: List<SkillCategory>,
    selectedCategories: Set<String>,
    onToggle: (SkillCategory) -> Unit,
    onClearFilters: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        modifier = Modifier.dialogUserActivityModifier().testTag("skills-category-filter-dialog"),
        onDismissRequest = onDismiss,
        title = {
            DialogWindowActivityTracker()
            Text("Filter skills by category", color = AppColors.Ink)
        },
        text = {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                categories.forEach { category ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = category.name in selectedCategories,
                            onCheckedChange = { onToggle(category) },
                            modifier = Modifier.testTag("skills-category-checkbox-${category.name}"),
                            colors = CheckboxDefaults.colors(
                                checkedColor = AppColors.Crimson,
                                uncheckedColor = AppColors.Ink.copy(alpha = .65f),
                                checkmarkColor = AppColors.Parchment
                            )
                        )
                        Text(category.label, color = AppColors.Ink, style = AppType.Body)
                    }
                }
                Text(
                    "Skills matching any selected category are shown.",
                    color = AppColors.Ink.copy(alpha = .72f),
                    style = AppType.Metadata,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("skills-category-filter-done")) {
                Text("Done", color = AppColors.Crimson)
            }
        },
        dismissButton = {
            TextButton(onClick = onClearFilters, modifier = Modifier.testTag("skills-category-filter-clear")) {
                Text("Clear filters", color = AppColors.Crimson)
            }
        },
        containerColor = AppColors.Parchment,
        titleContentColor = AppColors.Ink,
        textContentColor = AppColors.Ink
    )
}

@Composable
private fun SkillJewelsSection(
    skill: SkillTree,
    relations: List<DecorationSkillRelation>,
    materialsById: Map<String, Material>,
    skillsById: Map<String, SkillTree>,
    onMaterial: (String) -> Unit
) {
    val currentRelations = remember(skill.stableSkillTreeId, relations) {
        relations.filter { it.stableSkillTreeId == skill.stableSkillTreeId }
    }
    if (currentRelations.isEmpty()) return
    var expanded by rememberSaveable("skill-jewels-${skill.stableSkillTreeId}") { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).testTag("skill-jewels-${skill.stableSkillTreeId}")) {
        Row(
            Modifier.fillMaxWidth()
                .clickable { expanded = !expanded }
                .testTag("skill-jewels-toggle-${skill.stableSkillTreeId}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Jewels (${currentRelations.size})", color = AppColors.Ink, style = AppType.CardTitle, modifier = Modifier.weight(1f))
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse Jewels" else "Expand Jewels",
                tint = AppColors.Crimson,
                modifier = Modifier.size(20.dp)
            )
        }
        if (expanded) {
            val sorted = remember(currentRelations, materialsById) {
                currentRelations.sortedWith(
                    compareBy<DecorationSkillRelation> { it.points <= 0 }
                        .thenBy { it.slotCost }
                        .thenByDescending { if (it.points > 0) it.points else Int.MIN_VALUE }
                        .thenBy { if (it.points < 0) it.points else Int.MAX_VALUE }
                        .thenBy { materialsById[it.stableDecorationItemId]?.name.orEmpty().lowercase() }
                        .thenBy { it.stableDecorationItemId }
                )
            }
            sorted.forEach { relation ->
                val material = materialsById[relation.stableDecorationItemId] ?: return@forEach
                val jewelRelations = relations.filter { it.stableDecorationItemId == relation.stableDecorationItemId }
                val orderedEffects = jewelRelations
                    .filter { it.stableSkillTreeId == skill.stableSkillTreeId } +
                    jewelRelations
                        .filter { it.stableSkillTreeId != skill.stableSkillTreeId && it.points > 0 }
                        .sortedWith(compareByDescending<DecorationSkillRelation> { it.points }.thenBy { it.stableSkillTreeId }) +
                    jewelRelations
                        .filter { it.stableSkillTreeId != skill.stableSkillTreeId && it.points < 0 }
                        .sortedWith(compareBy<DecorationSkillRelation> { it.points }.thenBy { it.stableSkillTreeId })
                Column(
                    Modifier.fillMaxWidth()
                        .clickable { onMaterial(material.id) }
                        .padding(vertical = 5.dp)
                        .testTag("skill-jewel-row-${skill.stableSkillTreeId}-${material.id}")
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        ItemIcon(material.gameItemId, material.name, Modifier.size(30.dp))
                        Spacer(Modifier.width(7.dp))
                        Column(Modifier.weight(1f)) {
                            Text(material.name, color = AppColors.Ink, style = AppType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${relation.slotCost} slot${if (relation.slotCost == 1) "" else "s"}",
                                color = AppColors.Ink.copy(alpha = .66f),
                                style = AppType.Metadata
                            )
                        }
                    }
                    Column(
                        Modifier
                            .padding(start = 37.dp, top = 3.dp)
                            .testTag("skill-jewel-effects-order-${material.id}-${orderedEffects.joinToString("_") { it.stableSkillTreeId }}")
                    ) {
                        orderedEffects.forEach { effect ->
                            val effectName = skillsById[effect.stableSkillTreeId]?.displayName ?: effect.stableSkillTreeId
                            Row(
                                Modifier.fillMaxWidth().testTag("skill-jewel-effect-${material.id}-${effect.stableSkillTreeId}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SignedSkillChip(
                                    effect.points,
                                    Modifier.testTag("skill-jewel-delta-${material.id}-${effect.stableSkillTreeId}")
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    effectName,
                                    color = AppColors.Ink,
                                    style = AppType.Body,
                                    modifier = Modifier.testTag("skill-jewel-effect-name-${material.id}-${effect.stableSkillTreeId}"),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .35f))
            }
        }
    }
}

private fun signedSkillPoints(points: Int): String = if (points >= 0) "+$points" else points.toString()

@Composable
internal fun SignedSkillChip(points: Int, modifier: Modifier = Modifier) {
    val accent = if (points < 0) AppColors.Crimson else AppColors.Moss
    Surface(
        modifier = modifier.defaultMinSize(minWidth = 32.dp).heightIn(min = 24.dp),
        color = accent.copy(alpha = .16f),
        contentColor = accent,
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = .42f))
    ) {
        Box(
            Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(signedSkillPoints(points), style = AppType.ButtonLabel, maxLines = 1)
        }
    }
}
