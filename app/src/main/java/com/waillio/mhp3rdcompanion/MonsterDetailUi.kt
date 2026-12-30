package com.waillio.mhp3rdcompanion

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.waillio.mhp3rdcompanion.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun MonsterScreen(
    monster: Monster,
    quests: List<Quest>,
    materials: List<Material>,
    selectedTab: Int,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onFavorite: () -> Unit,
    onTabChange: (Int) -> Unit,
    onMaterial: (String) -> Unit,
    selectedRewardContext: RewardContext? = null,
    onRewardContextChange: (RewardContext) -> Unit = {},
    trainingQuests: List<TrainingQuest> = emptyList(),
    onTraining: (String) -> Unit = {},
    selectedRewardFilter: MonsterRewardFilter? = null,
    onRewardFilterChange: (MonsterRewardFilter) -> Unit = {},
    selectedRewardListState: LazyListState? = null
) {
    var elemental by rememberSaveable(monster.id) { mutableStateOf(false) }
    var hitzoneState by rememberSaveable(monster.id, "hitzone-state") { mutableStateOf("normal") }
    var localRewardFilterName by rememberSaveable(monster.id, "reward-filter") { mutableStateOf(MonsterRewardFilter.ALL.name) }
    val rewardFilter = selectedRewardFilter
        ?: MonsterRewardFilter.entries.firstOrNull { it.name == localRewardFilterName }
        ?: MonsterRewardFilter.ALL
    val rewardContexts = monster.rewards.availableContexts()
    var rewardContextName by rememberSaveable(monster.id, "reward-context") {
        mutableStateOf(rewardContexts.firstOrNull()?.name ?: RewardContext.LOW.name)
    }
    val rewardContext = selectedRewardContext?.takeIf { it in rewardContexts }
        ?: rewardContexts.firstOrNull { it.name == rewardContextName }
        ?: rewardContexts.firstOrNull()
        ?: RewardContext.LOW
    val localRewardListState = rememberSaveable(
        monster.id, rewardContext.name, rewardFilter.name,
        saver = LazyListState.Saver
    ) { LazyListState() }
    val rewardListState = selectedRewardListState ?: localRewardListState
    Column(
        Modifier.fillMaxSize().testTag("screen-monster").padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        CompactMonsterHeader(monster, isFavorite, onBack, onFavorite)
        Row(Modifier.fillMaxWidth().height(36.dp).testTag("monster-tabs"), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(R.string.overview, R.string.rewards, R.string.hitzones, R.string.quests).forEachIndexed { index, title ->
                CompactFilter(stringResource(title), selectedTab == index, Modifier.weight(1f).testTag("monster-tab-$index")) {
                    onTabChange(index)
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).testTag("monster-tab-content")) {
            when (selectedTab) {
                0 -> MonsterOverview(monster, Modifier.fillMaxSize().testTag("monster-overview").verticalScroll(rememberScrollState()))
                1 -> Column(Modifier.fillMaxSize().testTag("monster-rewards"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    RewardsCard(
                        monsterId = monster.id,
                        rewards = monster.rewards,
                        materials = materials,
                        selectedContext = rewardContext,
                        selectedFilter = rewardFilter,
                        invasionRewards = monster.invasionRewards,
                        onFilter = {
                            localRewardFilterName = it.name
                            onRewardFilterChange(it)
                        },
                        listState = rewardListState,
                        onContext = {
                            rewardContextName = it.name
                            onRewardContextChange(it)
                        },
                        onMaterial = onMaterial,
                        modifier = Modifier.weight(1f)
                    )
                }
                2 -> HitzonesCard(
                    monster = monster,
                    selectedState = hitzoneState,
                    elemental = elemental,
                    onState = { hitzoneState = it },
                    onMode = { elemental = it },
                    modifier = Modifier.fillMaxSize().testTag("monster-hitzones")
                )
                else -> MonsterQuestsCard(quests, trainingQuests, onTraining, Modifier.fillMaxSize().testTag("monster-quests"))
            }
        }
    }
}

@Composable
private fun CompactMonsterHeader(monster: Monster, isFavorite: Boolean, onBack: () -> Unit, onFavorite: () -> Unit) {
    val context = LocalContext.current
    val headerArt by produceState<ImageBitmap?>(null, context, monster.id) {
        value = loadMonsterHeaderArt(context, monster.id)
    }
    val artwork = headerArt
    ParchmentSurface(Modifier.fillMaxWidth().height(64.dp).testTag("contextual-header")) {
        Box(Modifier.fillMaxSize().testTag("contextual-header-${monster.id}")) {
            if (artwork != null) {
                Image(
                    painter = BitmapPainter(artwork),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxHeight().fillMaxWidth(.64f).align(Alignment.CenterEnd)
                        .then(if (LocalGameUi.current) {
                            // Fade only the artwork so the textured parchment stays continuous.
                            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithCache {
                                    val mask = Brush.horizontalGradient(
                                        0f to Color.Transparent,
                                        .1f to Color.Black.copy(alpha = .02f),
                                        .56f to Color.Black.copy(alpha = .35f),
                                        1f to Color.Black.copy(alpha = .51f)
                                    )
                                    onDrawWithContent {
                                        drawContent()
                                        drawRect(mask, blendMode = BlendMode.DstIn)
                                    }
                                }
                        } else Modifier.alpha(.55f))
                        .testTag("monster-header-art-${monster.id}")
                )
                if (!LocalGameUi.current) Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(
                            0f to AppColors.Parchment,
                            .42f to AppColors.Parchment.copy(alpha = .96f),
                            .72f to AppColors.Parchment.copy(alpha = .36f),
                            1f to AppColors.Parchment.copy(alpha = .08f)
                        )
                    )
                )
            } else {
                // Keeps the compact header balanced while user-provided wide art is still pending.
                Box(
                    Modifier.align(Alignment.CenterEnd).width(96.dp).fillMaxHeight()
                        .then(if (LocalGameUi.current) Modifier else Modifier.background(
                            Brush.horizontalGradient(
                                listOf(AppColors.ParchmentDeep.copy(alpha = .24f), AppColors.Parchment.copy(alpha = 0f))
                            )
                        )).testTag("monster-header-art-slot-${monster.id}")
                )
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.size(36.dp).testTag("detail-back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), tint = AppColors.Crimson, modifier = Modifier.size(21.dp))
                }
                MonsterArtworkImage(monster, Modifier.size(40.dp))
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(monster.name, color = AppColors.Ink, style = AppType.CardTitle.copy(fontSize = 17.sp), maxLines = 1)
                    Text(
                        monster.type,
                        color = AppColors.Ink.copy(alpha = .78f), style = AppType.Metadata, maxLines = 1
                    )
                }
                FavoriteButton(isFavorite, onFavorite, "monster-favorite", compact = true)
            }
        }
    }
}

private suspend fun loadMonsterHeaderArt(context: Context, monsterId: String): ImageBitmap? {
    MonsterHeaderCache.get(monsterId)?.let { return it.asImageBitmap() }
    listOf("webp", "png").forEach { extension ->
        val assetPath = "monster-headers/$monsterId.$extension"
        val bytes = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(assetPath).use { it.readBytes() } }.getOrNull()
        } ?: return@forEach
        val bitmap = withContext(Dispatchers.Default) {
            val start = SystemClock.elapsedRealtimeNanos()
            try {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } finally {
                if (BuildConfig.DEBUG) {
                    val elapsedMs = (SystemClock.elapsedRealtimeNanos() - start) / 1_000_000.0
                    Log.d("MHP3rdFirstUse", "monster-header-decode $assetPath ${"%.2f".format(java.util.Locale.US, elapsedMs)}ms")
                }
            }
        }
        if (bitmap != null) {
            MonsterHeaderCache.put(monsterId, bitmap)
            return bitmap.asImageBitmap()
        }
    }
    return null
}

@Composable
private fun MonsterOverview(monster: Monster, modifier: Modifier) {
    val huntPrep = monster.huntPrep
    val counters = huntPrep?.counterSummaries().orEmpty()
    val hasBring = counters.isNotEmpty() || !huntPrep?.tacticalTools.isNullOrEmpty()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        CompactWeaknesses(monster.weaknesses)
        if (hasBring) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                ThreatsCard(huntPrep, Modifier.weight(1f))
                BringCard(counters, huntPrep?.tacticalTools.orEmpty(), monster.id, Modifier.weight(1f))
            }
        } else {
            ThreatsCard(huntPrep, Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            BestHitAreasCard(monster, Modifier.weight(1f))
            if (monster.breakableParts.isNotEmpty()) {
                BreakSeverCard(monster, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(1.dp))
    }
}

@Composable
private fun ThreatsCard(huntPrep: MonsterHuntPrep?, modifier: Modifier) {
    SectionCard(stringResource(R.string.monster_threats), modifier.testTag("threats-card"), accent = AppColors.Crimson, headerHeight = 28.dp, contentPadding = 6.dp) {
        when {
            huntPrep == null || huntPrep.coverageStatus == ThreatCoverageStatus.NONE_LISTED_IN_MASTER_TABLE ->
                Text(stringResource(R.string.no_special_threat_listed), color = AppColors.Ink.copy(alpha = .76f), style = AppType.Metadata, modifier = Modifier.testTag("threats-none-listed"))
            else -> huntPrep.threats.forEachIndexed { index, threat ->
                Column(Modifier.fillMaxWidth().testTag("threat-row-${threat.id}").padding(vertical = 2.dp)) {
                    Text(threat.type.displayLabel(), color = AppColors.Ink, style = AppType.ButtonLabel, maxLines = 1)
                    threat.context?.let { context ->
                        Text(context, color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 3)
                    }
                }
                if (index != huntPrep.threats.lastIndex) HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .65f))
            }
        }
    }
}

@Composable
private fun BringCard(
    counters: List<HuntPrepCounterSummary>,
    tacticalTools: List<TacticalTool>,
    monsterId: String,
    modifier: Modifier
) {
    var expandedToolId by rememberSaveable(monsterId, "expanded-tactical-tool") { mutableStateOf<Int?>(null) }
    SectionCard(stringResource(R.string.bring), modifier.testTag("bring-card"), accent = AppColors.Moss, headerHeight = 28.dp, contentPadding = 6.dp) {
        val entryCount = counters.size + tacticalTools.size
        var entryIndex = 0
        counters.forEach { counter ->
            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).testTag("counter-${counter.threatType.name}")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    counter.items.forEach { item ->
                        ItemIcon(item.itemGameId, item.itemName, Modifier.size(22.dp))
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(counter.itemNames.joinToString(" / "), color = AppColors.Ink, style = AppType.ButtonLabel, maxLines = 2, modifier = Modifier.weight(1f))
                }
                Text(counter.threatType.displayLabel(), color = AppColors.Ink.copy(alpha = .70f), style = AppType.Metadata, maxLines = 1)
            }
            entryIndex++
            if (entryIndex != entryCount) HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .7f))
        }
        tacticalTools.forEach { tool ->
            val expanded = expandedToolId == tool.itemGameId
            val clickModifier = if (tool.reason.isNotBlank()) {
                Modifier.clickable { expandedToolId = if (expanded) null else tool.itemGameId }
            } else Modifier
            Column(
                Modifier.fillMaxWidth().then(clickModifier)
                    .padding(vertical = 3.dp).testTag("tactical-tool-${tool.itemGameId}")
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ItemIcon(tool.itemGameId, tool.itemName, Modifier.size(24.dp))
                    Spacer(Modifier.width(5.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tool.itemName, color = AppColors.Ink, style = AppType.ButtonLabel, maxLines = 1)
                        Text(tool.priority.displayLabel(), color = if (tool.priority == TacticalPriority.CONDITIONAL) AppColors.Crimson else AppColors.Ink.copy(alpha = .70f), style = AppType.Metadata, maxLines = 1)
                    }
                    if (tool.reason.isNotBlank()) {
                        Icon(
                            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = AppColors.Ink.copy(alpha = .62f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (expanded) {
                        Spacer(Modifier.width(2.dp))
                    }
                }
                if (expanded) {
                    Text(tool.reason, color = AppColors.Ink.copy(alpha = .78f), style = AppType.Metadata, modifier = Modifier.padding(top = 3.dp).testTag("tactical-reason-${tool.itemGameId}"))
                }
            }
            entryIndex++
            if (entryIndex != entryCount) HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .7f))
        }
    }
}

@Composable
internal fun BestHitAreasCard(monster: Monster, modifier: Modifier) {
    SectionCard(stringResource(R.string.best_hit_areas), modifier.testTag("best-hit-areas"), accent = AppColors.Steel, headerHeight = 28.dp, contentPadding = 6.dp) {
        monster.bestHitAreas().forEach { hit ->
            DataLine(hit.damageType.displayLabel(), "${hit.bodyPart} ${hit.value}")
        }
    }
}

@Composable
private fun BreakSeverCard(monster: Monster, modifier: Modifier) {
    val groups = monster.groupedBreakableParts()
    SectionCard(stringResource(R.string.break_sever), modifier.testTag("break-sever-card"), accent = AppColors.Moss, headerHeight = 28.dp, contentPadding = 6.dp) {
        groups.forEachIndexed { index, group ->
            val actionText = group.sourceRows.joinToString(" / ") { row ->
                buildString { append(row.action); row.count?.let { append(" · x$it") } }
            }
            DataLine(group.name, actionText)
            if (index != groups.lastIndex) HorizontalDivider(color = AppColors.ParchmentDeep)
        }
    }
}

@Composable
internal fun CompactWeaknesses(values: ElementValues) {
    val entries = listOf("Fire" to values.fire, "Water" to values.water, "Thunder" to values.thunder, "Ice" to values.ice, "Dragon" to values.dragon)
    val strongest = entries.maxOfOrNull { it.second } ?: 0
    ParchmentSurface(Modifier.fillMaxWidth().height(58.dp).testTag("element-weaknesses")) {
        Row(Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.element_weaknesses),
                color = AppColors.Crimson,
                style = AppType.ButtonLabel,
                modifier = Modifier.width(130.dp),
                maxLines = 2
            )
            entries.forEach { (name, value) ->
                val highlighted = value == strongest && strongest > 0
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("weakness-cell-$name"),
                    color = if (highlighted) AppColors.Gold else AppColors.ParchmentDeep.copy(alpha = .38f),
                    shape = AppDimens.ButtonShape,
                    border = BorderStroke(AppDimens.CardBorder, if (highlighted) AppColors.Crimson else AppColors.ParchmentDeep)
                ) {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(name, color = AppColors.Ink, style = AppType.Metadata, maxLines = 1, softWrap = false)
                        Text(
                            value.toString(),
                            color = AppColors.Ink,
                            style = AppType.ButtonLabel.copy(fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal),
                            modifier = Modifier.testTag("weakness-value-$name"),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DataLine(primary: String, secondary: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(primary, color = AppColors.Ink, style = AppType.Body, modifier = Modifier.weight(1f), maxLines = 2)
        Text(secondary, color = AppColors.Crimson, style = AppType.ButtonLabel, maxLines = 1)
    }
}

@Composable
private fun RewardsCard(
    monsterId: String,
    rewards: List<MonsterReward>,
    invasionRewards: List<InvasionReward>,
    materials: List<Material>,
    selectedContext: RewardContext,
    selectedFilter: MonsterRewardFilter,
    onFilter: (MonsterRewardFilter) -> Unit,
    listState: LazyListState,
    onContext: (RewardContext) -> Unit,
    onMaterial: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val contexts = rewards.availableContexts()
    val availableFilters = remember(rewards, selectedContext) {
        buildList {
            add(MonsterRewardFilter.ALL)
            MonsterRewardFilter.entries.drop(1).forEach { filter ->
                if (rewards.any { it.rank == selectedContext && it.routeFamily().toFilter() == filter }) add(filter)
            }
        }
    }
    val activeFilter = selectedFilter.takeIf { it in availableFilters } ?: MonsterRewardFilter.ALL
    LaunchedEffect(activeFilter, selectedFilter) {
        if (activeFilter != selectedFilter) onFilter(activeFilter)
    }
    val rows = remember(rewards, selectedContext, activeFilter) {
        rewards.itemFirstMonsterRewards(selectedContext, activeFilter)
    }
    val materialsByGameItemId = remember(materials) {
        materials.mapNotNull { material -> material.gameItemId?.let { it to material } }.toMap()
    }
    val controlsStacked = monsterRewardRowsStacked(LocalAppWindowLayout.current.profile)

    Column(
        modifier.fillMaxSize()
            .clip(AppDimens.CardShape)
            .background(AppColors.Parchment).gamePanel(GamePanel.Paper)
            .border(AppDimens.CardBorder, AppColors.ParchmentDeep, AppDimens.CardShape)
            .padding(horizontal = 5.dp, vertical = 4.dp)
            .testTag("monster-rewards-$monsterId")
    ) {
        if (controlsStacked) {
            Column(
                Modifier.fillMaxWidth().height(74.dp).testTag("monster-reward-controls-$monsterId"),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().height(36.dp).testTag("reward-context-selector-$monsterId"),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    contexts.forEach { context ->
                        CompactFilter(
                            context.monsterRewardShortLabel(),
                            selectedContext == context,
                            Modifier.testTag("reward-context-$monsterId-${context.name}")
                                .semantics { contentDescription = context.displayLabel() }
                        ) { onContext(context) }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(36.dp)
                        .horizontalScroll(rememberScrollState())
                        .testTag("reward-method-filter-strip-$monsterId"),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableFilters.forEach { filter ->
                        CompactFilter(
                            filter.label,
                            activeFilter == filter,
                            Modifier.testTag("reward-filter-$monsterId-${filter.name.lowercase()}")
                        ) { onFilter(filter) }
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().height(38.dp).testTag("monster-reward-controls-$monsterId"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    Modifier.testTag("reward-context-selector-$monsterId"),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    contexts.forEach { context ->
                        CompactFilter(
                            context.monsterRewardShortLabel(),
                            selectedContext == context,
                            Modifier.testTag("reward-context-$monsterId-${context.name}")
                                .semantics { contentDescription = context.displayLabel() }
                        ) { onContext(context) }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.horizontalScroll(rememberScrollState())
                        .testTag("reward-method-filter-strip-$monsterId"),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableFilters.forEach { filter ->
                        CompactFilter(
                            filter.label,
                            activeFilter == filter,
                            Modifier.testTag("reward-filter-$monsterId-${filter.name.lowercase()}")
                        ) { onFilter(filter) }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .56f))
        MonsterRewardsItemList(
            monsterId = monsterId,
            rows = rows,
            filter = activeFilter,
            invasionRewards = invasionRewards,
            materialsByGameItemId = materialsByGameItemId,
            onMaterial = onMaterial,
            listState = listState,
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("monster-reward-item-list-$monsterId")
        )
    }
}

@Composable
private fun MonsterRewardsItemList(
    monsterId: String,
    rows: List<MonsterRewardItemRow>,
    filter: MonsterRewardFilter,
    invasionRewards: List<InvasionReward>,
    materialsByGameItemId: Map<Int, Material>,
    onMaterial: (String) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    MonsterRewardsItemListV12(
        monsterId = monsterId,
        rows = rows,
        filter = filter,
        invasionRewards = invasionRewards,
        materialsByGameItemId = materialsByGameItemId,
        onMaterial = onMaterial,
        listState = listState,
        modifier = modifier
    )
}

@Composable
private fun MonsterRewardsItemListV12(
    monsterId: String,
    rows: List<MonsterRewardItemRow>,
    filter: MonsterRewardFilter,
    invasionRewards: List<InvasionReward>,
    materialsByGameItemId: Map<Int, Material>,
    onMaterial: (String) -> Unit,
    listState: LazyListState,
    modifier: Modifier
) {
    var invasionExpanded by rememberSaveable(monsterId) { mutableStateOf(false) }
    BoxWithConstraints(modifier) {
        val compactPortrait = LocalAppWindowLayout.current.profile == AppLayoutProfile.COMPACT_PORTRAIT
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val filteredCellWidth = if (compactPortrait) maxWidth - 12.dp else (maxWidth - 6.dp - 11.dp) / 2
        val filteredLines = remember(rows, filter, filteredCellWidth, density, textMeasurer, compactPortrait) {
            if (filter == MonsterRewardFilter.ALL) emptyList()
            else packFilteredMonsterRewardItems(rows) { item ->
                if (compactPortrait || item.routes.size != 1) {
                    false
                } else {
                    val route = item.routes.single()
                    val itemWidth = textMeasurer.measure(
                        AnnotatedString(item.itemName),
                        style = AppType.CardTitle.copy(fontSize = 13.sp, lineHeight = 16.sp),
                        softWrap = false,
                        maxLines = 1
                    ).size.width
                    val routeWidth = textMeasurer.measure(
                        rewardRouteTextV12(route.label),
                        style = AppType.Metadata,
                        softWrap = false,
                        maxLines = 1
                    ).size.width
                    val valuesWidth = textMeasurer.measure(
                        AnnotatedString(route.valuesText()),
                        style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                        softWrap = false,
                        maxLines = 1
                    ).size.width
                    val fixedWidth = with(density) { 59.dp.toPx() }
                    itemWidth + routeWidth + valuesWidth + fixedWidth <= with(density) { (filteredCellWidth - 4.dp).toPx() }
                }
            }
        }

        LazyColumn(
            Modifier.fillMaxSize().testTag("monster-rewards-single-scroll-$monsterId"),
            state = listState,
            contentPadding = PaddingValues(top = 2.dp, bottom = 8.dp)
        ) {
            if (filter == MonsterRewardFilter.ALL) {
                items(rows, key = { it.gameItemId }) { item ->
                    AllRewardGridRowV12(
                        monsterId = monsterId,
                        item = item,
                        material = materialsByGameItemId[item.gameItemId],
                        onMaterial = onMaterial,
                        rowTag = "monster-reward-row-$monsterId-${item.gameItemId}"
                    )
                    HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .52f))
                }
            } else {
                items(filteredLines, key = { it.items.first().gameItemId }) { line ->
                    if (line.isTwoUp) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 3.dp, vertical = 2.dp)
                                .testTag("monster-reward-grid-row-$monsterId-${line.items.first().gameItemId}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilteredRewardHalfCellV12(
                                monsterId, line.items[0], line.items[0].routes.single(),
                                materialsByGameItemId[line.items[0].gameItemId], onMaterial,
                                Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(5.dp))
                            Box(
                                Modifier.width(1.dp).height(25.dp)
                                    .background(AppColors.ParchmentDeep.copy(alpha = .54f))
                                    .testTag("monster-reward-filtered-column-divider-$monsterId")
                            )
                            Spacer(Modifier.width(5.dp))
                            FilteredRewardHalfCellV12(
                                monsterId, line.items[1], line.items[1].routes.single(),
                                materialsByGameItemId[line.items[1].gameItemId], onMaterial,
                                Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .52f))
                    } else {
                        val item = line.items.single()
                        AllRewardGridRowV12(
                            monsterId = monsterId,
                            item = item,
                            material = materialsByGameItemId[item.gameItemId],
                            onMaterial = onMaterial,
                            rowTag = "monster-reward-row-$monsterId-${item.gameItemId}"
                        )
                        HorizontalDivider(color = AppColors.ParchmentDeep.copy(alpha = .52f))
                    }
                }
            }
            if (rows.isEmpty()) {
                item(key = "empty") {
                    Text("No rewards for this filter.", color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, modifier = Modifier.padding(8.dp))
                }
            }
            if (invasionRewards.isNotEmpty()) {
                item(key = "invasion-rewards-$monsterId") {
                    InvasionRewardsCard(
                        monsterId = monsterId,
                        rewards = invasionRewards,
                        materialsByGameItemId = materialsByGameItemId,
                        expanded = invasionExpanded,
                        onMaterial = onMaterial,
                        onToggle = { invasionExpanded = !invasionExpanded }
                    )
                }
            }
        }
    }
}

private const val REWARD_ITEM_COLUMN_FRACTION_V12 = .34f

@Composable
private fun AllRewardGridRowV12(
    monsterId: String,
    item: MonsterRewardItemRow,
    material: Material?,
    onMaterial: (String) -> Unit,
    rowTag: String
) {
    if (monsterRewardRowsStacked(LocalAppWindowLayout.current.profile)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 4.dp)
                .testTag(rowTag)
        ) {
            RewardItemIdentity(
                monsterId = monsterId,
                item = item,
                material = material,
                onMaterial = onMaterial,
                modifier = Modifier.fillMaxWidth()
            )
            item.routes.forEachIndexed { routeIndex, route ->
                RewardRouteCellV12(
                    monsterId = monsterId,
                    gameItemId = item.gameItemId,
                    route = route,
                    routeIndex = routeIndex,
                    modifier = Modifier.fillMaxWidth().padding(start = 30.dp)
                )
            }
        }
        return
    }

    BoxWithConstraints(Modifier.fillMaxWidth().testTag(rowTag)) {
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val routeColumnWidth = (maxWidth - 7.dp) * (1f - REWARD_ITEM_COLUMN_FRACTION_V12)
        val routeHalfWidth = (routeColumnWidth - 1.dp) / 2
        val routeLines = remember(item.routes, routeHalfWidth, density, textMeasurer) {
            val availablePx = with(density) { (routeHalfWidth - 8.dp).toPx() }
            packMonsterRewardRoutes(item.routes) { route ->
                val labelWidth = textMeasurer.measure(
                    rewardRouteTextV12(route.label),
                    style = AppType.Metadata,
                    softWrap = false,
                    maxLines = 1
                ).size.width
                val valuesWidth = textMeasurer.measure(
                    AnnotatedString(route.valuesText()),
                    style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
                    softWrap = false,
                    maxLines = 1
                ).size.width
                // Use measured text widths and retain a 15% breathing margin.
                // That keeps the long Agnaktor route on its own full-width line,
                // without making ordinary pairs collapse at the larger UI scale.
                (labelWidth + valuesWidth + with(density) { 5.dp.toPx() }) * 1.15f <= availablePx
            }
        }

        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 3.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RewardItemIdentity(
                monsterId = monsterId,
                item = item,
                material = material,
                onMaterial = onMaterial,
                modifier = Modifier.weight(REWARD_ITEM_COLUMN_FRACTION_V12)
            )
            Box(
                Modifier.width(1.dp).fillMaxHeight().padding(vertical = 3.dp)
                    .background(AppColors.ParchmentDeep.copy(alpha = .56f))
                    .testTag("monster-reward-identity-divider-$monsterId-${item.gameItemId}")
            )
            Column(
                Modifier.weight(1f - REWARD_ITEM_COLUMN_FRACTION_V12)
                    .testTag("monster-reward-routes-$monsterId-${item.gameItemId}")
            ) {
                routeLines.forEachIndexed { rowIndex, line ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 28.dp)
                            .testTag("monster-reward-route-grid-row-$monsterId-${item.gameItemId}-$rowIndex"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (line.spansBothColumns) {
                            val route = line.routes.single()
                            RewardRouteCellV12(
                                monsterId, item.gameItemId, route, item.routes.indexOf(route), Modifier.fillMaxWidth()
                            )
                        } else {
                            val leftRoute = line.routes[0]
                            RewardRouteCellV12(
                                monsterId, item.gameItemId, leftRoute, item.routes.indexOf(leftRoute), Modifier.weight(1f)
                            )
                            Box(
                                Modifier.width(1.dp).height(22.dp)
                                    .background(AppColors.ParchmentDeep.copy(alpha = .48f))
                                    .testTag("monster-reward-route-column-divider-$monsterId-${item.gameItemId}-$rowIndex")
                            )
                            line.routes.getOrNull(1)?.let { rightRoute ->
                                RewardRouteCellV12(
                                    monsterId, item.gameItemId, rightRoute, item.routes.indexOf(rightRoute), Modifier.weight(1f)
                                )
                            } ?: Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilteredRewardHalfCellV12(
    monsterId: String,
    item: MonsterRewardItemRow,
    route: MonsterRewardRoute,
    material: Material?,
    onMaterial: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 2.dp)
            .then(if (material != null) Modifier.clickable { onMaterial(material.id) } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = item.itemName }
            .testTag("monster-reward-item-$monsterId-${item.gameItemId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ItemIcon(item.gameItemId, item.itemName, Modifier.size(22.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            item.itemName,
            color = AppColors.Ink,
            style = AppType.CardTitle.copy(fontSize = 13.sp, lineHeight = 16.sp),
            maxLines = 1,
            softWrap = false
        )
        if (material != null) {
            Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(5.dp))
        Text(
            rewardRouteTextV12(route.label),
            color = AppColors.Ink.copy(alpha = .92f),
            style = AppType.Metadata,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.weight(1f))
        Text(
            route.valuesText(),
            color = AppColors.Crimson,
            style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun RewardRouteCellV12(
    monsterId: String,
    gameItemId: Int,
    route: MonsterRewardRoute,
    routeIndex: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.padding(horizontal = 3.dp).heightIn(min = 22.dp)
            .testTag("monster-reward-route-$monsterId-$gameItemId-$routeIndex"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            rewardRouteTextV12(route.label),
            color = AppColors.Ink.copy(alpha = .92f),
            style = AppType.Metadata,
            modifier = Modifier.weight(1f).testTag("monster-reward-route-label-$monsterId-$gameItemId-$routeIndex"),
            softWrap = true,
            maxLines = 2
        )
        Spacer(Modifier.width(4.dp))
        Text(
            route.valuesText(),
            color = AppColors.Crimson,
            style = AppType.Metadata.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.testTag("monster-reward-route-values-$monsterId-$gameItemId-$routeIndex"),
            maxLines = 1,
            softWrap = false
        )
    }
}

private fun rewardRouteTextV12(label: String): AnnotatedString = buildAnnotatedString {
    val action = listOf("Break", "Carve", "Drop", "Mining").firstOrNull { label.endsWith(" $it") }
    if (label == "Capture" || label == "Mining Points" || action == null) {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(label) }
    } else {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(label.removeSuffix(" $action")) }
        append(" $action")
    }
}

@Composable
private fun RewardItemIdentity(
    monsterId: String,
    item: MonsterRewardItemRow,
    material: Material?,
    onMaterial: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 40.dp)
            .then(if (material != null) Modifier.clickable { onMaterial(material.id) } else Modifier)
            .padding(end = 5.dp)
            .semantics(mergeDescendants = true) { contentDescription = item.itemName }
            .testTag("monster-reward-item-$monsterId-${item.gameItemId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ItemIcon(item.gameItemId, item.itemName, Modifier.size(25.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            item.itemName,
            color = AppColors.Ink,
            style = AppType.CardTitle.copy(fontSize = 15.sp, lineHeight = 18.sp),
            modifier = Modifier.weight(1f, fill = false),
            softWrap = true,
            maxLines = 2
        )
        if (material != null) {
            Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(16.dp))
        }
    }
}

private fun MonsterRewardRoute.valuesText(): String = relations.joinToString(" / ") { relation ->
    buildString {
        append(relation.chance)
        relation.quantity?.let { append(" · ×").append(it) }
    }
}

private fun RewardContext.monsterRewardShortLabel(): String = when (this) {
    RewardContext.LOW -> "LR"
    RewardContext.HIGH -> "HR"
    RewardContext.GUILD_1_2 -> "G1–2"
    RewardContext.VILLAGE_2_SPECIAL -> "V2★"
}

@Composable
private fun HitzonesCard(
    monster: Monster,
    selectedState: String,
    elemental: Boolean,
    onState: (String) -> Unit,
    onMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val alternate = monster.alternateHitzones.firstOrNull { it.stateId == selectedState }
    val hitzones = alternate?.hitzones ?: monster.hitzones
    SectionCard(stringResource(R.string.hitzones), modifier, accent = AppColors.Crimson, headerHeight = 29.dp, contentPadding = 7.dp) {
        if (monster.alternateHitzones.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactFilter(stringResource(R.string.hitzone_state_normal), selectedState == "normal", Modifier.testTag("hitzone-state-normal")) { onState("normal") }
                monster.alternateHitzones.forEach { state ->
                    CompactFilter(state.label, selectedState == state.stateId, Modifier.testTag("hitzone-state-${state.stateId}")) { onState(state.stateId) }
                }
            }
            Spacer(Modifier.height(5.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CompactFilter(stringResource(R.string.physical), !elemental, Modifier.testTag("hitzone-physical")) { onMode(false) }
            CompactFilter(stringResource(R.string.elemental), elemental, Modifier.testTag("hitzone-elemental")) { onMode(true) }
        }
        Spacer(Modifier.height(7.dp))
        val weights = buildList {
            add(1.45f)
            repeat(if (elemental) 5 else 3) { add(1f) }
        }
        Row(Modifier.fillMaxWidth().hitzoneTableLines(weights).testTag("hitzones-table-header")) {
            MonsterTableCell(stringResource(R.string.body_part), weights[0], true)
            if (elemental) {
                listOf("Fire", "Water", "Thunder", "Ice", "Dragon").forEach { MonsterTableCell(it, 1f, true) }
            } else {
                listOf("Cut", "Impact", "Shot").forEach { MonsterTableCell(it, 1f, true) }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).testTag("hitzones-list-${alternate?.stateId ?: "normal"}")) {
            LazyColumn(
                Modifier.fillMaxSize().testTag("hitzones-list"),
                contentPadding = PaddingValues(bottom = 6.dp)
            ) {
                itemsIndexed(hitzones) { index, zone ->
                    Row(
                        Modifier.fillMaxWidth()
                            .hitzoneTableLines(weights, drawBottom = index != hitzones.lastIndex)
                            .testTag("hitzone-row-$index")
                            .padding(vertical = 4.dp)
                    ) {
                        MonsterTableCell(zone.part, weights[0])
                        val values = if (elemental) listOf(zone.fire, zone.water, zone.thunder, zone.ice, zone.dragon) else listOf(zone.cut, zone.impact, zone.shot)
                        values.forEach { MonsterTableCell(it.toString(), 1f) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonsterQuestsCard(
    quests: List<Quest>,
    trainingQuests: List<TrainingQuest> = emptyList(),
    onTraining: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    SectionCard(stringResource(R.string.related_quests), modifier, accent = AppColors.Steel, headerHeight = 29.dp, contentPadding = 7.dp) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f).testTag("quests-list"), contentPadding = PaddingValues(bottom = 6.dp)) {
            itemsIndexed(quests, key = { _, quest -> quest.id }) { index, quest ->
                Column {
                    Row(Modifier.fillMaxWidth().testTag("monster-quest-${quest.id}").padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        QuestBadge(quest, Modifier.width(72.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(quest.name, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1)
                            Text("${quest.contextLabel()} · Target: ${quest.target}".trimStart(' ', '·'), color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 1)
                            if (quest.relevantReward.isNotBlank()) {
                                Text("Reward: ${quest.relevantReward}", color = AppColors.Crimson, style = AppType.Metadata, maxLines = 1)
                            }
                        }
                    }
                    if (index != quests.lastIndex) HorizontalDivider(color = AppColors.ParchmentDeep)
                }
            }
            if (trainingQuests.isNotEmpty()) {
                item(key = "training-subsection-title") {
                    Text("Training", color = AppColors.Gold, style = AppType.SectionTitle, modifier = Modifier.padding(top = 7.dp, bottom = 2.dp).testTag("monster-training-title"))
                }
                items(trainingQuests, key = { "training-${it.id}" }) { training ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onTraining(training.id) }.testTag("monster-training-${training.id}").padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrainingBadge(training)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(training.canonicalDisplayName, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(training.trainingClass, training.location.takeIf { it.isNotBlank() }).joinToString(" · "), color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 1)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
