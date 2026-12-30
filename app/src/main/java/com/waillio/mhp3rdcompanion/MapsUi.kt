package com.waillio.mhp3rdcompanion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.waillio.mhp3rdcompanion.data.*
import kotlin.math.roundToInt

@Composable
internal fun MapsIndex(maps: List<MapDefinition>, onMap: (MapDefinition) -> Unit) {
    Column(Modifier.fillMaxSize().testTag("maps-index")) {
        LazyColumn(
            modifier = Modifier.testTag("maps-list"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(maps, key = { it.mapId }) { map ->
                ParchmentSurface(
                    Modifier.fillMaxWidth().testTag("map-card-${map.mapId}").clickable { onMap(map) }
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(132.dp).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(112.dp).background(AppColors.Night).border(1.dp, AppColors.ParchmentDeep),
                            contentAlignment = Alignment.Center
                        ) {
                            MapBaseImage(map, "${map.displayName} map preview", Modifier.fillMaxSize().padding(4.dp))
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(map.displayName, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Resource overlay · ${map.nodes.size} points",
                                color = AppColors.Ink.copy(alpha = .74f),
                                style = AppType.Metadata,
                                maxLines = 1
                            )
                            Text("Tap to open map", color = AppColors.Crimson, style = AppType.Metadata)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson)
                    }
                }
            }
        }
    }
}

private enum class MapRankFilter(val label: String, val generated: GeneratedMaterialRankContext?) {
    ALL("All", null), LOW("LR", GeneratedMaterialRankContext.LOW), HIGH("HR", GeneratedMaterialRankContext.HIGH)
}

@Composable
internal fun MapDetailScreen(
    map: MapDefinition,
    fieldIndex: FieldSourceIndex = FieldSourceIndex.EMPTY,
    materials: List<Material> = emptyList(),
    onBack: () -> Unit,
    onClearFocus: () -> Unit = onBack,
    focusedGameItemId: Int? = null,
    initialRankContext: RewardContext? = null,
    onItem: (String) -> Unit = {}
) {
    var selectedNames by rememberSaveable(map.mapId) { mutableStateOf(emptyList<String>()) }
    var fullscreen by rememberSaveable(map.mapId) { mutableStateOf(false) }
    var whetstoneLens by rememberSaveable(map.mapId, focusedGameItemId) { mutableStateOf(false) }
    val selected = remember(selectedNames) {
        selectedNames.mapNotNull { name -> MapNodeCategory.entries.firstOrNull { it.name == name } }.toSet()
    }
    var selectedNodeId by rememberSaveable(map.mapId, focusedGameItemId) { mutableStateOf<String?>(null) }
    val focusedItem = focusedGameItemId?.let { id -> materials.firstOrNull { it.gameItemId == id } }
    val focusRankContexts = focusedGameItemId?.let { fieldIndex.availableMappedOrSpecialRanksForItemOnMap(it, map.mapId) }.orEmpty()
    var rankName by rememberSaveable(map.mapId, focusedGameItemId, focusRankContexts) {
        val preferred = when (initialRankContext) {
            RewardContext.LOW -> MapRankFilter.LOW.name
            RewardContext.HIGH -> MapRankFilter.HIGH.name
            else -> MapRankFilter.ALL.name
        }
        val availableNames = focusRankContexts.map { it.name }.toSet()
        mutableStateOf(
            preferred.takeIf { focusRankContexts.isEmpty() || it in availableNames }
                ?: focusRankContexts.singleOrNull()?.name
                ?: MapRankFilter.ALL.name
        )
    }
    val rank = MapRankFilter.entries.firstOrNull { it.name == rankName } ?: MapRankFilter.ALL
    val focusCoverage = focusedGameItemId?.let { fieldIndex.sourceCoverageForItemOnMap(it, map.mapId, rank.generated) }
    val visibleNodes = remember(map, selected, fieldIndex, focusedGameItemId, rank, whetstoneLens) {
        MapOverlayLogic.visibleNodes(map, selected, fieldIndex, focusedGameItemId, rank.generated, whetstoneLens)
    }
    val selectedNode = selectedNodeId?.let { id -> map.nodes.firstOrNull { it.nodeId == id } }
        ?.takeIf { node -> visibleNodes.any { it.nodeId == node.nodeId } }

    BackHandler(enabled = selectedNode != null) { selectedNodeId = null }

    Box(Modifier.fillMaxSize().testTag("map-detail-${map.mapId}")) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = AppDimens.ScreenPadding, vertical = 5.dp)
        ) {
        Row(Modifier.fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("map-back"), contentPadding = PaddingValues(horizontal = 4.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.action_back), style = AppType.ButtonLabel)
            }
            Spacer(Modifier.width(8.dp))
            Text(map.displayName, color = AppColors.Parchment, style = AppType.ScreenTitle, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text("${visibleNodes.size} nodes", color = AppColors.Gold, style = AppType.Metadata, modifier = Modifier.testTag("map-node-count"))
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(
                onClick = { fullscreen = true },
                modifier = Modifier.size(34.dp).testTag("map-fullscreen-open")
            ) { Icon(Icons.Default.Fullscreen, "Open map fullscreen", modifier = Modifier.size(22.dp)) }
        }

        if (focusedItem != null) {
            Row(Modifier.fillMaxWidth().height(40.dp).testTag("map-item-focus"), verticalAlignment = Alignment.CenterVertically) {
                ItemIcon(focusedItem.gameItemId, focusedItem.name, Modifier.size(29.dp))
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Text(focusedItem.name, color = AppColors.Parchment, style = AppType.CardTitle, maxLines = 1)
                    Text(
                        focusCoverage?.let(::mapFocusSummary) ?: "0 mapped",
                        color = AppColors.Gold,
                        style = AppType.Metadata,
                        maxLines = 1,
                        modifier = Modifier.testTag("map-item-focus-summary")
                    )
                }
                TextButton(onClick = onClearFocus, modifier = Modifier.testTag("map-clear-item-focus"), contentPadding = PaddingValues(horizontal = 5.dp)) {
                    Text("Clear focus", style = AppType.ButtonLabel)
                }
            }
        }
        MapFilterRow(
            selected = selected,
            rank = rank,
            showCategories = focusedItem == null,
            whetstoneLens = whetstoneLens,
            showRankControls = focusedItem != null && focusRankContexts.size > 1,
            singleFocusRank = focusRankContexts.singleOrNull(),
            onCategories = { updated ->
                selectedNames = updated.map { it.name }.sorted()
                whetstoneLens = false
            },
            onRank = { rankName = it.name },
            onWhetstone = { enabled ->
                whetstoneLens = enabled
                if (enabled) selectedNames = emptyList()
            }
        )
        MapCanvas(
            map, visibleNodes, selectedNode,
            onNode = { node -> if (node.sourceGatheringNodeIds.isNotEmpty()) selectedNodeId = node.nodeId },
            highlightAll = focusedItem != null || whetstoneLens,
            whetstoneLens = whetstoneLens,
            fieldIndex = fieldIndex,
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("map-viewport")
        )
        Text(
            when {
                focusedItem != null -> "${focusedItem.name} · ${rank.label}"
                whetstoneLens -> "Whetstone sources"
                selected.isEmpty() -> "All resource categories"
                else -> selected.joinToString(" · ") { it.displayName }
            },
            color = AppColors.ParchmentDeep,
            style = AppType.Metadata,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().height(22.dp).testTag("map-filter-summary")
        )
        }
        if (selectedNode != null && !fullscreen) {
            MapNodeDetailOverlay(
                node = selectedNode,
                rank = rank.generated,
                focusedGameItemId = focusedGameItemId,
                fieldIndex = fieldIndex,
                materialIdByGameItemId = materials.mapNotNull { it.gameItemId?.let { id -> id to it.id } }.toMap(),
                onClose = { selectedNodeId = null },
                onItem = onItem
            )
        }
    }

    if (fullscreen) {
        TrackedDialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            val dialogView = LocalView.current
            BackHandler(enabled = selectedNode != null) { selectedNodeId = null }
            DisposableEffect(dialogView) {
                val window = (dialogView.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    WindowInsetsControllerCompat(window, dialogView).apply {
                        hide(WindowInsetsCompat.Type.systemBars())
                        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    }
                }
                onDispose { }
            }
            Box(Modifier.fillMaxSize().background(Color.Black).testTag("map-fullscreen")) {
                MapCanvas(
                    map,
                    visibleNodes,
                    selectedNode,
                    onNode = { node -> if (node.sourceGatheringNodeIds.isNotEmpty()) selectedNodeId = node.nodeId },
                    highlightAll = focusedItem != null || whetstoneLens,
                    whetstoneLens = whetstoneLens,
                    fieldIndex = fieldIndex,
                    modifier = Modifier.fillMaxSize(),
                    fullscreen = true
                )
                if (selectedNode != null) {
                    MapNodeDetailOverlay(
                        node = selectedNode,
                        rank = rank.generated,
                        focusedGameItemId = focusedGameItemId,
                        fieldIndex = fieldIndex,
                        materialIdByGameItemId = materials.mapNotNull { it.gameItemId?.let { id -> id to it.id } }.toMap(),
                        onClose = { selectedNodeId = null },
                        onItem = onItem,
                        fullscreen = true
                    )
                }
                FilledTonalIconButton(
                    onClick = { fullscreen = false },
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp).size(42.dp).testTag("map-fullscreen-close"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = AppColors.Night.copy(alpha = .88f),
                        contentColor = AppColors.Gold
                    )
                ) { Icon(Icons.Default.Close, "Close fullscreen map") }
            }
        }
    }
}

@Composable
private fun MapFilterRow(
    selected: Set<MapNodeCategory>,
    rank: MapRankFilter,
    showCategories: Boolean,
    whetstoneLens: Boolean,
    showRankControls: Boolean,
    singleFocusRank: GeneratedMaterialRankContext?,
    onCategories: (Set<MapNodeCategory>) -> Unit,
    onRank: (MapRankFilter) -> Unit,
    onWhetstone: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(42.dp).horizontalScroll(rememberScrollState()).testTag("map-filter-row"),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showRankControls) {
            CompactFilter("All", rank == MapRankFilter.ALL, Modifier.testTag("map-rank-all")) { onRank(MapRankFilter.ALL) }
            CompactFilter("LR", rank == MapRankFilter.LOW, Modifier.testTag("map-rank-low")) { onRank(MapRankFilter.LOW) }
            CompactFilter("HR", rank == MapRankFilter.HIGH, Modifier.testTag("map-rank-high")) { onRank(MapRankFilter.HIGH) }
        } else if (showCategories.not() && singleFocusRank != null) {
            Text(
                singleFocusRank.rankShortLabel(),
                color = AppColors.Gold,
                style = AppType.Metadata,
                modifier = Modifier.testTag("map-focus-rank-static")
            )
        }
        if (showCategories) {
            CompactFilter("All", selected.isEmpty() && !whetstoneLens, Modifier.testTag("map-filter-all")) { onCategories(emptySet()) }
            MapNodeCategory.entries.filterNot { it == MapNodeCategory.WHETSTONE }.forEach { category ->
                CompactFilter(category.shortLabel, category in selected, Modifier.testTag("map-filter-${category.name.lowercase()}")) {
                    onCategories(MapOverlayLogic.toggle(selected, category))
                }
                if (category == MapNodeCategory.FISH) {
                    CompactFilter("Whetstone", whetstoneLens, Modifier.testTag("map-filter-whetstone")) { onWhetstone(!whetstoneLens) }
                }
            }
        }
    }
}

private fun mapFocusSummary(coverage: FieldSourceCoverage): String = buildList {
    add("${coverage.mappedCount} mapped")
    coverage.specialReasonCounts.toSortedMap().forEach { (reason, count) ->
        val label = when (reason) {
            "SECRET_AREA" -> "Secret Area source"
            "HIDDEN_AREA" -> "Hidden source"
            "CONDITIONAL_POST_DESTRUCTION" -> "Conditional source"
            else -> "Special source"
        }
        add("$count $label${if (count == 1) "" else "s"}")
    }
    if (coverage.unplacedCount > 0) add("${coverage.unplacedCount} source${if (coverage.unplacedCount == 1) "" else "s"} not placed yet")
}.joinToString(" · ")

@Composable
private fun MapNodeDetailOverlay(
    node: MapNode,
    rank: GeneratedMaterialRankContext?,
    focusedGameItemId: Int?,
    fieldIndex: FieldSourceIndex,
    materialIdByGameItemId: Map<Int, String>,
    onClose: () -> Unit,
    onItem: (String) -> Unit,
    fullscreen: Boolean = false
) {
    Box(Modifier.fillMaxSize().testTag("map-node-detail-overlay"), contentAlignment = Alignment.Center) {
        Box(
            Modifier.matchParentSize()
                .background(Color.Black.copy(alpha = if (fullscreen) .68f else .56f))
                .clickable(onClick = onClose)
                .testTag("map-node-detail-scrim")
        )
        MapNodeDetailCard(
            node = node,
            rank = rank,
            focusedGameItemId = focusedGameItemId,
            fieldIndex = fieldIndex,
            materialIdByGameItemId = materialIdByGameItemId,
            onClose = onClose,
            onItem = onItem,
            modifier = Modifier
                .fillMaxWidth(if (fullscreen) .9f else .92f)
                .heightIn(max = if (fullscreen) 620.dp else 460.dp)
                .testTag("map-node-detail-modal")
        )
    }
}

@Composable
private fun MapCanvas(
    map: MapDefinition,
    visibleNodes: List<MapNode>,
    selectedNode: MapNode? = null,
    onNode: (MapNode) -> Unit = {},
    highlightAll: Boolean = false,
    whetstoneLens: Boolean = false,
    fieldIndex: FieldSourceIndex = FieldSourceIndex.EMPTY,
    modifier: Modifier = Modifier,
    fullscreen: Boolean = false
) {
    var chooserTap by remember(map.mapId) { mutableStateOf<Offset?>(null) }
    var chooserPanelSize by remember(map.mapId) { mutableStateOf(IntSize.Zero) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val mapSize = minOf(maxWidth, maxHeight)
        val density = LocalDensity.current
        val mapSizePx = with(density) { mapSize.toPx() }
        val mapOriginXpx = with(density) { ((maxWidth - mapSize) / 2).toPx() }
        val mapOriginYpx = with(density) { ((maxHeight - mapSize) / 2).toPx() }
        val markerSizePx = with(density) { (if (fullscreen) 26.dp else 20.dp).toPx() }
        fun handleMapTap(viewportOffset: Offset) {
            val tapXpx = viewportOffset.x - mapOriginXpx
            val tapYpx = viewportOffset.y - mapOriginYpx
            if (tapXpx !in 0f..mapSizePx || tapYpx !in 0f..mapSizePx) {
                chooserTap = null
                return
            }
            when (val result = MapTapResolver.resolve(visibleNodes, tapXpx, tapYpx, mapSizePx, markerSizePx)) {
                MapTapResolution.None -> chooserTap = null
                is MapTapResolution.Open -> {
                    chooserTap = null
                    onNode(result.candidate.node)
                }
                is MapTapResolution.Choose -> chooserTap = Offset(tapXpx, tapYpx)
            }
        }
        LaunchedEffect(visibleNodes) { chooserTap = null }
        BackHandler(enabled = chooserTap != null && selectedNode == null) { chooserTap = null }
        val activeCandidates = chooserTap?.let { tap ->
            MapTapResolver.candidates(visibleNodes, tap.x, tap.y, mapSizePx, markerSizePx)
        }.orEmpty()
        val chooserEntries = remember(activeCandidates, fieldIndex, whetstoneLens) {
            MapTapChooserPresentation.entries(activeCandidates, fieldIndex, whetstoneLens)
        }
        Box(
            Modifier.size(mapSize).background(Color.Black)
                .then(if (fullscreen) Modifier else Modifier.clip(AppDimens.CardShape)
                    .border(AppDimens.CardBorder, AppColors.ParchmentDeep, AppDimens.CardShape))
                .testTag("map-overlay")
        ) {
            MapBaseImage(
                map,
                "${map.displayName} clean base map",
                Modifier.fillMaxSize().padding(if (fullscreen) 0.dp else 3.dp).testTag("map-base-image")
            )
            visibleNodes.forEach { node ->
                val markerSize = if (fullscreen) 26.dp else 20.dp
                val (markerX, markerY) = MapOverlayLogic.scaledPosition(node, mapSize.value, mapSize.value)
                MapNodeMarker(
                    node,
                    iconCategory = if (whetstoneLens) whetstoneIconCategory(node, fieldIndex) else node.category,
                    highlighted = highlightAll || node.nodeId == selectedNode?.nodeId,
                    onClick = {
                        handleMapTap(Offset(mapOriginXpx + node.x * mapSizePx, mapOriginYpx + node.y * mapSizePx))
                    },
                    modifier = Modifier.offset(x = markerX.dp - markerSize / 2, y = markerY.dp - markerSize / 2)
                        .size(markerSize)
                )
            }
        }
        Box(
            Modifier.matchParentSize()
                .pointerInput(visibleNodes, mapSizePx, markerSizePx, mapOriginXpx, mapOriginYpx, onNode) {
                    detectTapGestures { offset ->
                        handleMapTap(offset)
                    }
                }
                .testTag("map-hit-surface")
        )
        if (chooserTap != null && selectedNode == null && chooserEntries.size >= 2) {
            val tap = requireNotNull(chooserTap)
            val panelMaxWidth = minOf(360.dp, (mapSize - 16.dp).coerceAtLeast(180.dp))
            val panelMinWidth = minOf(260.dp, panelMaxWidth)
            val marginPx = with(density) { 12.dp.roundToPx() }
            val gapPx = with(density) { 18.dp.roundToPx() }
            val panelOrigin = mapTapChooserOriginPx(
                tapXpx = tap.x,
                tapYpx = tap.y,
                panelWidthPx = chooserPanelSize.width,
                panelHeightPx = chooserPanelSize.height,
                viewportWidthPx = mapSizePx.roundToInt(),
                viewportHeightPx = mapSizePx.roundToInt(),
                marginPx = marginPx,
                gapPx = gapPx
            )
            MapTapAmbiguityChooser(
                entries = chooserEntries,
                onSelect = { entry ->
                    chooserTap = null
                    onNode(entry.candidate.node)
                },
                onDismiss = { chooserTap = null },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .widthIn(min = panelMinWidth, max = panelMaxWidth)
                    .heightIn(max = mapSize - 16.dp)
                    .offset {
                        IntOffset(
                            mapOriginXpx.roundToInt() + panelOrigin.x,
                            mapOriginYpx.roundToInt() + panelOrigin.y
                        )
                    }
                    .onSizeChanged { chooserPanelSize = it }
                    .zIndex(2f)
            )
        }
    }
}

@Composable
private fun MapTapAmbiguityChooser(
    entries: List<MapTapChooserEntry>,
    onSelect: (MapTapChooserEntry) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    ParchmentSurface(
        modifier = modifier.testTag("map-tap-chooser"),
        border = BorderStroke(AppDimens.CardBorder, AppColors.ParchmentDeep),
        shadowElevation = 16.dp,
        tonalElevation = 4.dp
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 9.dp, vertical = 7.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Select point", color = AppColors.Ink, style = AppType.CardTitle)
                    Text(
                        "${entries.size} nearby resource points",
                        color = AppColors.Ink.copy(alpha = .72f),
                        style = AppType.Metadata,
                        modifier = Modifier.testTag("map-tap-chooser-count")
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp).testTag("map-tap-chooser-close")) {
                    Icon(Icons.Default.Close, "Close point chooser", tint = AppColors.Ink)
                }
            }
            entries.forEach { entry ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable { onSelect(entry) }
                        .testTag("map-tap-chooser-row-${entry.candidate.node.nodeId}")
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MapNodeIcon(entry.iconCategory, Modifier.size(28.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(entry.primaryLabel, color = AppColors.Ink, style = AppType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        when {
                            entry.chooserChoiceIndex != null -> Text(
                                "Choice ${entry.chooserChoiceIndex}",
                                color = AppColors.Ink.copy(alpha = .68f),
                                style = AppType.Metadata
                            )
                            entry.secondaryLabel != null -> Text(
                                entry.secondaryLabel,
                                color = AppColors.Ink.copy(alpha = .68f),
                                style = AppType.Metadata,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
private fun MapBaseImage(map: MapDefinition, contentDescription: String, modifier: Modifier = Modifier) {
    val bitmap = ImageBitmap.imageResource(map.baseImageRes)
    Image(
        painter = BitmapPainter(
            image = bitmap,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(map.sourceViewportWidth, map.sourceViewportHeight)
        ),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
    )
}

@Composable
private fun MapNodeMarker(
    node: MapNode,
    iconCategory: MapNodeCategory = node.category,
    highlighted: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier.then(
            if (node.sourceGatheringNodeIds.isNotEmpty()) {
                Modifier.semantics { onClick { onClick(); true } }
            } else {
                Modifier
            }
        )
            .then(if (highlighted) Modifier.border(2.dp, AppColors.Gold, CircleShape) else Modifier)
            .testTag("map-node-${node.nodeId}"),
        contentAlignment = Alignment.Center
        ) {
        val source = mapNodeIconSource(iconCategory)
        Image(
            painter = BitmapPainter(ImageBitmap.imageResource(R.drawable.map_node_icons), srcOffset = source.first, srcSize = source.second),
            contentDescription = listOfNotNull(
                node.label ?: iconCategory.displayName,
                node.areaNumber?.let(::mapAreaLabel)
            ).joinToString(", "),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

internal fun mapNodeIconSource(category: MapNodeCategory): Pair<IntOffset, IntSize> {
    val index = when (category) {
        MapNodeCategory.MINING -> 0
        MapNodeCategory.BUGS -> 1
        MapNodeCategory.BONES -> 2
        MapNodeCategory.PLANTS -> 3
        MapNodeCategory.MUSHROOMS -> 4
        MapNodeCategory.WHETSTONE -> 5
        MapNodeCategory.HONEY -> 6
        MapNodeCategory.BERRIES -> 7
        MapNodeCategory.FISH -> 8
        MapNodeCategory.MISC -> 9
        MapNodeCategory.SPIDER_WEB -> 10
    }
    return IntOffset(96 * index, 0) to IntSize(96, 96)
}

internal fun whetstoneIconCategory(node: MapNode, fieldIndex: FieldSourceIndex): MapNodeCategory =
    if (node.sourceGatheringNodeIds.any { fieldIndex.gatheringNodeById[it]?.method == GeneratedGatheringMethod.GATHERING }) {
        MapNodeCategory.WHETSTONE
    } else {
        node.category
    }

@Composable
private fun MapNodeDetailCard(
    node: MapNode,
    rank: GeneratedMaterialRankContext?,
    focusedGameItemId: Int?,
    fieldIndex: FieldSourceIndex,
    materialIdByGameItemId: Map<Int, String>,
    onClose: () -> Unit,
    onItem: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val sourceIds = node.sourceGatheringNodeIds
    val source = sourceIds.asSequence().mapNotNull(fieldIndex.gatheringNodeById::get).firstOrNull()
    val allDrops = sourceIds.flatMap { fieldIndex.dropsByNodeId[it].orEmpty() }
    val availableRanks = allDrops.map { it.rankContext }.distinct().sortedBy { if (it == GeneratedMaterialRankContext.LOW) 0 else 1 }
    var selectedRankName by rememberSaveable(node.nodeId, rank?.name) {
        mutableStateOf(
            rank?.name?.takeIf { name -> availableRanks.any { it.name == name } }
                ?: availableRanks.firstOrNull()?.name
        )
    }
    val shownRank = selectedRankName?.let { name -> availableRanks.firstOrNull { it.name == name } }
        ?: availableRanks.firstOrNull()
    val rows = allDrops.filter { shownRank == null || it.rankContext == shownRank }
        .groupBy { it.gameItemId }
        .toList()
    ParchmentSurface(
        modifier.fillMaxWidth().testTag("map-node-detail")
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 9.dp, vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val equivalentGroup = MapSourceCrosswalk.equivalentGroupForMarker(node.nodeId)
                    Text(
                        equivalentGroup?.header
                            ?: source?.let { "${structuralGatheringContext(it.id, it.area, it.pointIndex)} · ${it.method.mapMethodLabel()}" }
                            ?: "Linked gathering node",
                        color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1
                    )
                    if (source != null) Text(
                        "${source.locationName} · ${equivalentGroup?.displayLabel ?: node.category.displayName}",
                        color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 1
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp).testTag("map-node-detail-close")) {
                    Icon(Icons.Default.Close, "Close node details", tint = AppColors.Ink)
                }
            }
            if (availableRanks.size > 1) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableRanks.forEach { availableRank ->
                        CompactFilter(
                            availableRank.rankLabel().removeSuffix(" Rank").let { if (it == "Low") "LR" else "HR" },
                            shownRank == availableRank,
                            Modifier.testTag("map-node-detail-rank-${availableRank.name.lowercase()}"),
                        ) { selectedRankName = availableRank.name }
                    }
                }
            } else if (availableRanks.isNotEmpty()) {
                Text(
                    availableRanks.first().rankLabel(),
                    color = AppColors.Crimson,
                    style = AppType.Metadata,
                    maxLines = 1,
                    modifier = Modifier.testTag("map-node-detail-rank-static")
                )
            }
            rows.forEach { (gameItemId, drops) ->
                val name = fieldIndex.itemNameByGameItemId[gameItemId] ?: "Item #$gameItemId"
                val quantities = drops.mapNotNull { drop ->
                    if (!drop.quantityExplicit && drop.quantity == 1) null else "×${drop.quantity}"
                }.distinct()
                val materialId = materialIdByGameItemId[gameItemId]
                Row(
                    Modifier.fillMaxWidth()
                        .then(if (materialId != null) Modifier.clickable { onItem(materialId) } else Modifier)
                        .testTag("map-node-detail-item-$gameItemId")
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ItemIcon(gameItemId, name, Modifier.size(25.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(name, color = if (gameItemId == focusedGameItemId) AppColors.Crimson else AppColors.Ink, style = AppType.Body, maxLines = 1, modifier = Modifier.weight(1f))
                    if (quantities.isNotEmpty()) Text(quantities.joinToString(" / "), color = AppColors.Ink, style = AppType.Metadata, maxLines = 1)
                }
            }
        }
    }
}

private fun GeneratedGatheringMethod.mapMethodLabel(): String = when (this) {
    GeneratedGatheringMethod.GATHERING -> "Gathering"
    GeneratedGatheringMethod.MINING -> "Mining"
    GeneratedGatheringMethod.BUGNET -> "Bug Gathering"
    GeneratedGatheringMethod.FISHING -> "Fishing"
}

private fun GeneratedMaterialRankContext.rankLabel(): String = when (this) {
    GeneratedMaterialRankContext.LOW -> "Low Rank"
    GeneratedMaterialRankContext.HIGH -> "High Rank"
}

private fun GeneratedMaterialRankContext.rankShortLabel(): String = when (this) {
    GeneratedMaterialRankContext.LOW -> "LR"
    GeneratedMaterialRankContext.HIGH -> "HR"
}

private fun mapAreaLabel(area: String): String = if (area.equals("c", ignoreCase = true)) "Camp" else "Area $area"
