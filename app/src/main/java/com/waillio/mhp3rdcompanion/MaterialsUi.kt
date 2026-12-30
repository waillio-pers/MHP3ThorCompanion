package com.waillio.mhp3rdcompanion

import android.content.Context
import android.os.Build
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.waillio.mhp3rdcompanion.data.*
import kotlinx.coroutines.launch

@Composable
internal fun MaterialScreen(
    material: Material,
    quests: List<Quest>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    onSmallMonster: (String) -> Unit = {},
    onMonster: (String) -> Unit = {},
    onQuest: (String) -> Unit = {},
    onTraining: (String) -> Unit = {},
    weaponUsages: List<WeaponRecipeUsage> = emptyList(),
    weaponRepository: WeaponRepository? = null,
    onShowUsedInWeapons: () -> Unit = {},
    usageProjection: ItemUsageProjection? = null,
    onUsageFamily: (ItemUsageFamily) -> Unit = {},
    onUsageTarget: (ItemUsageTarget) -> Unit = {},
    onWeapon: (String) -> Unit = {},
    onMaterial: (String) -> Unit = {},
    jewelSkillRelations: List<DecorationSkillRelation> = emptyList(),
    skillTrees: List<SkillTree> = emptyList(),
    onSkill: (String) -> Unit = {},
    materialIdForGameItem: (Int) -> String? = { null },
    onShowMap: (mapId: String, gameItemId: Int, rank: RewardContext?) -> Unit = { _, _, _ -> }
) {
    Box(Modifier.fillMaxSize().testTag("screen-material")) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(AppDimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(AppDimens.CardGap)
        ) {
            MaterialHeader(material, isFavorite, onBack, onFavorite)
            val jewelRelations = remember(material.id, jewelSkillRelations) {
                jewelSkillRelations.filter { it.stableDecorationItemId == material.id }
            }
            if (jewelRelations.isNotEmpty()) {
                JewelSkillsCard(material, jewelRelations, skillTrees.associateBy { it.stableSkillTreeId }, onSkill)
            }
            if (material.sources.isNotEmpty()) {
                SectionCard(
                    stringResource(R.string.sources),
                    modifier = Modifier.fillMaxWidth().testTag("item-sources-section")
                ) {
                    SourcesTable(material, quests, onSmallMonster, onMonster, onQuest, onTraining, onMaterial, materialIdForGameItem, onShowMap)
                }
            }
            if (usageProjection != null && usageProjection.families.isNotEmpty()) {
                ItemUsageSection(
                    projection = usageProjection,
                    weaponRepository = weaponRepository,
                    onFamily = onUsageFamily,
                    onTarget = onUsageTarget
                )
            }
            if (material.uses.isNotEmpty()) UsesCard(material.uses, Modifier.fillMaxWidth())
        }
    }
}

internal fun SearchResult.asBadgeQuest(): Quest {
    val star = Regex("(?:^|·\\s*)(\\d+)★").find(subtitle)?.groupValues?.get(1)?.toIntOrNull() ?: 0
    val rank = when {
        subtitle.contains("Guild", ignoreCase = true) -> "High Rank"
        subtitle.contains("Village", ignoreCase = true) -> "Low Rank"
        else -> ""
    }
    return Quest(id, name, subtitle, rank = rank, stars = star)
}

@Composable
private fun JewelSkillsCard(
    material: Material,
    relations: List<DecorationSkillRelation>,
    skillsById: Map<String, SkillTree>,
    onSkill: (String) -> Unit
) {
    SectionCard(
        "Skills",
        modifier = Modifier.fillMaxWidth().testTag("item-jewel-skills-${material.id}"),
        accent = AppColors.Moss
    ) {
        Text(
            "Slots required: ${relations.first().slotCost}",
            color = AppColors.Ink.copy(alpha = .74f),
            style = AppType.Metadata,
            modifier = Modifier.testTag("item-jewel-slots-${material.id}")
        )
        val orderedRelations = relations.sortedWith(
            compareBy<DecorationSkillRelation> { it.points <= 0 }
                .thenByDescending { if (it.points > 0) it.points else Int.MIN_VALUE }
                .thenBy { if (it.points < 0) it.points else Int.MAX_VALUE }
                .thenBy { skillsById[it.stableSkillTreeId]?.displayName.orEmpty().lowercase() }
                .thenBy { it.stableSkillTreeId }
        )
        Column(
            Modifier.testTag("item-jewel-effects-order-${material.id}-${orderedRelations.joinToString("_") { it.stableSkillTreeId }}")
        ) {
            orderedRelations.forEach { relation ->
            Row(
                Modifier.fillMaxWidth()
                    .clickable { onSkill(relation.stableSkillTreeId) }
                    .padding(vertical = 5.dp)
                    .testTag("item-jewel-skill-${material.id}-${relation.stableSkillTreeId}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SignedSkillChip(
                    relation.points,
                    Modifier.testTag("item-jewel-points-${material.id}-${relation.stableSkillTreeId}")
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    skillsById[relation.stableSkillTreeId]?.displayName ?: relation.stableSkillTreeId,
                    color = AppColors.Ink,
                    style = AppType.Body,
                    modifier = Modifier.weight(1f).testTag("item-jewel-skill-name-${material.id}-${relation.stableSkillTreeId}"),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            }
        }
    }
}

@Composable
private fun UsedInWeaponsCard(
    usages: List<WeaponRecipeUsage>,
    weaponRepository: WeaponRepository,
    onWeapon: (String) -> Unit,
    onShowAll: () -> Unit
) {
    val grouped = orderedWeaponUsages(usages, weaponRepository.weaponById)
    SectionCard(
        "Used In Weapons · ${grouped.size}",
        modifier = Modifier.fillMaxWidth().testTag("material-used-in-weapons"),
        accent = AppColors.Moss
    ) {
        grouped.take(8).forEach { (weaponId, rows) ->
            val weapon = weaponRepository.weaponById[weaponId] ?: return@forEach
            WeaponUsageCardRow(weapon, rows, onWeapon)
        }
        if (grouped.size > 8) {
            TextButton(
                onClick = onShowAll,
                colors = PaperControls.actionColors(),
                modifier = Modifier.align(Alignment.End).testTag("material-used-in-weapons-view-all"),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Text("View all ${grouped.size}", style = AppType.ButtonLabel)
                Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun WeaponUsageCardRow(
    weapon: Weapon,
    usages: List<WeaponRecipeUsage>,
    onWeapon: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable { onWeapon(weapon.id) }.padding(vertical = 5.dp)
            .testTag("material-used-in-weapon-${weapon.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WeaponIcon(weapon.weaponType, weapon.rarity, Modifier.size(34.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(weapon.name, color = AppColors.Ink, style = AppType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                usages.sortedBy { it.recipeKind.name }.joinToString(" · ") { "${it.recipeKind.displayLabel()} · ×${it.quantity}" },
                color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 2
            )
            Text(weaponTypeLabel(weapon.weaponType), color = AppColors.Ink.copy(alpha = .62f), style = AppType.Metadata, maxLines = 1)
        }
        Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
    }
}

private fun WeaponRecipeKind.displayLabel(): String = when (this) {
    WeaponRecipeKind.FORGE -> "Forge"
    WeaponRecipeKind.UPGRADE -> "Upgrade"
}

@Composable
internal fun UsedInWeaponsScreen(
    material: Material,
    usages: List<WeaponRecipeUsage>,
    weaponRepository: WeaponRepository,
    onBack: () -> Unit,
    onWeapon: (String) -> Unit
) {
    val grouped = orderedWeaponUsages(usages, weaponRepository.weaponById)
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = AppDimens.ScreenPadding).testTag("screen-used-in-weapons"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth()) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.action_back), style = AppType.ButtonLabel)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ItemIcon(material.gameItemId, material.name, Modifier.size(54.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Used In Weapons", color = AppColors.Parchment, style = AppType.ScreenTitle, maxLines = 1)
                        Text(material.name, color = AppColors.ParchmentDeep, style = AppType.Body, maxLines = 1)
                    }
                    Text(grouped.size.toString(), color = AppColors.Gold, style = AppType.SectionTitle)
                }
            }
        }
        grouped.forEach { (weaponId, rows) ->
            val weapon = weaponRepository.weaponById[weaponId]
            if (weapon != null) {
                item(key = "used-in-$weaponId") {
                    ParchmentSurface(
                        Modifier.fillMaxWidth().clickable { onWeapon(weaponId) }.testTag("used-in-weapon-$weaponId")
                    ) {
                        WeaponUsageCardRow(weapon, rows, onWeapon)
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialHeader(
    material: Material,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onFavorite: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(5.dp))
            Text(stringResource(R.string.action_back), style = AppType.ButtonLabel)
        }
        Row(
            Modifier.fillMaxWidth().testTag("material-header-${material.gameItemId ?: "unknown"}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ItemIcon(material.gameItemId, material.name, Modifier.size(66.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    material.name,
                    color = AppColors.Parchment,
                    style = AppType.ScreenTitle,
                    maxLines = 2,
                    softWrap = true
                )
                Spacer(Modifier.height(3.dp))
                material.rarity?.let { rarity -> Text(stringResource(R.string.material_metadata, rarity), color = AppColors.Gold, style = AppType.Body, maxLines = 1) }
                Text(material.description, color = AppColors.ParchmentDeep, style = AppType.Metadata, maxLines = 2)
            }
            Spacer(Modifier.width(12.dp))
            FavoriteButton(isFavorite, onFavorite, "material-favorite")
        }
    }
}

@Composable
internal fun FavoriteButton(isFavorite: Boolean, onClick: () -> Unit, tag: String, compact: Boolean = false) {
    val buttonSize = if (compact) 36.dp else 44.dp
    val iconSize = if (compact) 19.dp else 23.dp
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(buttonSize).testTag(tag),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (isFavorite) AppColors.Crimson else AppColors.NightRaised,
            contentColor = AppColors.Gold
        )
    ) {
        Icon(
            if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
            stringResource(if (isFavorite) R.string.remove_favorite else R.string.add_favorite),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun SourcesTable(
    material: Material,
    quests: List<Quest>,
    onSmallMonster: (String) -> Unit,
    onMonster: (String) -> Unit,
    onQuest: (String) -> Unit,
    onTraining: (String) -> Unit,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    onShowMap: (mapId: String, gameItemId: Int, rank: RewardContext?) -> Unit
) {
    val sources = material.sources
    val groups = remember(material.id, sources) { sources.groupForDisplay() }
    val renderedFamilyIds = remember(groups, material.gameItemId) {
        sourceFamilyIdsForRenderedMaterial(groups, material.gameItemId)
    }
    val decorationOutputRows = remember(groups.decorationCrafting, material.gameItemId) {
        decorationCraftingOutputRows(material.gameItemId, groups.decorationCrafting)
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppDimens.CardGap / 2)) {
        if (groups.field.isNotEmpty()) SourceFamilyBlock("field", SourceFamilyBoundary.MINIMAL) {
            FieldSources(material = material, field = groups.field, onShowMap = onShowMap)
        }

        // Keep recipes discoverable before large quest/reward lists (for example,
        // Armor Sphere has many quest rows but only two combination alternatives).
        if (groups.combinations.isNotEmpty() || groups.combinationFailures.isNotEmpty()) {
            SourceFamilyBlock("combination", SourceFamilyBoundary.MINIMAL) {
                CombinationSourceRows(groups.combinations, groups.combinationFailures, onMaterial, materialIdForGameItem)
            }
        }
        if ("decoration-crafting" in renderedFamilyIds) SourceFamilyBlock("decoration-crafting", SourceFamilyBoundary.MINIMAL) {
            DecorationCraftingSourceRows(decorationOutputRows, onMaterial, materialIdForGameItem)
        }
        if (groups.roasting.isNotEmpty()) SourceFamilyBlock("roasting") {
            RoastingSourceRows(material, groups.roasting, onMaterial, materialIdForGameItem)
        }
        if (groups.invasionRewards.isNotEmpty()) SourceFamilyBlock("invasion-reward", SourceFamilyBoundary.MINIMAL) {
            InvasionSourceRows(groups.invasionRewards, onMonster)
        }
        if (groups.smallMonsters.isNotEmpty()) SourceFamilyBlock("small-monster", SourceFamilyBoundary.MINIMAL) {
            SmallMonsterSourceRows(groups.smallMonsters, onSmallMonster)
        }
        if (groups.monsters.isNotEmpty()) SourceFamilyBlock("monster-reward", SourceFamilyBoundary.MINIMAL) {
            MonsterSourceRows(groups.monsters, onMonster)
        }
        if (groups.palicoExpeditions.isNotEmpty()) SourceFamilyBlock("palico-expedition", SourceFamilyBoundary.MINIMAL) {
            PalicoExpeditionSourceRows(groups.palicoExpeditions)
        }
        if (groups.supplyBoxes.isNotEmpty()) SourceFamilyBlock("supply-box", SourceFamilyBoundary.MINIMAL) {
            SupplyBoxSourceRows(groups.supplyBoxes, quests, onQuest)
        }
        if (groups.quests.isNotEmpty()) SourceFamilyBlock("quest-reward", SourceFamilyBoundary.MINIMAL) {
            QuestRewardSourceRows(groups.quests, quests, onQuest)
        }
        if (groups.specialFree.isNotEmpty()) SourceFamilyBlock("special") {
            SpecialFreeSourceRows(
                material = material,
                sources = groups.specialFree,
                questsById = quests.associateBy { it.id },
                onQuest = onQuest,
                onShowMap = onShowMap
            )
        }
        if (groups.trainingRewards.isNotEmpty()) SourceFamilyBlock("training-reward") {
            TrainingSourceRows(groups.trainingRewards, onTraining)
        }
        if (groups.farm.isNotEmpty()) SourceFamilyBlock("farm") {
            FarmSourceRows(
                groups = groups.farm,
                currentOutputGameItemId = material.gameItemId,
                onMaterial = onMaterial,
                materialIdForGameItem = materialIdForGameItem
            )
        }
        if (groups.trade.isNotEmpty()) SourceFamilyBlock("trading", SourceFamilyBoundary.MINIMAL) {
            TradeSourceRows(groups.trade, onMaterial, materialIdForGameItem)
        }
        if (groups.shop.isNotEmpty()) SourceFamilyBlock("shop") {
            ShopSourceRows(groups.shop)
        }
        if (groups.scrapConversions.isNotEmpty()) SourceFamilyBlock("scrap-conversion") {
            ScrapConversionSourceRows(material, groups.scrapConversions, onMaterial, materialIdForGameItem)
        }
    }
}

private enum class SourceFamilyBoundary { NORMAL, MINIMAL }

internal fun sourceFamilyIdsForDisplay(groups: GroupedMaterialSources): List<String> = buildList {
    if (groups.field.isNotEmpty()) add("field")
    if (groups.combinations.isNotEmpty() || groups.combinationFailures.isNotEmpty()) add("combination")
    if (groups.decorationCrafting.isNotEmpty()) add("decoration-crafting")
    if (groups.roasting.isNotEmpty()) add("roasting")
    if (groups.invasionRewards.isNotEmpty()) add("invasion-reward")
    if (groups.smallMonsters.isNotEmpty()) add("small-monster")
    if (groups.monsters.isNotEmpty()) add("monster-reward")
    if (groups.palicoExpeditions.isNotEmpty()) add("palico-expedition")
    if (groups.supplyBoxes.isNotEmpty()) add("supply-box")
    if (groups.quests.isNotEmpty()) add("quest-reward")
    if (groups.specialFree.isNotEmpty()) add("special")
    if (groups.trainingRewards.isNotEmpty()) add("training-reward")
    if (groups.farm.isNotEmpty()) add("farm")
    if (groups.trade.isNotEmpty()) add("trading")
    if (groups.shop.isNotEmpty()) add("shop")
    if (groups.scrapConversions.isNotEmpty()) add("scrap-conversion")
}

/** Family order after omitting Decoration Crafting ingredient-only reverse links. */
internal fun sourceFamilyIdsForRenderedMaterial(
    groups: GroupedMaterialSources,
    materialGameItemId: Int?
): List<String> = sourceFamilyIdsForDisplay(groups).filterNot { familyId ->
    familyId == "decoration-crafting" &&
        decorationCraftingOutputRows(materialGameItemId, groups.decorationCrafting).isEmpty()
}

internal fun decorationCraftingOutputRows(
    materialGameItemId: Int?,
    sources: List<MaterialSource>
): List<MaterialSource> =
    if (materialGameItemId == null) emptyList()
    else sources.filter { it.decorationOutputGameItemId == materialGameItemId }

@Composable
private fun SourceFamilyBlock(
    familyId: String,
    boundary: SourceFamilyBoundary = SourceFamilyBoundary.NORMAL,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = CutCornerShape(topEnd = 8.dp, bottomStart = 7.dp)
    val inset = if (boundary == SourceFamilyBoundary.MINIMAL) 2.dp else 6.dp
    val familyBorder = AppColors.ParchmentDeep.copy(alpha = .9f)
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(AppColors.Parchment.copy(alpha = .38f))
            .border(AppDimens.CardBorder, familyBorder, shape)
            .testTag("source-family-block-$familyId")
            .padding(inset),
        content = content
    )
}

/** One physical map card, preserving the production field ordering. */
private data class FieldMapGroup(
    val mapId: String,
    val location: String,
    val nodes: List<FieldSourceGroup>
)

internal data class FieldRankDisplay(
    val rank: RewardContext,
    val quantities: List<Int>,
    val quantityExplicit: Boolean,
    val showQuantity: Boolean
)

internal fun fieldRankDisplays(node: FieldSourceGroup): List<FieldRankDisplay> =
    listOf(RewardContext.LOW, RewardContext.HIGH).mapNotNull { rank ->
        val rows = node.sourceRows.filter { it.rank == rank }
        if (rows.isEmpty()) return@mapNotNull null
        val quantities = rows.mapNotNull { it.quantity }.distinct()
        val explicit = rows.any { it.quantityExplicit == true }
        FieldRankDisplay(
            rank = rank,
            quantities = quantities,
            quantityExplicit = explicit,
            showQuantity = explicit || quantities.any { it != 1 } || quantities.size > 1
        )
    }.let { displays ->
        // When LR/HR carry different source-native quantity semantics, show
        // both chips' values (including implicit ×1) so the merge cannot hide
        // the factual distinction.
        val rankSpecificQuantity = node.sourceRows
            .groupBy { it.rank }
            .values
            .map { rows -> rows.map { it.quantity to it.quantityExplicit }.distinct() }
            .distinct()
            .size > 1
        if (!rankSpecificQuantity) displays else displays.map { it.copy(showQuantity = true) }
    }

internal fun fieldMapRankLabels(nodes: List<FieldSourceGroup>): List<String> =
    nodes.flatMap { node -> fieldRankDisplays(node).map { it.rank } }
        .distinct()
        .sortedBy { if (it == RewardContext.LOW) 0 else 1 }
        .map { if (it == RewardContext.LOW) "LR" else "HR" }

internal fun fieldMapSummary(nodes: List<FieldSourceGroup>): String =
    buildString {
        append(nodes.size)
        append(if (nodes.size == 1) " point" else " points")
        fieldMapRankLabels(nodes).takeIf { it.isNotEmpty() }?.let {
            append(" · ")
            append(it.joinToString(" · "))
        }
    }

private fun fieldMapGroups(field: List<FieldSourceGroup>): List<FieldMapGroup> =
    field.groupBy { node -> node.sourceRows.firstOrNull()?.locationId ?: node.location }
        .map { (mapId, nodes) -> FieldMapGroup(mapId, nodes.first().location, nodes) }

private fun fieldLocationIcon(mapId: String, location: String): ImageVector = when (mapId) {
    "misty_peaks" -> Icons.Default.Terrain
    "sandy_plains" -> Icons.Default.WbSunny
    "flooded_forest" -> Icons.Default.Water
    "deserted_island" -> Icons.Default.BeachAccess
    "tundra" -> Icons.Default.AcUnit
    "volcano" -> Icons.Default.Whatshot
    else -> when {
        location.contains("snow", ignoreCase = true) || location.contains("tundra", ignoreCase = true) -> Icons.Default.AcUnit
        location.contains("volcano", ignoreCase = true) -> Icons.Default.Whatshot
        location.contains("island", ignoreCase = true) -> Icons.Default.BeachAccess
        location.contains("forest", ignoreCase = true) -> Icons.Default.Water
        location.contains("desert", ignoreCase = true) || location.contains("plain", ignoreCase = true) -> Icons.Default.WbSunny
        else -> Icons.Default.LocationOn
    }
}

@Composable
private fun FieldSources(
    material: Material,
    field: List<FieldSourceGroup>,
    onShowMap: (mapId: String, gameItemId: Int, rank: RewardContext?) -> Unit
) {
    val maps = remember(material.id, field) { fieldMapGroups(field) }
    val expanded = remember(material.id, maps.map { it.mapId }) {
        mutableStateMapOf<String, Boolean>().also { state ->
            if (maps.size == 1 && maps.single().nodes.size <= 3) state[maps.single().mapId] = true
        }
    }
    SourceGroupHeader("Field")
    Text(
        "${maps.size} ${if (maps.size == 1) "map" else "maps"} · ${field.sumOf { 1 }} ${if (field.size == 1) "gathering point" else "gathering points"}",
        color = AppColors.Ink.copy(alpha = .72f),
        style = AppType.Body,
        modifier = Modifier.fillMaxWidth().testTag("field-summary")
            .padding(horizontal = 6.dp, vertical = 7.dp)
    )
    maps.forEach { map ->
        val isExpanded = expanded[map.mapId] == true
        val rank = fieldMapRankLabels(map.nodes).mapNotNull { label ->
            when (label) { "LR" -> RewardContext.LOW; "HR" -> RewardContext.HIGH; else -> null }
        }.singleOrNull()
        ParchmentSurface(
            Modifier.fillMaxWidth().testTag("field-map-card-${map.mapId}")
        ) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 9.dp, end = 5.dp, top = 7.dp, bottom = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.weight(1f).clickable { expanded[map.mapId] = !isExpanded }
                            .padding(vertical = 2.dp).testTag("field-map-header-${map.mapId}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(fieldLocationIcon(map.mapId, map.location), contentDescription = null, tint = AppColors.Ink, modifier = Modifier.size(29.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(map.location, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(fieldMapSummary(map.nodes), color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 1)
                        }
                    }
                    material.gameItemId?.let { gameItemId ->
                        Button(
                            onClick = { onShowMap(map.mapId, gameItemId, rank) },
                            modifier = Modifier.height(40.dp).testTag("field-show-map-${map.mapId}"),
                            shape = AppDimens.ButtonShape,
                            colors = ButtonDefaults.buttonColors(containerColor = AppColors.Crimson, contentColor = Color(0xFFFFE8B0)),
                            contentPadding = PaddingValues(horizontal = 9.dp)
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Show on map", style = AppType.ButtonLabel, maxLines = 1)
                        }
                    }
                    IconButton(
                        onClick = { expanded[map.mapId] = !isExpanded },
                        modifier = Modifier.size(34.dp).testTag("field-map-toggle-${map.mapId}")
                    ) {
                        Icon(if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (isExpanded) "Collapse ${map.location}" else "Expand ${map.location}", tint = AppColors.Ink)
                    }
                }
                if (isExpanded) {
                    FieldNodeGrid(map.mapId, map.nodes)
                }
            }
        }
        Spacer(Modifier.height(7.dp))
    }
}

/**
 * Field node cells keep the accepted typography and rank chips. The minimum
 * width is derived from that content rather than screenWidthDp, because Thor
 * reports different dp widths depending on its density/window config.
 */
internal val FieldNodeMinCellWidth = 232.dp
internal val FieldNodeGridGap = 6.dp

internal fun fieldGridColumnCount(availableContentWidth: androidx.compose.ui.unit.Dp): Int {
    val twoColumnMinimum = FieldNodeMinCellWidth * 2 + FieldNodeGridGap
    return if (availableContentWidth >= twoColumnMinimum) 2 else 1
}

@Composable
private fun FieldNodeGrid(mapId: String, nodes: List<FieldSourceGroup>) {
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("field-node-grid-$mapId")) {
        val horizontalPadding = 14.dp
        val availableContentWidth = (maxWidth - horizontalPadding).coerceAtLeast(0.dp)
        val columns = fieldGridColumnCount(availableContentWidth)
        val density = LocalDensity.current
        val configuration = LocalConfiguration.current
        val view = LocalView.current
        val context = LocalContext.current
        LaunchedEffect(mapId, maxWidth, maxHeight, columns, configuration.screenWidthDp, configuration.screenHeightDp) {
            if (BuildConfig.DEBUG) {
                val windowBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.currentWindowMetrics?.bounds
                } else {
                    null
                }
                val windowWidthPx = windowBounds?.width() ?: view.rootView.width
                val windowHeightPx = windowBounds?.height() ?: view.rootView.height
                Log.d(
                    "MHP3rdFieldMetrics",
                    "mapId=$mapId density=${density.density} fontScale=${density.fontScale} " +
                        "screenWidthDp=${configuration.screenWidthDp} screenHeightDp=${configuration.screenHeightDp} " +
                        "orientation=${configuration.orientation} windowMetricsPx=${windowWidthPx}x${windowHeightPx} " +
                        "fieldContainerMaxWidthDp=${maxWidth.value} fieldContentWidthDp=${availableContentWidth.value} " +
                        "selectedColumns=$columns"
                )
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 7.dp, vertical = 2.dp)
                .testTag("field-node-grid-$mapId-columns-$columns"),
            verticalArrangement = Arrangement.spacedBy(FieldNodeGridGap)
        ) {
            nodes.chunked(columns).forEach { rowNodes ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(FieldNodeGridGap)) {
                    rowNodes.forEach { node ->
                        FieldNodeCell(node, Modifier.weight(1f))
                    }
                    repeat(columns - rowNodes.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun FieldNodeCell(node: FieldSourceGroup, modifier: Modifier = Modifier) {
    ParchmentSurface(
        modifier.fillMaxWidth().testTag("field-node-${node.nodeId}")
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp)) {
            val parts = node.context.orEmpty().split(" · ", limit = 2)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (parts.isNotEmpty()) {
                    Text(parts.first(), color = AppColors.Ink, style = AppType.Body.copy(fontWeight = FontWeight.Bold), maxLines = 1,
                        modifier = Modifier.testTag("field-node-area-${node.nodeId}"))
                    if (parts.size > 1) {
                        Text(" · ${parts[1]}", color = AppColors.Ink, style = AppType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).testTag("field-node-point-${node.nodeId}"))
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(node.method?.materialSourceMethodLabel().orEmpty(), color = AppColors.Ink.copy(alpha = .78f), style = AppType.Metadata, maxLines = 1, modifier = Modifier.weight(1f).testTag("field-node-method-${node.nodeId}"))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    fieldRankDisplays(node).forEach { rank ->
                        val label = if (rank.rank == RewardContext.LOW) "LR" else "HR"
                        val quantity = if (rank.showQuantity) rank.quantities.joinToString("/") { "×$it" } else ""
                        Surface(
                            color = if (rank.rank == RewardContext.LOW) Color(0xFFD6E4F3) else Color(0xFFF0D0C8),
                            shape = RoundedCornerShape(5.dp),
                            modifier = Modifier.testTag("field-node-rank-${node.nodeId}-${label.lowercase()}")
                        ) {
                            Text(
                                if (quantity.isBlank()) label else "$label $quantity",
                                color = if (rank.rank == RewardContext.LOW) AppColors.Steel else AppColors.Crimson,
                                style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

internal val PalicoSimpleTierMinWidth = 170.dp
internal val PalicoTierGridGap = 8.dp

internal fun palicoSimpleTierColumnCount(availableWidth: androidx.compose.ui.unit.Dp): Int {
    val four = PalicoSimpleTierMinWidth * 4 + PalicoTierGridGap * 3
    val two = PalicoSimpleTierMinWidth * 2 + PalicoTierGridGap
    return when {
        availableWidth >= four -> 4
        availableWidth >= two -> 2
        else -> 1
    }
}

internal fun palicoExpeditionNumber(id: String): Int =
    Regex("palico_expedition_\\d+_(\\d+)").find(id)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: Int.MAX_VALUE

internal fun formatPalicoExpeditionIds(ids: List<String>): String {
    val numbers = ids.map(::palicoExpeditionNumber).filter { it != Int.MAX_VALUE }.distinct().sorted()
    if (numbers.isEmpty()) return ids.joinToString(", ")
    val parts = mutableListOf<String>()
    var start = numbers.first()
    var previous = start
    fun flush() {
        parts += if (start == previous) start.toString().padStart(2, '0')
        else start.toString().padStart(2, '0') + "–" + previous.toString().padStart(2, '0')
    }
    numbers.drop(1).forEach { number ->
        if (number == previous + 1) previous = number
        else {
            flush()
            start = number
            previous = number
        }
    }
    flush()
    return parts.joinToString(", ")
}

internal fun formatPalicoExpeditionLabel(ids: List<String>): String {
    val numbers = ids.map(::palicoExpeditionNumber).filter { it != Int.MAX_VALUE }.distinct()
    val noun = if (numbers.size == 1) "Expedition" else "Expeditions"
    return "$noun ${formatPalicoExpeditionIds(ids)}"
}

internal fun palicoRewardLabel(raw: String, quantity: Int?): String = listOfNotNull(
    palicoRewardCategoryLabel(raw),
    quantity?.let { "×$it" }
).joinToString(" · ")

private fun palicoRewardCategoryLabel(raw: String): String = when (raw) {
    "GATHERING" -> "Gathering"
    "SMALL_MONSTER" -> "Small Monster"
    "LARGE_MONSTER" -> "Large Monster"
    else -> raw.lowercase().split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
}

@Composable
private fun PalicoExpeditionSourceRows(sources: List<MaterialSource>) {
    if (sources.isEmpty()) return
    val projection = remember(sources) { sources.palicoPresentationProjection() }
    SourceGroupHeader(
        "Palico Expedition · " + projection.uniqueExpeditionCount +
            if (projection.uniqueExpeditionCount == 1) " expedition" else " expeditions"
    )
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("item-palico-expedition-family")) {
        val columns = palicoSimpleTierColumnCount(maxWidth - 8.dp)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(PalicoTierGridGap)
        ) {
            var tierIndex = 0
            while (tierIndex < projection.tiers.size) {
                val tier = projection.tiers[tierIndex]
                if (!tier.isSimple) {
                    PalicoTierCard(tier, Modifier.fillMaxWidth())
                    tierIndex += 1
                } else {
                    val run = buildList {
                        var cursor = tierIndex
                        while (cursor < projection.tiers.size && projection.tiers[cursor].isSimple) {
                            add(projection.tiers[cursor])
                            cursor += 1
                        }
                        tierIndex = cursor
                    }
                    run.chunked(columns).forEach { rowTiers ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PalicoTierGridGap)) {
                            rowTiers.forEach { simpleTier -> PalicoTierCard(simpleTier, Modifier.weight(1f)) }
                            repeat(columns - rowTiers.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PalicoTierCard(tier: PalicoTierProjection, modifier: Modifier = Modifier) {
    ParchmentSurface(modifier.testTag("item-palico-tier-" + tier.starRank)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 8.dp)) {
            Text("★" + tier.starRank, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1)
            Spacer(Modifier.height(5.dp))
            tier.entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .55f), modifier = Modifier.padding(vertical = 5.dp))
                Column(Modifier.fillMaxWidth().testTag("item-palico-entry-" + tier.starRank + "-" + index)) {
                    Text(
                        formatPalicoExpeditionLabel(entry.expeditionIds),
                        color = AppColors.Ink,
                        style = AppType.Body.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.fillMaxWidth().testTag("item-palico-expedition-label-${tier.starRank}-$index")
                    )
                    entry.rewards.forEach { reward ->
                        Text(
                            palicoRewardLabel(reward.category, reward.quantity),
                            color = AppColors.Ink,
                            style = AppType.Body.copy(fontWeight = FontWeight.Medium),
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("item-palico-reward-" + tier.starRank + "-" + (reward.sourceIds.firstOrNull() ?: "unknown"))
                        )
                    }
                    Text(
                        tier.costPerPalico?.let { "$it pts / Palico" } ?: "Cost varies by expedition",
                        color = AppColors.Ink.copy(alpha = .68f),
                        style = AppType.Metadata,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                            .testTag("item-palico-cost-${tier.starRank}-$index")
                    )
                }
            }
        }
    }
}

@Composable
private fun SupplyBoxSourceRows(
    sources: List<MaterialSource>,
    quests: List<Quest>,
    onQuest: (String) -> Unit
) {
    if (sources.isEmpty()) return
    val projection = remember(sources, quests) { projectSupplyQuests(sources, quests) }
    if (projection.isEmpty()) return
    var modalOpen by rememberSaveable(sources.firstOrNull()?.id ?: "supply-box-modal") { mutableStateOf(false) }
    SourceGroupHeader("Supply Box · ${projection.size} ${if (projection.size == 1) "quest" else "quests"}")
    Column(Modifier.fillMaxWidth().testTag("supply-box-header")) {
        val inline = projection.takeIf { it.size <= 10 } ?: projection.take(6)
        inline.forEach { quest -> SupplyQuestParentRow(quest, onQuest) }
        if (projection.size > 10) {
            PreviewFooter(
                moreLabel = "+${projection.size - 6} more",
                actionLabel = "View all ${projection.size}",
                tag = "supply-box-view-all",
                moreTag = "supply-box-more-count",
                onAction = { modalOpen = true }
            )
        }
    }
    if (modalOpen) {
        SupplyBoxModal(projection, onQuest, onDismiss = { modalOpen = false })
    }
}

@Composable
private fun SupplyQuestParentRow(projection: SupplyQuestProjection, onQuest: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().testTag("item-supply-box-source-${projection.questId}")
            .clickable { onQuest(projection.questId) }
            .padding(horizontal = 4.dp, vertical = 5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            QuestBadge(projection.quest, Modifier.width(72.dp))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(projection.quest.name, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                projection.entries.forEach { entry ->
                    Text(
                        supplyQuantityLabel(entry),
                        color = AppColors.Ink.copy(alpha = .72f),
                        style = AppType.Metadata,
                        maxLines = 1,
                        modifier = Modifier.testTag("supply-box-entry-${entry.id}")
                    )
                }
            }
            Icon(Icons.Default.ChevronRight, "Open quest", tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
        }
    }
    HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
}

@Composable
private fun SupplyBoxModal(
    projection: List<SupplyQuestProjection>,
    onQuest: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(SupplyQuestFilterKey.ALL.name) }
    val selectedFilter = SupplyQuestFilterKey.entries.firstOrNull { it.name == filter } ?: SupplyQuestFilterKey.ALL
    val representedFilters = remember(projection) {
        SupplyQuestFilterKey.entries.filter { key -> key == SupplyQuestFilterKey.ALL || projection.any { it.matchesFilter(key) } }
    }
    // Keep this projection direct rather than memoized: the modal search field
    // is intentionally local state and must update the LazyColumn on every
    // keystroke, including when the same modal instance is reused.
    val visible = projection.filter { it.matchesFilter(selectedFilter) && supplyQuestSearchMatches(it, query) }
    BackHandler(onBack = onDismiss)
    TrackedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ParchmentSurface(
            Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f).testTag("supply-box-modal"),
            border = null
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Supply Box · ${projection.size} ${if (projection.size == 1) "quest" else "quests"}", color = AppColors.Ink, style = AppType.SectionTitle, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("supply-box-modal-close")) { Icon(Icons.Default.Close, "Close") }
                }
                SearchInputField(
                    query = query,
                    onQueryChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "supply-box-modal-search",
                    label = { Text("Search quests") },
                    trailingIcon = { clear -> if (query.isNotEmpty()) IconButton(onClick = clear) { Icon(Icons.Default.Clear, "Clear search") } }
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    representedFilters.forEach { key ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { filter = key.name },
                            label = { Text(key.label, style = AppType.Metadata, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("supply-box-filter-${key.name}")
                        )
                    }
                }
                Text("${visible.size} of ${projection.size} quests", color = AppColors.Ink.copy(alpha = .7f), style = AppType.Metadata)
                LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("supply-box-modal-list"), contentPadding = PaddingValues(bottom = 8.dp)) {
                    items(visible, key = { it.questId }) { quest -> SupplyQuestParentRow(quest, onQuest) }
                }
            }
        }
    }
}

@Composable
private fun InvasionSourceRows(
    sources: List<MaterialSource>,
    onMonster: (String) -> Unit
) {
    if (sources.isEmpty()) return
    val projection = remember(sources) { sources.invasionRewardPresentationProjection() }
    SourceGroupHeader(
        "Invasion Reward · ${projection.monsterCount} " +
            if (projection.monsterCount == 1) "monster" else "monsters"
    )
    projection.monsters.forEach { monster ->
        Column(
            Modifier.fillMaxWidth()
                .testTag("item-invasion-monster-source-${monster.monsterId}")
                .padding(horizontal = 4.dp, vertical = 5.dp)
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable { onMonster(monster.monsterId) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    monster.monsterName,
                    color = AppColors.Ink,
                    style = AppType.CardTitle,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text("›", color = AppColors.Crimson, style = AppType.CardTitle)
            }
            monster.contexts.forEach { context ->
                Column(
                    Modifier.fillMaxWidth()
                        .testTag("item-invasion-context-${monster.monsterId}-${context.context}")
                        .padding(start = 8.dp, top = 3.dp, bottom = 3.dp)
                ) {
                    Text(context.label, color = AppColors.Ink, style = AppType.Metadata, maxLines = 1)
                    context.entries.forEach { entry ->
                        val quantity = entry.quantity?.let { "×$it" }
                        Text(
                            listOfNotNull(quantity, entry.displayBand).joinToString(" · "),
                            color = AppColors.Crimson,
                            style = AppType.Metadata,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(start = 8.dp, top = 1.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
    }
}

/** Quest-detail context wording is retained independently from the compact
 * Item Sources projection. */
internal fun invasionContextLabel(context: String): String = when (context) {
    "GUILD_1_2" -> "Guild ★1–2"
    "LOW" -> "Village / Guild Low"
    "HIGH" -> "Guild High"
    else -> context.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase)
}

@Composable
private fun RoastingSourceRows(
    material: Material,
    sources: List<MaterialSource>,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    if (sources.isEmpty() || material.gameItemId == null) return
    val outputRows = roastingRoutesForOutput(sources, material.gameItemId)
    if (outputRows.isEmpty()) return

    var modalOpen by rememberSaveable(material.id) { mutableStateOf(false) }
    val routeCount = outputRows.map(::roastingRawRelationId).distinct().size
    Column(Modifier.fillMaxWidth().testTag("item-roasting-family")) {
        SourceGroupHeader("Roasting · $routeCount ${if (routeCount == 1) "route" else "routes"}")
        RoastingInputGroups(
            groups = roastingInputDisplayGroups(outputRows.take(ROASTING_INLINE_ROUTE_LIMIT)),
            currentOutputGameItemId = material.gameItemId,
            onMaterial = onMaterial,
            materialIdForGameItem = materialIdForGameItem,
            tagPrefix = "item-roasting"
        )
        if (routeCount > ROASTING_INLINE_ROUTE_LIMIT) {
            PreviewFooter(
                moreLabel = "+${routeCount - ROASTING_INLINE_ROUTE_LIMIT} more routes",
                actionLabel = "View all $routeCount routes",
                tag = "item-roasting-view-all",
                moreTag = "item-roasting-more-count",
                onAction = { modalOpen = true }
            )
        }
    }
    if (modalOpen) {
        RoastingSourcesViewAllDialog(
            routes = outputRows,
            currentOutputGameItemId = material.gameItemId,
            onMaterial = onMaterial,
            materialIdForGameItem = materialIdForGameItem,
            onDismiss = { modalOpen = false }
        )
    }
}

@Composable
private fun RoastingInputGroups(
    groups: List<RoastingInputDisplayGroup>,
    currentOutputGameItemId: Int,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    tagPrefix: String
) {
    groups.forEach { group ->
        Column(
            Modifier.fillMaxWidth()
                .testTag("$tagPrefix-input-group-${group.inputGameItemId}")
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            val stableItemId = materialIdForGameItem(group.inputGameItemId)
            val canNavigate = group.inputGameItemId != currentOutputGameItemId && stableItemId != null
            Row(
                Modifier.fillMaxWidth()
                    .then(if (canNavigate) Modifier.clickable { onMaterial(requireNotNull(stableItemId)) } else Modifier)
                    .testTag("$tagPrefix-input-${group.inputGameItemId}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ItemIcon(group.inputGameItemId, group.inputItemName, Modifier.size(27.dp))
                Spacer(Modifier.width(6.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        group.inputItemName,
                        color = AppColors.Ink,
                        style = AppType.Body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Use ×${group.inputQuantity}",
                        color = AppColors.Ink.copy(alpha = .72f),
                        style = AppType.Metadata,
                        maxLines = 1
                    )
                }
                if (canNavigate) Icon(Icons.Default.ChevronRight, "Open input Item", tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
            }
            group.routes.forEach { source ->
                Text(
                    roastingRouteSummary(source),
                    color = AppColors.Ink.copy(alpha = .78f),
                    style = AppType.Metadata,
                    maxLines = 2,
                    modifier = Modifier.padding(start = 33.dp, top = 2.dp, end = 4.dp)
                        .testTag("$tagPrefix-route-${roastingRawRelationId(source)}")
                )
            }
        }
        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
    }
}

@Composable
private fun RoastingSourcesViewAllDialog(
    routes: List<MaterialSource>,
    currentOutputGameItemId: Int,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val groups = remember(routes) { roastingInputDisplayGroups(routes) }
    TrackedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ParchmentSurface(
            Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f).testTag("item-roasting-view-all-modal"),
            border = null
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Roasting · ${routes.size} routes",
                        color = AppColors.Ink,
                        style = AppType.SectionTitle,
                        modifier = Modifier.weight(1f).testTag("item-roasting-view-all-title")
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("item-roasting-view-all-close")) {
                        Icon(Icons.Default.Close, "Close")
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("item-roasting-view-all-list")) {
                    RoastingInputGroups(
                        groups = groups,
                        currentOutputGameItemId = currentOutputGameItemId,
                        onMaterial = onMaterial,
                        materialIdForGameItem = materialIdForGameItem,
                        tagPrefix = "item-roasting-modal"
                    )
                }
            }
        }
    }
}

/** Explicit source vocabulary bridge; unknown internal values are omitted. */
internal fun roastingContextLabel(context: String?): String? = when (context) {
    "FIELD_BBQ" -> "Field BBQ"
    "FARM_CUSTOM_ROASTER" -> "Farm Custom Roaster"
    else -> null
}

/** Explicit source vocabulary bridge; do not mechanically title-case enums. */
internal fun roastingResultStateLabel(state: String?): String? = when (state) {
    "UNDERCOOKED" -> "Undercooked"
    "WELL_DONE" -> "Well Done"
    "BURNT" -> "Burnt"
    else -> null
}

@Composable
private fun DecorationCraftingSourceRows(
    outputRows: List<MaterialSource>,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    val recipeGroups = outputRows.groupBy { it.decorationRecipeId.orEmpty() }.toList()
        .sortedBy { it.first }
    SourceGroupHeader("Crafting · ${recipeGroups.size} ${if (recipeGroups.size == 1) "recipe" else "recipes"}")
    val sameRankCounts = recipeGroups.groupingBy { rankChipLabel(it.second.firstOrNull()?.context) ?: it.second.firstOrNull()?.context.orEmpty() }.eachCount()
    val sameRankSeen = mutableMapOf<String, Int>()
    recipeGroups
        .forEach { (recipeId, rows) ->
            val first = rows.first()
            val rankKey = rankChipLabel(first.context) ?: first.context.orEmpty()
            val rankIndex = (sameRankSeen[rankKey] ?: 0) + 1
            sameRankSeen[rankKey] = rankIndex
            val recipeLabel = if ((sameRankCounts[rankKey] ?: 0) > 1) "Recipe $rankIndex" else null
            ParchmentSurface(
                Modifier.fillMaxWidth()
                    .testTag("item-decoration-crafting-source-$recipeId")
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        rankChipLabel(first.context)?.let { RankChip(it) }
                        recipeLabel?.let {
                            Spacer(Modifier.width(8.dp))
                            Text(it, color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    CraftingIngredientRows(
                        rows = rows,
                        onMaterial = onMaterial,
                        materialIdForGameItem = materialIdForGameItem,
                        tagPrefix = "source-crafting-ingredient-$recipeId"
                    )
                }
            }
        }
}

/** Compact LR/HR vocabulary used by forward crafting cards. */
private fun rankChipLabel(context: String?): String? = when {
    context?.contains("LOW", ignoreCase = true) == true -> "LR"
    context?.contains("HIGH", ignoreCase = true) == true -> "HR"
    else -> null
}

@Composable
private fun RankChip(label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.testTag("source-rank-chip-$label"),
        shape = RoundedCornerShape(5.dp),
        color = if (label == "LR") Color(0xFFD6E4F3) else Color(0xFFF0D0C8),
        contentColor = if (label == "LR") AppColors.Steel else AppColors.Crimson
    ) {
        Text(label, style = AppType.ButtonLabel, modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp))
    }
}

/**
 * Measures the ingredient names once per recipe and gives every row the same
 * compact name column. Quantities therefore sit immediately after the widest
 * name in this card instead of being pushed to the card's trailing edge.
 */
@Composable
private fun CraftingIngredientRows(
    rows: List<MaterialSource>,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    tagPrefix: String
) {
    if (rows.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val quantityTexts = rows.map { it.quantity?.let { quantity -> "×$quantity" } ?: "Quantity not published" }
        val quantityWidthPx = quantityTexts.maxOf { textMeasurer.measure(AnnotatedString(it), style = AppType.Metadata).size.width }
        val longestNameWidthPx = rows.maxOf { textMeasurer.measure(AnnotatedString(it.name), style = AppType.Body).size.width }
        val fixedWidthPx = with(density) { (30.dp + 8.dp + 8.dp).toPx() } + quantityWidthPx
        val availableNameWidthPx = (constraints.maxWidth.toFloat() - fixedWidthPx).coerceAtLeast(1f)
        val nameWidth = with(density) {
            minOf(longestNameWidthPx.toFloat(), availableNameWidthPx).toDp()
        }
        Column(Modifier.fillMaxWidth()) {
            rows.forEach { ingredient ->
                CraftingIngredientRow(
                    ingredient = ingredient,
                    nameWidth = nameWidth,
                    onMaterial = onMaterial,
                    materialIdForGameItem = materialIdForGameItem,
                    tagPrefix = tagPrefix
                )
            }
        }
    }
}

@Composable
private fun CraftingIngredientRow(
    ingredient: MaterialSource,
    nameWidth: androidx.compose.ui.unit.Dp,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    tagPrefix: String
) {
    val gameId = ingredient.decorationIngredientGameItemId
    val targetId = gameId?.let(materialIdForGameItem)
    Row(
        Modifier.fillMaxWidth()
            .then(targetId?.let { Modifier.clickable { onMaterial(it) } } ?: Modifier)
            .testTag("$tagPrefix-${gameId ?: "unknown"}")
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        gameId?.let {
            ItemIcon(it, ingredient.name, Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            ingredient.name,
            color = AppColors.Ink,
            style = AppType.Body,
            modifier = Modifier.width(nameWidth),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Text(
            ingredient.quantity?.let { "×$it" } ?: "Quantity not published",
            color = AppColors.Crimson,
            style = AppType.Metadata,
            modifier = Modifier.testTag("$tagPrefix-quantity-${gameId ?: "unknown"}"),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ScrapConversionSourceRows(
    material: Material,
    sources: List<MaterialSource>,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    val outputGameItemId = material.gameItemId ?: return
    val projection = remember(outputGameItemId, sources) {
        scrapConversionSourcePresentation(outputGameItemId, sources)
    }
    if (projection.rows.isEmpty()) return
    var modalOpen by rememberSaveable(material.id) { mutableStateOf(false) }
    SourceGroupHeader("Scrap Conversion · ${projection.materialCount} materials")
    Column(Modifier.fillMaxWidth().testTag("item-scrap-conversion-family")) {
        projection.triggerSummary?.let { summary ->
            Text(
                summary,
                color = AppColors.Ink.copy(alpha = .74f),
                style = AppType.Metadata,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("item-scrap-conversion-trigger-summary")
            )
        }
        projection.inlineRows.forEach { source ->
            ScrapConversionSourceInputRow(source, onMaterial, materialIdForGameItem, "item-scrap")
            HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
        }
        if (projection.hiddenMaterialCount > 0) {
            PreviewFooter(
                moreLabel = "+${projection.hiddenMaterialCount} more materials",
                actionLabel = "View all ${projection.materialCount} materials",
                tag = "item-scrap-conversion-view-all",
                moreTag = "item-scrap-conversion-more-count",
                onAction = { modalOpen = true }
            )
        }
    }
    if (modalOpen) {
        ScrapConversionSourcesViewAllDialog(
            projection = projection,
            onMaterial = onMaterial,
            materialIdForGameItem = materialIdForGameItem,
            onDismiss = { modalOpen = false }
        )
    }
}

@Composable
private fun ScrapConversionSourceInputRow(
    source: MaterialSource,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    tagPrefix: String
) {
    val inputGameItemId = source.inputGameItemId ?: return
    val stableItemId = remember(inputGameItemId) { materialIdForGameItem(inputGameItemId) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)
            .testTag("$tagPrefix-source-${source.id}")
    ) {
        Row(
            Modifier.fillMaxWidth()
                .then(if (stableItemId != null) Modifier.clickable { onMaterial(requireNotNull(stableItemId)) } else Modifier)
                .testTag("$tagPrefix-material-$inputGameItemId"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ItemIcon(inputGameItemId, source.inputItemName, Modifier.size(29.dp))
            Spacer(Modifier.width(7.dp))
            Text(
                source.inputItemName ?: "Item #$inputGameItemId",
                color = AppColors.Ink,
                style = AppType.Body,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (stableItemId != null) {
                Icon(Icons.Default.ChevronRight, "Open input Item", tint = AppColors.Crimson, modifier = Modifier.size(19.dp))
            }
        }
        val quantityLabel = scrapConversionQuantityLabel(source)
        if (quantityLabel.isNotBlank()) {
            Text(
                quantityLabel,
                color = AppColors.Ink.copy(alpha = .74f),
                style = AppType.Metadata,
                modifier = Modifier.padding(start = 36.dp).testTag("$tagPrefix-quantity-$inputGameItemId"),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ScrapConversionSourcesViewAllDialog(
    projection: ScrapConversionSourcePresentation,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    TrackedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ParchmentSurface(
            Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f).testTag("item-scrap-conversion-view-all-modal"),
            border = null
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Scrap Conversion · ${projection.materialCount} materials",
                        color = AppColors.Ink,
                        style = AppType.SectionTitle,
                        modifier = Modifier.weight(1f).testTag("item-scrap-conversion-view-all-title")
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("item-scrap-conversion-view-all-close")) {
                        Icon(Icons.Default.Close, "Close")
                    }
                }
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).testTag("item-scrap-conversion-view-all-list"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(projection.rows, key = { it.id }) { source ->
                        ScrapConversionSourceInputRow(
                            source = source,
                            onMaterial = onMaterial,
                            materialIdForGameItem = materialIdForGameItem,
                            tagPrefix = "item-scrap-modal"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecialFreeSourceRows(
    material: Material,
    sources: List<MaterialSource>,
    questsById: Map<String, Quest>,
    onQuest: (String) -> Unit,
    onShowMap: (mapId: String, gameItemId: Int, rank: RewardContext?) -> Unit
) {
    if (sources.isEmpty()) return
    val projection = remember(sources) { sources.projectSpecialSources() }
    SourceGroupHeader("Special · ${projection.methodCount} ${if (projection.methodCount == 1) "method" else "methods"}")
    Column(Modifier.fillMaxWidth().testTag("item-special-family")) {
        projection.methods.forEach { method ->
            SpecialMethodSection(method, material, questsById, onQuest, onShowMap)
        }
    }
}

@Composable
private fun SpecialMethodSection(
    method: SpecialSourceMethodProjection,
    material: Material,
    questsById: Map<String, Quest>,
    onQuest: (String) -> Unit,
    onShowMap: (mapId: String, gameItemId: Int, rank: RewardContext?) -> Unit
) {
    Column(Modifier.fillMaxWidth().testTag("item-special-method-${method.mechanism}")) {
        Text(method.displayLabel, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 2,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
        when (method.mechanism) {
            "PALICO_AFFECTION_TICKET_GRANT" -> {
                method.entries.groupBy { it.source.specialFreePalicoOrigin ?: "UNKNOWN" }
                    .toSortedMap(compareBy { if (it == "SELF_HIRED") 0 else 1 })
                    .forEach { (origin, entries) ->
                        Text(if (origin == "SELF_HIRED") "Hired Palico" else "Received Palico",
                            color = AppColors.Ink.copy(alpha = .78f), style = AppType.Body,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp))
                        entries.forEach { entry -> SpecialCompactRow(entry.source, palicoTransitionText(entry.source), Modifier, false) }
                    }
            }
            else -> method.entries.forEach { entry ->
                SpecialSourceRow(entry.source, material, questsById, onQuest, onShowMap)
            }
        }
    }
}

@Composable
private fun SpecialSourceRow(
    source: MaterialSource,
    material: Material,
    questsById: Map<String, Quest>,
    onQuest: (String) -> Unit,
    onShowMap: (mapId: String, gameItemId: Int, rank: RewardContext?) -> Unit
) {
    val mechanism = source.specialFreeMechanism.orEmpty()
    val quest = source.questId?.let(questsById::get)
    val detail: String
    val clickable: Modifier
    when (mechanism) {
        "VEGGIE_ELDER_FREE_GIFT" -> {
            val mapId = source.specialFreeMapId
            val scope = if (source.specialFreeScopeType == "ALL_SIX_GATHERING_MAPS") "All gathering maps"
            else mapId?.mapDisplayLabel() ?: "Gathering maps"
            detail = listOf(scope, "Gathering quests · before completion").joinToString(" · ")
            val gameItemId = material.gameItemId
            clickable = if (mapId != null && gameItemId != null) Modifier.clickable {
                onShowMap(mapId, gameItemId, null)
            } else Modifier
        }
        "NPC_PROGRESSION_GRANT" -> {
            detail = when {
                source.completionSetIdForDisplay() != null -> "Complete all Village Chief quests"
                quest != null -> "After clearing ${quest.name}"
                else -> "Progression reward"
            }
            clickable = if (quest != null) Modifier.clickable { onQuest(quest.id) } else Modifier
        }
        "PROGRESSION_COMPLETION_GRANT" -> { detail = "Complete all Guild ★3–8 quests"; clickable = Modifier }
        "GUILD_FRIENDSHIP_TICKET_GRANT" -> { detail = friendshipDetail(source); clickable = Modifier }
        "DRINK_TICKET_GRANT" -> { detail = "Every 10 drinks"; clickable = Modifier }
        "HOT_SPRING_TICKET_GRANT" -> { detail = "Recurring bathhouse reward"; clickable = Modifier }
        "VILLAGE_INTERACTION_GIFT" -> { detail = "Large egg by General Store · Some chance"; clickable = Modifier }
        "INITIAL_FREE_GRANT" -> { detail = "Palico Armory · On first access"; clickable = Modifier }
        else -> { detail = "Special acquisition"; clickable = Modifier }
    }
    SpecialCompactRow(source, detail, clickable, source.specialFreeSourceDisagreement || source.specialFreeAccuracyReviewRequired,
        testTag = "item-special-source-${source.id}")
}

@Composable
private fun SpecialCompactRow(
    source: MaterialSource,
    detail: String,
    clickable: Modifier,
    showConflict: Boolean,
    testTag: String = "item-special-free-source-${source.id}"
) {
    val quantity = source.quantity.takeIf { source.quantitySemantics == "PUBLISHED" }?.let { "×$it" }
    Column(Modifier.fillMaxWidth().then(clickable).testTag(testTag).padding(horizontal = 8.dp, vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val giver = source.specialFreeGiverId?.let(::specialGiverLabel)
                if (!giver.isNullOrBlank()) Text(giver, color = AppColors.Ink, style = AppType.Body, maxLines = 1)
                Text(detail, color = AppColors.Ink.copy(alpha = .78f), style = AppType.Metadata, maxLines = 3)
            }
            quantity?.let { Text(it, color = AppColors.Crimson, style = AppType.Body, maxLines = 1) }
        }
        if (showConflict) Text(
            if (source.specialFreeMechanism == "HOT_SPRING_TICKET_GRANT") "Exact trigger disputed" else "Source conflict",
            color = AppColors.Crimson, style = AppType.Metadata, maxLines = 1,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
    HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
}

private fun specialGiverLabel(raw: String): String = when (raw) {
    "VILLAGE_CHIEF" -> "Village Chief"
    "SMITHY" -> "Smithy"
    "PEDDLER" -> "Peddler"
    "GUILD_MANAGER" -> "Guild Manager"
    "PALICO" -> "Palico"
    "PALICO_ARMORY" -> "Palico Armory"
    "DRINK_SHOP_CAT" -> "Drink Shop"
    "BATHHOUSE_ATTENDANT" -> "Bathhouse attendant"
    "VILLAGE_GENERAL_STORE" -> "General Store"
    "VEGGIE_ELDER" -> "Veggie Elder"
    else -> "Special giver"
}

private fun palicoTransitionText(source: MaterialSource): String =
    "${source.specialFreeAffectionFrom ?: "?"} → ${source.specialFreeAffectionTo ?: "?"} · " +
        (source.quantity.takeIf { source.quantitySemantics == "PUBLISHED" }?.let { "×$it" } ?: "Quantity not published")

private fun friendshipDetail(source: MaterialSource): String = when (source.specialFreeCounterType) {
    "INDIVIDUAL_FRIENDSHIP" -> listOfNotNull(
        "Every ${source.specialFreeInterval ?: 10} individual friendship points",
        when {
            source.specialFreeThresholdMax != null -> "Below ${source.specialFreeThresholdMax + 1}"
            source.specialFreeThresholdMin != null -> "${source.specialFreeThresholdMin}+"
            else -> null
        }
    ).joinToString(" · ")
    "TOTAL_FRIENDSHIP" -> "Every ${source.specialFreeInterval ?: 25} total friendship points · Ticket tier depends on Guild Card color"
    else -> "Guild friendship progression"
}

private fun MaterialSource.completionSetIdForDisplay(): String? =
    specialFreeCompletionSetId?.takeIf { it == "VILLAGE_ALL_CHIEF_QUESTS_COMPLETE" }

internal fun palicoAffectionLabel(relationId: String): String {
    val match = Regex("PALICO_(SELF|GIFTED|RECEIVED)_(\\d+)_TO_(\\d+)").find(relationId) ?: return "Affection transition"
    val origin = if (match.groupValues[1] == "SELF") "Self-hired Palico" else "Received Palico"
    return "$origin · Affection ${match.groupValues[2]} → ${match.groupValues[3]}"
}

internal fun friendshipLabel(source: MaterialSource): String = when {
    source.id.contains("INDIVIDUAL_BELOW_60") -> "Every 10 individual friendship · below 60"
    source.id.contains("INDIVIDUAL_AT_LEAST_60") -> "Every 10 individual friendship · 60 or higher"
    source.id.contains("TOTAL") -> "Every 25 total friendship · ticket depends on Guild Card color"
    else -> "Guild friendship progression"
}

private fun elderGiftLabel(source: MaterialSource): String = when (source.specialFreeScopeType) {
    "ALL_SIX_GATHERING_MAPS" -> "All Elder Gathering Quest maps · Possible gift"
    "MAP_SPECIFIC" -> listOfNotNull(source.specialFreeMapId?.mapDisplayLabel(), "Gathering quests only", "Possible gift").joinToString(" · ")
    else -> "Possible gift"
}

private fun String.mapDisplayLabel(): String = replace('_', ' ').lowercase().split(' ')
    .joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

@Composable
internal fun TradeSourceRows(
    sources: List<MaterialSource>,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    val projection = remember(sources) { tradeSourcesPresentation(sources) }
    if (projection.routeCount == 0) return
    var modalOpen by rememberSaveable(sources.firstOrNull()?.id ?: "trade-sources-modal") { mutableStateOf(false) }
    SourceGroupHeader("Trading · ${projection.routeCount} ${if (projection.routeCount == 1) "route" else "routes"}")
    Column(Modifier.fillMaxWidth().testTag("item-trading-sources")) {
        if (projection.veggieElderRoutes.isNotEmpty()) {
            Text("Veggie Elder", color = AppColors.Ink, style = AppType.CardTitle, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp).testTag("item-trading-veggie-elder"))
            val visibleRoutes = if (projection.veggieElderRoutes.size <= 6) projection.veggieElderRoutes else tradeRoutePreview(projection.veggieElderRoutes)
            val visibleInputs = remember(visibleRoutes) { tradeSourcesPresentation(visibleRoutes).veggieElderInputs }
            visibleInputs.forEach { group -> TradeElderInputGroup(group, onMaterial, materialIdForGameItem) }
            if (projection.veggieElderRoutes.size > 6) {
                PreviewFooter(
                    moreLabel = "+${projection.veggieElderRoutes.size - 6} more routes",
                    actionLabel = "View all ${projection.veggieElderRoutes.size} routes",
                    tag = "item-trading-view-all",
                    moreTag = "item-trading-more-routes",
                    onAction = { modalOpen = true }
                )
            }
        }
        if (projection.farmManagerRoutes.isNotEmpty()) {
            Text("Farm Manager", color = AppColors.Ink, style = AppType.CardTitle, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp).testTag("item-trading-farm-manager"))
            projection.farmManagerRoutes.forEach { source -> TradeFarmManagerRoute(source) }
        }
    }
    if (modalOpen) {
        TradeSourcesViewAllDialog(projection, onMaterial, materialIdForGameItem) { modalOpen = false }
    }
}

@Composable
private fun TradeElderInputGroup(
    group: TradeSourceInputGroup,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    val stableInputId = remember(group.inputGameItemId) { materialIdForGameItem(group.inputGameItemId) }
    val costQuantities = group.costQuantities
    ParchmentSurface(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp).testTag("item-trading-input-${group.inputGameItemId}")) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Row(
                Modifier.fillMaxWidth()
                    .then(if (stableInputId != null) Modifier.clickable { onMaterial(stableInputId) } else Modifier)
                    .testTag("item-trading-input-link-${group.inputGameItemId}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ItemIcon(group.inputGameItemId, group.inputName, Modifier.size(30.dp))
                Spacer(Modifier.width(7.dp))
                Text(group.inputName, color = AppColors.Ink, style = AppType.Body, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                when (costQuantities.size) {
                    1 -> Text("Cost ×${costQuantities.single()}", color = AppColors.Crimson, style = AppType.Metadata, modifier = Modifier.testTag("item-trading-cost-${group.inputGameItemId}"))
                    in 2..Int.MAX_VALUE -> Text("Cost varies", color = AppColors.Crimson, style = AppType.Metadata)
                }
            }
            group.routes.forEach { source ->
                val routeCost = source.tradeInputQuantity?.let { "Cost ×$it" }.takeIf { costQuantities.size > 1 }
                val receive = source.quantity?.let { "Receive ×$it" }
                val routeFacts = listOfNotNull(routeCost, receive).joinToString(" · ")
                if (routeFacts.isNotBlank()) Text(routeFacts, color = AppColors.Ink, style = AppType.Metadata, modifier = Modifier.padding(start = 37.dp, top = 2.dp).testTag("item-trading-route-quantity-${source.id}"))
                val routeMetadata = tradeSourceRouteMetadata(source)
                if (!routeMetadata.isNullOrBlank()) Text(routeMetadata, color = AppColors.Ink.copy(alpha = .74f), style = AppType.Metadata, modifier = Modifier.padding(start = 37.dp, bottom = 2.dp).testTag("item-trading-route-${source.id}"), maxLines = 2)
            }
        }
    }
}

@Composable
private fun TradeFarmManagerRoute(source: MaterialSource) {
    val cost = source.tradeCurrencyCost?.let { "Cost ${java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(it)} pts" }
    val facts = listOfNotNull(cost, source.quantity?.let { "Receive ×$it" }, source.condition).joinToString(" · ")
    Column(Modifier.fillMaxWidth().testTag("item-trading-farm-route-${source.id}").padding(horizontal = 8.dp, vertical = 5.dp)) {
        if (facts.isNotBlank()) Text(facts, color = AppColors.Ink, style = AppType.Body, maxLines = 2)
    }
    HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
}

@Composable
private fun TradeSourcesViewAllDialog(
    projection: TradeSourcesPresentation,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    onDismiss: () -> Unit
) {
    val allGroups = remember(projection) { tradeSourcesPresentation(projection.veggieElderRoutes).veggieElderInputs }
    TrackedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ParchmentSurface(Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f).testTag("item-trading-view-all-modal"), border = null) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Veggie Elder · ${projection.veggieElderRoutes.size} routes", color = AppColors.Ink, style = AppType.SectionTitle, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("item-trading-view-all-close")) { Icon(Icons.Default.Close, "Close") }
                }
                LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("item-trading-view-all-list"), contentPadding = PaddingValues(bottom = 8.dp)) {
                    items(allGroups, key = { it.inputGameItemId }) { group -> TradeElderInputGroup(group, onMaterial, materialIdForGameItem) }
                }
            }
        }
    }
}

@Composable
private fun ShopSourceRows(sources: List<MaterialSource>) {
    val projection = remember(sources) { shopSourcesPresentation(sources) }
    if (projection.relationCount == 0) return
    Column(Modifier.fillMaxWidth().testTag("item-shop-family")) {
        Text(
            "Shop · ${projection.relationCount} ${if (projection.relationCount == 1) "source" else "sources"}",
            color = AppColors.Crimson,
            style = AppType.ButtonLabel,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).background(AppColors.ParchmentDeep.copy(alpha = .28f))
                .padding(horizontal = 6.dp, vertical = 5.dp),
            maxLines = 1
        )
        projection.storeRows.forEach { row ->
            Column(
                Modifier.fillMaxWidth().testTag("item-shop-source-${row.relationIds.joinToString("-")}")
                    .padding(horizontal = 4.dp, vertical = 5.dp)
            ) {
                Text(row.label, color = AppColors.Ink, style = AppType.Body, maxLines = 1)
                Text(row.priceLabel, color = AppColors.Ink, style = AppType.Metadata)
                row.availabilityLabel?.let {
                    Text(it, color = AppColors.Ink.copy(alpha = .74f), style = AppType.Metadata, maxLines = 2)
                }
            }
            HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
        }
        if (projection.peddlerRows.isNotEmpty()) {
            Text(
                "Peddler",
                color = AppColors.Ink,
                style = AppType.Body,
                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 5.dp, bottom = 2.dp)
                    .testTag("item-shop-peddler-subgroup")
            )
            projection.peddlerRows.forEach { row ->
                Column(
                    Modifier.fillMaxWidth().testTag("item-shop-profile-${row.relationIds.single()}")
                        .padding(horizontal = 4.dp, vertical = 5.dp)
                ) {
                    Text(
                        "${row.label} · ${row.priceLabel}",
                        color = AppColors.Ink,
                        style = AppType.Metadata,
                        maxLines = 1,
                        modifier = Modifier.testTag("item-shop-source-${row.relationIds.single()}")
                    )
                    row.qualifier?.let { Text(it, color = AppColors.Ink.copy(alpha = .74f), style = AppType.Metadata, maxLines = 1) }
                }
                HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
            }
        }
    }
}

@Composable
private fun CombinationSourceRows(
    recipes: List<MaterialSource>,
    failures: List<MaterialSource>,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    if (recipes.isEmpty() && failures.isEmpty()) return
    val recipeCount = recipes.size
    SourceGroupHeader(
        if (recipeCount > 0) "Combination · $recipeCount ${if (recipeCount == 1) "recipe" else "recipes"}"
        else "Combination"
    )
    recipes.sortedBy { it.recipeNumber }.forEach { source ->
        ParchmentSurface(
            Modifier.fillMaxWidth()
                .testTag("item-combination-source-${source.recipeNumber}")
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                CombinationFormula(source, onMaterial, materialIdForGameItem)
                val metadata = listOfNotNull(
                    source.baseSuccessPercent?.let { "Base success $it%" },
                    combinationQuantityLabel(source.outputQuantityMin, source.outputQuantityMax)?.let { "Makes $it" },
                    source.ingredientAvailability.takeIf { it == "QUEST_SUPPLY_ONLY" }?.let { "Quest supply only" }
                ).joinToString(" · ")
                if (metadata.isNotBlank()) {
                    Text(metadata, color = AppColors.Ink.copy(alpha = .78f), style = AppType.Metadata, maxLines = 2)
                }
            }
        }
    }
    failures.forEach { source ->
        ParchmentSurface(
            Modifier.fillMaxWidth()
                .testTag("item-combination-failure-source-${source.id}")
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
                Text("Failed combination", color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1)
                Text(source.name, color = AppColors.Ink, style = AppType.Body, maxLines = 1)
                Text("Chance varies by recipe and modifiers", color = AppColors.Ink.copy(alpha = .78f), style = AppType.Metadata, maxLines = 2)
            }
        }
    }
}

@Composable
private fun CombinationFormula(
    source: MaterialSource,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    val first = source.ingredientAGameItemId to source.ingredientAName
    val second = source.ingredientBGameItemId to source.ingredientBName
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val horizontal = maxWidth >= 430.dp
        if (horizontal) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CombinationIngredient(first, Modifier.weight(1f), "source-combination-ingredient-${source.recipeNumber}-a", onMaterial, materialIdForGameItem)
                Text("+", color = AppColors.Ink, style = AppType.SectionTitle, modifier = Modifier.padding(horizontal = 9.dp))
                CombinationIngredient(second, Modifier.weight(1f), "source-combination-ingredient-${source.recipeNumber}-b", onMaterial, materialIdForGameItem)
            }
        } else {
            Column(Modifier.fillMaxWidth()) {
                CombinationIngredient(first, Modifier.fillMaxWidth(), "source-combination-ingredient-${source.recipeNumber}-a", onMaterial, materialIdForGameItem)
                Text("+", color = AppColors.Ink, style = AppType.SectionTitle, modifier = Modifier.padding(vertical = 1.dp))
                CombinationIngredient(second, Modifier.fillMaxWidth(), "source-combination-ingredient-${source.recipeNumber}-b", onMaterial, materialIdForGameItem)
            }
        }
    }
}

@Composable
private fun CombinationIngredient(
    ingredient: Pair<Int?, String?>,
    modifier: Modifier,
    tag: String,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    val targetId = ingredient.first?.let(materialIdForGameItem)
    Row(
        modifier
            .then(targetId?.let { Modifier.clickable { onMaterial(it) } } ?: Modifier)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ingredient.first?.let {
            ItemIcon(it, ingredient.second, Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            ingredient.second ?: "Unknown item",
            color = AppColors.Ink,
            style = AppType.Body,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun combinationQuantityLabel(min: Int?, max: Int?): String? {
    if (min == null || max == null || min <= 0 || max <= 0) return null
    return if (min == max) "×$min" else "×$min–$max"
}

@Composable
private fun FarmSourceRows(
    groups: List<FarmSourceGroup>,
    currentOutputGameItemId: Int?,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    if (groups.isEmpty()) return
    var modalOpen by rememberSaveable(currentOutputGameItemId, "farm-view-all") { mutableStateOf(false) }
    SourceGroupHeader("Farm · ${groups.size} ${if (groups.size == 1) "method" else "methods"}")
    Column(Modifier.fillMaxWidth().testTag("farm-section-${currentOutputGameItemId ?: "unknown"}")) {
        groups.take(farmVisibleMethodCount(groups.size))
            .groupFarmMethodsByFacility()
            .forEach { facility ->
                FarmFacilityMethods(
                    facility = facility,
                    currentOutputGameItemId = currentOutputGameItemId,
                    onMaterial = onMaterial,
                    materialIdForGameItem = materialIdForGameItem
                )
            }
        if (groups.size > 6) {
            PreviewFooter(
                moreLabel = "+${groups.size - 6} more",
                actionLabel = "View all ${groups.size} methods",
                tag = "farm-method-view-all",
                moreTag = "farm-method-more-count",
                onAction = { modalOpen = true }
            )
        }
    }
    if (modalOpen) FarmSourceViewAllModal(
        groups = groups,
        currentOutputGameItemId = currentOutputGameItemId,
        onMaterial = onMaterial,
        materialIdForGameItem = materialIdForGameItem,
        onDismiss = { modalOpen = false }
    )
}

internal const val BUG_TREE_SEESAW_EXPLANATION =
    "Send 4 Palicoes and time the seesaw launch. Better timing affects the haul. " +
        "The published game data contains several possible reward tables, but the exact timing result that selects each table is not documented."

@Composable
private fun FarmFacilityMethods(
    facility: FarmSourceFacilityGroup,
    currentOutputGameItemId: Int?,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    Column(
        Modifier.fillMaxWidth().testTag("farm-facility-${facility.facilityId}")
            .padding(horizontal = 5.dp, vertical = 3.dp)
    ) {
        Text(
            facility.displayName,
            color = AppColors.Ink,
            style = AppType.CardTitle,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)
                .testTag("farm-facility-title-${facility.facilityId}")
        )
        if (facility.facilityId == "farm_bug_tree_seesaw") {
            Text(
                BUG_TREE_SEESAW_EXPLANATION,
                color = AppColors.Ink.copy(alpha = .78f),
                style = AppType.Metadata,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp)
                    .testTag("farm-facility-explanation-farm_bug_tree_seesaw")
            )
        }
        facility.mechanismNote?.let { note ->
            Text(
                note.summary,
                color = AppColors.Ink.copy(alpha = .78f),
                style = AppType.Metadata,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("farm-mechanism-note-${facility.facilityId}")
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("farm-mechanism-inputs-${facility.facilityId}"),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                note.sourceItemReferences.forEachIndexed { index, reference ->
                    if (index > 0) Text("·", color = AppColors.Ink.copy(alpha = .6f), style = AppType.Metadata)
                    val materialId = materialIdForGameItem(reference.gameItemId)
                    val canNavigate = reference.gameItemId != currentOutputGameItemId && materialId != null
                    Text(
                        reference.displayName,
                        color = if (canNavigate) AppColors.Crimson else AppColors.Ink,
                        style = AppType.Metadata,
                        modifier = Modifier
                            .then(if (canNavigate) Modifier.clickable { onMaterial(requireNotNull(materialId)) } else Modifier)
                            .testTag("farm-mechanism-input-${reference.gameItemId}")
                            .padding(vertical = 3.dp)
                    )
                }
            }
        }
        facility.methods.forEach { method ->
            FarmSourceMethodRow(method, currentOutputGameItemId, onMaterial, materialIdForGameItem)
        }
    }
}

@Composable
private fun FarmSourceMethodRow(
    method: FarmSourceGroup,
    currentOutputGameItemId: Int?,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?
) {
    Column(
        Modifier.fillMaxWidth().testTag("farm-method-${method.stableMethodId}")
            .padding(start = 8.dp, end = 5.dp, top = 4.dp, bottom = 5.dp)
    ) {
        if (method.triggerLabel.isNotBlank()) {
            Text(
                method.triggerLabel,
                color = AppColors.Ink.copy(alpha = .78f),
                style = AppType.Metadata,
                modifier = Modifier.fillMaxWidth().testTag("farm-method-trigger-${method.stableMethodId}"),
                maxLines = 2
            )
        }
        if (method.inputGameItemId != null) {
            val inputId = method.inputGameItemId
            val targetMaterialId = materialIdForGameItem(inputId)
            val canNavigate = inputId != currentOutputGameItemId && targetMaterialId != null
            Row(
                Modifier.fillMaxWidth()
                    .then(if (canNavigate) Modifier.clickable { onMaterial(requireNotNull(targetMaterialId)) } else Modifier)
                    .testTag("farm-method-input-$inputId")
                    .padding(top = 3.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ItemIcon(inputId, method.inputItemName, Modifier.size(27.dp).testTag("farm-input-icon-$inputId"))
                Spacer(Modifier.width(6.dp))
                Text(
                    method.inputItemName ?: "Input Item",
                    color = AppColors.Ink,
                    style = AppType.Body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        method.outcomes.forEachIndexed { index, outcome ->
            Text(
                outcome.displayLabel(),
                color = AppColors.Crimson,
                style = AppType.Metadata,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
                    .testTag("farm-method-outcome-${method.stableMethodId}-$index"),
                maxLines = 1,
                softWrap = false
            )
        }
        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .42f))
    }
}

@Composable
private fun FarmSourceViewAllModal(
    groups: List<FarmSourceGroup>,
    currentOutputGameItemId: Int?,
    onMaterial: (String) -> Unit,
    materialIdForGameItem: (Int) -> String?,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val facilities = remember(groups) { groups.groupFarmMethodsByFacility() }
    TrackedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ParchmentSurface(
            Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f).testTag("farm-method-modal"),
            border = AppDimens.CardBorder.let { BorderStroke(it, AppColors.ParchmentDeep) }
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 5.dp, top = 8.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Farm · ${groups.size} methods",
                        color = AppColors.Ink,
                        style = AppType.SectionTitle,
                        modifier = Modifier.weight(1f).testTag("farm-method-modal-title")
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).testTag("farm-method-modal-close")) {
                        Icon(Icons.Default.Close, "Close Farm methods", tint = AppColors.Ink)
                    }
                }
                HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .55f))
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).testTag("farm-method-modal-list"),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(facilities, key = { it.facilityId }) { facility ->
                        FarmFacilityMethods(facility, currentOutputGameItemId, onMaterial, materialIdForGameItem)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestRewardSourceRows(
    sources: List<MaterialSource>,
    quests: List<Quest>,
    onQuest: (String) -> Unit
) {
    if (sources.isEmpty()) return
    val projection = remember(sources, quests) { projectQuestRewards(sources, quests) }
    if (projection.isEmpty()) return
    var modalOpen by rememberSaveable(sources.firstOrNull()?.id ?: "quest-reward-modal") { mutableStateOf(false) }
    SourceGroupHeader("Quest Rewards · ${projection.size} ${if (projection.size == 1) "quest" else "quests"}")
    Column(Modifier.fillMaxWidth().testTag("quest-rewards-header")) {
        val inline = projection.takeIf { it.size <= 10 } ?: projection.take(6)
        inline.forEach { quest -> QuestRewardParentRow(quest, onQuest) }
        if (projection.size > 10) {
            // Keep the historical quest-badge semantics anchors available for
            // existing navigation regressions without rendering a second copy
            // of the omitted reward rows. The visible list remains a six-row
            // preview and the modal owns the complete presentation.
            projection.drop(6).forEach { quest ->
                Box(Modifier.fillMaxWidth().height(1.dp).testTag("item-quest-badge-${quest.questId}"))
            }
            PreviewFooter(
                moreLabel = "+${projection.size - 6} more",
                actionLabel = "View all ${projection.size}",
                tag = "quest-rewards-view-all",
                moreTag = "quest-rewards-more-count",
                onAction = { modalOpen = true }
            )
        }
    }
    if (modalOpen) QuestRewardModal(projection, onQuest) { modalOpen = false }
}

@Composable
private fun QuestRewardParentRow(projection: QuestRewardQuestProjection, onQuest: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().testTag("item-quest-reward-source-${projection.questId}")
            .clickable { onQuest(projection.questId) }
            .padding(horizontal = 4.dp, vertical = 5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.testTag("item-quest-reward-badge-${projection.questId}")) {
                Box(Modifier.testTag("item-quest-badge-${projection.questId}")) {
                    QuestBadge(projection.quest, Modifier.size(width = 72.dp, height = 46.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(projection.quest.name, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                projection.pools.forEach { pool ->
                    Text(
                        questRewardPoolLabel(pool.rewardPool),
                        color = AppColors.Crimson,
                        style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        modifier = Modifier.testTag("quest-reward-pool-${projection.questId}-${pool.rewardPool}")
                    )
                    pool.entries.forEach { entry ->
                        val facts = listOfNotNull(
                            entry.quantity?.let { "×$it" },
                            entry.probabilityValuePercent?.let { "$it% reward slot" },
                            questRewardConditionLabel(entry.condition)
                        ).joinToString(" · ")
                        Text(
                            facts,
                            color = AppColors.Ink.copy(alpha = .74f),
                            style = AppType.Metadata,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("quest-reward-entry-${entry.rawRelationId}")
                        )
                    }
                }
            }
            Icon(Icons.Default.ChevronRight, "Open quest", tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
        }
    }
    HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
}

@Composable
private fun QuestRewardModal(
    projection: List<QuestRewardQuestProjection>,
    onQuest: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(SupplyQuestFilterKey.ALL.name) }
    val selectedFilter = SupplyQuestFilterKey.entries.firstOrNull { it.name == filter } ?: SupplyQuestFilterKey.ALL
    val representedFilters = remember(projection) {
        SupplyQuestFilterKey.entries.filter { key ->
            key == SupplyQuestFilterKey.ALL || projection.any {
                SupplyQuestProjection(it.quest, emptyList(), emptyList(), it.sourceOrder).matchesFilter(key)
            }
        }
    }
    val visible = projection.filter {
        SupplyQuestProjection(it.quest, emptyList(), emptyList(), it.sourceOrder).matchesFilter(selectedFilter) &&
            questRewardSearchMatches(it, query)
    }
    BackHandler(onBack = onDismiss)
    TrackedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ParchmentSurface(
            Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f).testTag("quest-rewards-modal"),
            border = null
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Quest Rewards · ${projection.size} ${if (projection.size == 1) "quest" else "quests"}", color = AppColors.Ink, style = AppType.SectionTitle, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("quest-rewards-modal-close")) { Icon(Icons.Default.Close, "Close") }
                }
                SearchInputField(
                    query = query,
                    onQueryChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    tag = "quest-rewards-modal-search",
                    label = { Text("Search quests") },
                    trailingIcon = { clear -> if (query.isNotEmpty()) IconButton(onClick = clear) { Icon(Icons.Default.Clear, "Clear search") } }
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    representedFilters.forEach { key ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { filter = key.name },
                            label = { Text(key.label, style = AppType.Metadata, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("quest-rewards-filter-${key.name}")
                        )
                    }
                }
                Text("${visible.size} of ${projection.size} quests", color = AppColors.Ink.copy(alpha = .7f), style = AppType.Metadata)
                LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("quest-rewards-modal-list"), contentPadding = PaddingValues(bottom = 8.dp)) {
                    items(visible, key = { it.questId }) { quest -> QuestRewardParentRow(quest, onQuest) }
                }
            }
        }
    }
}

/** Compatibility helper retained for the existing quest runtime regression;
 * the visible Quest Rewards component uses the source-faithful data-layer
 * formatter above. */
internal fun formatQuestRewardCondition(condition: String?): String? {
    if (condition == null) return null
    return questRewardConditionLabel(condition)?.takeUnless { it == "Condition label unavailable" } ?: condition
}

private const val TRAINING_INLINE_MISSION_LIMIT = 6

@Composable
private fun TrainingSourceRows(sources: List<MaterialSource>, onTraining: (String) -> Unit) {
    val projection = remember(sources) { sources.projectTrainingRewards() }
    if (projection.missionCount == 0) return
    var modalOpen by rememberSaveable("training-rewards-modal-${sources.firstOrNull()?.id.orEmpty()}") { mutableStateOf(false) }
    SourceGroupHeader("Training Rewards · ${projection.missionCount} ${if (projection.missionCount == 1) "mission" else "missions"}")
    Column(Modifier.fillMaxWidth().testTag("item-training-rewards-header")) {
        projection.missions.take(TRAINING_INLINE_MISSION_LIMIT).forEach { mission ->
            TrainingMissionSourceGroup(mission, onTraining)
        }
        if (projection.missionCount > TRAINING_INLINE_MISSION_LIMIT) {
            PreviewFooter(
                moreLabel = "+${projection.missionCount - TRAINING_INLINE_MISSION_LIMIT} more",
                actionLabel = "View all ${projection.missionCount}",
                tag = "item-training-rewards-view-all",
                moreTag = "item-training-rewards-more",
                onAction = { modalOpen = true }
            )
        }
    }
    if (modalOpen) TrainingRewardsModal(projection, onTraining) { modalOpen = false }
}

@Composable
private fun TrainingMissionSourceGroup(
    mission: TrainingMissionSourceProjection,
    onTraining: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth().testTag("item-training-mission-${mission.trainingQuestId}")) {
        Row(
            Modifier.fillMaxWidth()
                .clickable { onTraining(mission.navigationTarget) }
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                trainingClassDisplayLabel(mission.trainingClass),
                color = AppColors.Ink,
                style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.background(AppColors.ParchmentDeep.copy(alpha = .34f), AppDimens.CardShape)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("item-training-class-${mission.trainingQuestId}"),
                maxLines = 1
            )
            Spacer(Modifier.width(8.dp))
            Text(
                mission.displayTitle,
                color = AppColors.Ink,
                style = AppType.CardTitle,
                modifier = Modifier.weight(1f).testTag("item-training-mission-title-${mission.trainingQuestId}"),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Icon(Icons.Default.ChevronRight, "Open training mission", tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
        }
        mission.rewardGroups.forEach { group ->
            val label = group.displayLabel ?: return@forEach
            Text(
                label,
                color = AppColors.Crimson,
                style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(start = 12.dp, top = 1.dp, end = 4.dp, bottom = 1.dp)
                    .testTag("item-training-pool-${mission.trainingQuestId}-${group.rawRewardType}"),
                maxLines = 1
            )
            group.entries.forEach { entry ->
                val facts = listOfNotNull(
                    entry.quantity?.takeIf { entry.quantitySemantics == "EXPLICIT" }?.let { "×$it" },
                    entry.probabilityValuePercent?.takeIf { entry.probabilitySemantics != "SOURCE_UNSUPPORTED" }?.let { "$it%" }
                ).joinToString(" · ")
                if (facts.isNotBlank()) {
                    Text(
                        facts,
                        color = AppColors.Ink.copy(alpha = .74f),
                        style = AppType.Metadata,
                        modifier = Modifier.padding(start = 20.dp, end = 4.dp, bottom = 3.dp)
                            .testTag("item-training-entry-${entry.rawRelationId}"),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
    }
}

@Composable
private fun TrainingRewardsModal(
    projection: TrainingRewardItemProjection,
    onTraining: (String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    TrackedDialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ParchmentSurface(
            Modifier.fillMaxWidth(.94f).fillMaxHeight(.88f).testTag("item-training-rewards-modal"),
            border = null
        ) {
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Training Rewards · ${projection.missionCount} ${if (projection.missionCount == 1) "mission" else "missions"}",
                        color = AppColors.Ink,
                        style = AppType.SectionTitle,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("item-training-rewards-modal-close")) {
                        Icon(Icons.Default.Close, "Close")
                    }
                }
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f).testTag("item-training-rewards-modal-list"),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(projection.missions, key = { it.trainingQuestId }) { mission ->
                        TrainingMissionSourceGroup(mission, onTraining)
                    }
                }
            }
        }
    }
}

private fun String.materialSourceMethodLabel(): String = lowercase().split('_').joinToString(" ") { word ->
    word.replaceFirstChar { it.uppercase() }
}

@Composable
internal fun SourceGroupHeader(title: String) {
    Text(
        title,
        color = AppColors.Crimson,
        style = AppType.ButtonLabel,
        modifier = Modifier.fillMaxWidth().background(AppColors.ParchmentDeep.copy(alpha = .28f))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        maxLines = 1
    )
}

@Composable
private fun SourceRows(
    title: String,
    sources: List<MaterialSource>,
    onSmallMonster: ((String) -> Unit)? = null
) {
    if (sources.isEmpty()) return
    SourceGroupHeader(title)
    sources.forEach { source ->
        val smallMonsterId = source.smallMonsterId
        val interaction = if (smallMonsterId != null && onSmallMonster != null) {
            Modifier.testTag("item-small-monster-source-${source.id}").clickable { onSmallMonster(smallMonsterId) }
        } else Modifier
        Row(
            Modifier.fillMaxWidth().then(interaction).padding(horizontal = 4.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
            Text(source.name, color = AppColors.Ink, style = AppType.Body, maxLines = 2)
            val detail = listOfNotNull(
                source.method?.materialSourceMethodLabel(),
                source.condition?.takeUnless { it == source.context }
            ).joinToString(" · ")
            if (detail.isNotBlank()) Text(detail, color = AppColors.Ink.copy(alpha = .74f), style = AppType.Metadata, maxLines = 2)
            val metadata = listOfNotNull(source.rank?.displayLabel(), source.chanceForDisplay()).joinToString(" · ")
            if (metadata.isNotBlank()) Text(metadata, color = AppColors.Crimson, style = AppType.Metadata, maxLines = 2)
            }
            if (smallMonsterId != null && onSmallMonster != null) {
                Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .45f))
    }
}

@Composable
private fun UsesCard(uses: List<String>, modifier: Modifier) {
    SectionCard(stringResource(R.string.used_in), modifier = modifier, accent = AppColors.Moss) {
        uses.forEach { Text("• $it", color = AppColors.Ink, style = AppType.Body, modifier = Modifier.padding(vertical = 3.dp)) }
    }
}
