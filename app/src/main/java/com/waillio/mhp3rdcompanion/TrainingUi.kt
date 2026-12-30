package com.waillio.mhp3rdcompanion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.waillio.mhp3rdcompanion.data.*

@Composable
internal fun TrainingBadge(training: TrainingQuest, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(width = 58.dp, height = 42.dp),
        color = AppColors.NightRaised,
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(1.dp, AppColors.Gold)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(training.trainingClass.take(1).uppercase(), color = AppColors.Gold, style = AppType.ButtonLabel, maxLines = 1)
            training.stars?.let { Text("★$it", color = AppColors.Parchment, style = AppType.Metadata, maxLines = 1) }
        }
    }
}

@Composable
internal fun TrainingBrowser(
    trainingQuests: List<TrainingQuest>,
    monsters: List<Monster>,
    smallMonsters: List<SmallMonster>,
    materials: List<Material>,
    query: String,
    listState: LazyListState,
    displayTerminology: DisplayTerminology = DisplayTerminology(),
    onTraining: (TrainingQuest) -> Unit
) {
    var selectedClassName by rememberSaveable { mutableStateOf("ALL") }
    val displayObjective = remember(trainingQuests, monsters, smallMonsters, materials, displayTerminology) {
        trainingQuests.associate { training ->
            training.id to (displayTerminology.objectiveByStableId[training.id]
                ?: trainingObjectiveDisplayText(training.objectiveTargets, monsters, smallMonsters, materials))
        }
    }
    val classes = listOf("ALL", "BEGINNER", "GROUP", "CHALLENGE")
    val filtered = remember(trainingQuests, query, selectedClassName) {
        val q = query.trim()
        trainingQuests.filter { training ->
            (selectedClassName == "ALL" || training.trainingClass.equals(selectedClassName, ignoreCase = true)) &&
                (q.isBlank() || listOf(training.canonicalDisplayName, training.japaneseName, training.objective, training.location)
                    .any { it.contains(q, ignoreCase = true) })
        }.sortedWith(compareBy({ it.stars ?: Int.MAX_VALUE }, { it.canonicalDisplayName }))
    }
    Column(Modifier.fillMaxSize().testTag("training-browser")) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            classes.forEach { clazz ->
                CompactFilter(
                    when (clazz) { "ALL" -> "All"; "BEGINNER" -> "Beginner"; "GROUP" -> "Group"; else -> "Challenge" },
                    selectedClassName == clazz,
                    Modifier.testTag("training-filter-${clazz.lowercase()}")
                ) { selectedClassName = clazz }
            }
            Text("${filtered.size}/${trainingQuests.size}", color = AppColors.Gold, style = AppType.Metadata, modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp))
        }
        if (filtered.isEmpty()) {
            EmptyState(Icons.Default.SearchOff, "No training found", "Try another query or filter")
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("training-list"),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filtered, key = { it.id }) { training ->
                    ParchmentSurface(
                        Modifier.fillMaxWidth().clickable { onTraining(training) }.testTag("training-row-${training.id}")
                    ) {
                        Row(Modifier.fillMaxWidth().padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            TrainingBadge(training)
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(training.canonicalDisplayName, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(
                                        training.trainingClass.replaceFirstChar { it.uppercase() },
                                        training.stars?.let { "★$it" },
                                        training.location.takeIf { it.isNotBlank() },
                                        training.participantLimit?.let { "$it players" }
                                    ).joinToString(" · "),
                                    color = AppColors.Ink.copy(alpha = .74f), style = AppType.Metadata, maxLines = 1
                                )
                                val objective = displayObjective[training.id] ?: training.objective.takeIf { it.isNotBlank() }
                                objective?.let { Text(it, color = AppColors.Ink.copy(alpha = .68f), style = AppType.Metadata, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrainingDetailScreen(
    training: TrainingQuest,
    monsters: List<Monster>,
    smallMonsters: List<SmallMonster>,
    items: List<Material>,
    weapons: List<Weapon>,
    skills: List<SkillTree> = emptyList(),
    displayTerminology: DisplayTerminology = DisplayTerminology(),
    onBack: () -> Unit,
    onItem: (String) -> Unit,
    onWeapon: (String) -> Unit,
    onSkill: (String) -> Unit = {}
) {
    var selectedTab by rememberSaveable(training.id) { mutableIntStateOf(0) }
    val itemByGameId = remember(items) { items.mapNotNull { it.gameItemId?.let { id -> id to it } }.toMap() }
    val weaponById = remember(weapons) { weapons.associateBy { it.stableWeaponId } }
    val objectiveDisplay = remember(training, monsters, smallMonsters, items, displayTerminology) {
        displayTerminology.objectiveByStableId[training.id]
            ?: trainingObjectiveDisplayText(training.objectiveTargets, monsters, smallMonsters, items)
    }
    val appearingMonsterNames = remember(training, monsters, smallMonsters) {
        trainingAppearingMonsterDisplayNames(training.appearingMonsterIds, monsters, smallMonsters)
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = AppDimens.ScreenPadding).testTag("training-detail-${training.id}"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item(key = "training-header") {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(5.dp)); Text(stringResource(R.string.action_back), style = AppType.ButtonLabel)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TrainingBadge(training, Modifier.size(width = 64.dp, height = 48.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(training.canonicalDisplayName, color = AppColors.Parchment, style = AppType.ScreenTitle, maxLines = 2)
                    Text(listOfNotNull(training.trainingClass, training.location.takeIf { it.isNotBlank() }).joinToString(" · "), color = AppColors.Gold, style = AppType.Metadata, maxLines = 1)
                }
            }
        }
        item(key = "training-tabs") {
            Row(Modifier.fillMaxWidth().height(36.dp).testTag("training-tabs"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Overview", "Loadouts", "Rewards").forEachIndexed { index, title ->
                    CompactFilter(title, selectedTab == index, Modifier.weight(1f).testTag("training-tab-$index")) { selectedTab = index }
                }
            }
        }
        when (selectedTab) {
            0 -> item(key = "training-overview") {
                SectionCard("Overview", Modifier.fillMaxWidth(), accent = AppColors.Steel) {
                    val meta = listOfNotNull(training.stars?.let { "★$it" }, training.location.takeIf { it.isNotBlank() }, training.timeLimitSeconds?.let(::trainingTimeLimitLabel), training.participantLimit?.let { "$it players" }).joinToString(" · ")
                    if (meta.isNotBlank()) Text(meta, color = AppColors.Ink.copy(alpha = .75f), style = AppType.Metadata)
                    val objective = objectiveDisplay ?: training.objective.takeIf { it.isNotBlank() }
                    objective?.let { Text(it, color = AppColors.Ink, style = AppType.Body, modifier = Modifier.padding(top = 5.dp)) }
                    if (appearingMonsterNames.isNotEmpty()) Text("Appearing: " + appearingMonsterNames.joinToString(" · "), color = AppColors.Ink.copy(alpha = .8f), style = AppType.Metadata, modifier = Modifier.padding(top = 3.dp))
                    if (training.resultGrades.rows.isNotEmpty()) {
                        Text("Results" + if (training.resultGrades.provisional) " · provisional" else "", color = AppColors.Gold, style = AppType.CardTitle, modifier = Modifier.padding(top = 7.dp))
                        training.resultGrades.rows.forEach { grade -> Text(listOfNotNull(grade.grade, grade.thresholdSeconds?.let(::trainingGradeThresholdLabel)?.let { "≤$it" }, trainingConditionLabel(grade.condition)).joinToString(" · "), color = AppColors.Ink, style = AppType.Metadata) }
                    }
                    if (training.suppliedItems.isNotEmpty()) {
                        Text("Supplied Items", color = AppColors.Gold, style = AppType.CardTitle, modifier = Modifier.padding(top = 7.dp))
                        training.suppliedItems.forEach { supplied -> TrainingItemRow(supplied.gameItemId, supplied.quantity, itemByGameId, onItem) }
                    }
                }
            }
            1 -> item(key = "training-loadouts") {
                SectionCard("Loadouts · ${training.loadouts.size}", Modifier.fillMaxWidth(), accent = AppColors.Moss) {
                    training.loadouts.forEachIndexed { index, loadout ->
                        if (index > 0) HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f), modifier = Modifier.padding(vertical = 5.dp))
                        Text("Loadout ${index + 1}", color = AppColors.Gold, style = AppType.CardTitle)
                        val weapon = loadout.weaponStableId?.let(weaponById::get)
                        if (weapon != null) {
                            Row(Modifier.fillMaxWidth().clickable { onWeapon(weapon.id) }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                WeaponIcon(weapon.weaponType, weapon.rarity, Modifier.size(30.dp)); Spacer(Modifier.width(7.dp)); Text(weapon.name, color = AppColors.Ink, style = AppType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else Text("Weapon class: ${canonicalWeaponTypeLabel(loadout.weaponType)}", color = AppColors.Ink, style = AppType.Body)
                        loadout.armorRaw.forEach { raw ->
                            Text(displayTerminology.trainingArmorByRaw[raw] ?: raw, color = AppColors.Ink.copy(alpha = .8f), style = AppType.Metadata, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        loadout.charmRaw?.takeIf { it.isNotBlank() }?.let { raw ->
                            Text("Charm: ${displayTerminology.trainingCharmByRaw[raw] ?: raw}", color = AppColors.Ink.copy(alpha = .8f), style = AppType.Metadata, maxLines = 1)
                        }
                        loadout.skillsRaw?.takeIf { it.isNotBlank() }?.let { raw ->
                            val labels = raw.split(Regex("[、，,/]+"))
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                            Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Skills:", color = AppColors.Ink.copy(alpha = .8f), style = AppType.Metadata)
                                Spacer(Modifier.width(4.dp))
                                labels.forEachIndexed { index, sourceLabel ->
                                    if (index > 0) Text(" · ", color = AppColors.Ink.copy(alpha = .65f), style = AppType.Metadata)
                                    val label = displayTerminology.trainingSkillByRaw[sourceLabel] ?: sourceLabel
                                    val target = skills.firstOrNull { skill ->
                                        skill.displayName.equals(label, ignoreCase = true) ||
                                            skill.tmoDisplayName.equals(label, ignoreCase = true) ||
                                            skill.thresholds.any { it.activatedSkillName.equals(label, ignoreCase = true) }
                                    }
                                    Text(
                                        label,
                                        color = if (target != null) AppColors.Crimson else AppColors.Ink.copy(alpha = .8f),
                                        style = AppType.Metadata,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = if (target != null) Modifier.clickable { onSkill(target.stableSkillTreeId) }.testTag("training-skill-link-${target.stableSkillTreeId}") else Modifier
                                    )
                                }
                            }
                        }
                        loadout.suppliedItems.forEach { supplied -> TrainingItemRow(supplied.gameItemId, supplied.quantity, itemByGameId, onItem) }
                    }
                }
            }
            else -> item(key = "training-rewards") {
                SectionCard("Rewards · ${training.rewards.size}", Modifier.fillMaxWidth(), accent = AppColors.Crimson) {
                    if (training.rewards.isEmpty()) {
                        Text("No reward data available", color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata)
                    } else {
                        training.rewards
                            .groupBy { it.rewardType }
                            .toList()
                            .sortedWith(compareBy<Pair<String, List<TrainingReward>>> { trainingRewardPoolOrder(it.first) }.thenBy { it.first })
                            .forEach { (rawRewardType, rewards) ->
                            val group = trainingRewardPoolDisplayLabel(rawRewardType)
                            group?.let { Text(it, color = AppColors.Gold, style = AppType.CardTitle) }
                            rewards.forEach { reward ->
                                val material = itemByGameId[reward.gameItemId]
                                Row(Modifier.fillMaxWidth().then(if (material != null) Modifier.clickable { onItem(material.id) } else Modifier).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ItemIcon(reward.gameItemId, material?.name, Modifier.size(30.dp)); Spacer(Modifier.width(7.dp)); Text(material?.name ?: "Unknown item", color = AppColors.Ink, style = AppType.Body, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val detail = listOfNotNull(
                                        reward.quantity?.takeIf { reward.quantitySemantics == "EXPLICIT" }?.let { "×$it" },
                                        reward.probabilityValuePercent?.takeIf { reward.probabilitySemantics != "SOURCE_UNSUPPORTED" }?.let { "$it%" }
                                    ).joinToString(" · ")
                                    if (detail.isNotBlank()) Text(detail, color = AppColors.Crimson, style = AppType.Metadata, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** User-facing labels for source reward pools.  The production rewardType
 * remains the accepted Japanese source/category value; only the runtime
 * presentation is localized here. */
internal fun trainingRewardGroupDisplayLabel(rewardType: String): String = when (rewardType) {
    "確定報酬" -> "Guaranteed Rewards"
    "基本報酬" -> "Basic Rewards"
    "追加報酬" -> "Additional Rewards"
    else -> rewardType.ifBlank { "Reward" }
}

private fun trainingRewardPoolOrder(rewardType: String): Int = when (rewardType) {
    "確定報酬" -> 0
    "基本報酬" -> 1
    "追加報酬" -> 2
    else -> Int.MAX_VALUE
}

@Composable
private fun TrainingItemRow(gameItemId: Int, quantity: Int?, itemByGameId: Map<Int, Material>, onItem: (String) -> Unit) {
    val material = itemByGameId[gameItemId]
    Row(Modifier.fillMaxWidth().then(if (material != null) Modifier.clickable { onItem(material.id) } else Modifier).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        ItemIcon(gameItemId, material?.name, Modifier.size(25.dp)); Spacer(Modifier.width(6.dp)); Text(material?.name ?: "Item #$gameItemId", color = AppColors.Ink.copy(alpha = .85f), style = AppType.Metadata, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); quantity?.let { Text("×$it", color = AppColors.Crimson, style = AppType.Metadata) }
    }
}
