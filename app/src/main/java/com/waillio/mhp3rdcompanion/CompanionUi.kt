package com.waillio.mhp3rdcompanion

import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.StringRes
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.waillio.mhp3rdcompanion.data.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collect
import kotlin.math.roundToInt

internal object Routes {
    const val HOME = "home"
    const val SEARCH = "search"
    const val WEAPONS = "weapons"
    const val WEAPON_TYPE = "weapon-type/{type}"
    const val WEAPON_DETAIL = "weapon/{id}"
    const val FAVORITES = "favorites"
    const val MATERIAL = "material/{id}"
    const val MATERIAL_USAGE_FAMILY = "material/{id}/usage/{family}"
    const val MATERIAL_USED_IN_WEAPONS = "material/{id}/used-in-weapons"
    const val QUEST = "quest/{id}"
    const val MONSTER = "monster/{id}"
    const val SMALL_MONSTER = "small-monster/{id}"
    const val TRAINING = "training/{id}"
    const val MAP = "map/{id}?focusItemId={focusItemId}&rank={rank}"
    fun material(id: String) = "material/$id"
    fun materialUsageFamily(id: String, family: String) = "material/$id/usage/$family"
    fun weapon(id: String) = "weapon/$id"
    fun weaponType(type: String) = "weapon-type/$type"
    fun materialUsedInWeapons(id: String) = "material/$id/used-in-weapons"
    fun monster(id: String) = "monster/$id"
    fun smallMonster(id: String) = "small-monster/$id"
    fun training(id: String) = "training/$id"
    fun quest(id: String) = "quest/$id"
    fun map(id: String, focusedGameItemId: Int? = null, rank: RewardContext? = null) =
        "map/$id?focusItemId=${focusedGameItemId ?: -1}&rank=${rank?.name.orEmpty()}"
}

internal enum class QuestCategoryFilter { ALL, VILLAGE, GUILD, HOT_SPRING, DRINK, EVENT }

internal data class FieldGuideSectionDestination(val page: FieldGuideRootPage) {
    val category: EntityType? get() = page.entityType
}

/** Positive direction advances right in the canonical selector; negative moves left. */
internal fun adjacentFieldGuideSection(current: FieldGuideRootPage, direction: Int): FieldGuideSectionDestination? {
    if (direction != -1 && direction != 1) return null
    val currentIndex = fieldGuideCategoryOrder.indexOf(current)
    if (currentIndex < 0) return null
    val nextIndex = currentIndex + direction
    if (nextIndex !in fieldGuideCategoryOrder.indices) return null
    return FieldGuideSectionDestination(fieldGuideCategoryOrder[nextIndex])
}

internal fun fieldGuideSwipeAllowed(
    enabled: Boolean,
    page: FieldGuideRootPage,
    childOwnsHorizontalGesture: Boolean = false
): Boolean = enabled && !(page == FieldGuideRootPage.WEAPONS && childOwnsHorizontalGesture)

internal fun selectFieldGuideCategory(
    category: EntityType?,
    hasBlankQuery: Boolean,
    onFilter: (EntityType?) -> Unit,
    onWeapons: () -> Unit
) {
    if (category == EntityType.WEAPON && hasBlankQuery) onWeapons() else onFilter(category)
}

internal fun QuestCategoryFilter.productionCategory(): String? = when (this) {
    QuestCategoryFilter.ALL -> null
    QuestCategoryFilter.VILLAGE -> "Village"
    QuestCategoryFilter.GUILD -> "Guild"
    QuestCategoryFilter.HOT_SPRING -> "Hot Spring"
    QuestCategoryFilter.DRINK -> "Drink"
    QuestCategoryFilter.EVENT -> "Event"
}

/** Canonical rank dimension used by the Quest filter draft and applied state. */
internal enum class QuestRankFilter { ALL, LOW, HIGH }

internal fun QuestRankFilter.productionRank(): String? = when (this) {
    QuestRankFilter.ALL -> null
    QuestRankFilter.LOW -> "LOW"
    QuestRankFilter.HIGH -> "HIGH"
}

/** Generated UI quests expose rank labels ("High Rank"/"Low Rank"), while
 * the production enum uses the compact HIGH/LOW tokens.  Keep filtering
 * tolerant of either representation so the dialog is driven by real corpus
 * values instead of a display-label spelling accident. */
internal fun QuestRankFilter.matchesRank(value: String): Boolean {
    val token = productionRank() ?: return true
    return value.equals(token, ignoreCase = true) ||
        value.equals("$token Rank", ignoreCase = true)
}

internal fun QuestCategoryFilter.displayLabel(): String = when (this) {
    QuestCategoryFilter.ALL -> "All"
    QuestCategoryFilter.VILLAGE -> "Village"
    QuestCategoryFilter.GUILD -> "Guild"
    QuestCategoryFilter.HOT_SPRING -> "Hot Spring"
    QuestCategoryFilter.DRINK -> "Drinks"
    QuestCategoryFilter.EVENT -> "Event"
}

internal fun QuestRankFilter.displayLabel(): String = when (this) {
    QuestRankFilter.ALL -> "All"
    QuestRankFilter.LOW -> "Low Rank"
    QuestRankFilter.HIGH -> "High Rank"
}

internal data class QuestFilterState(
    val category: QuestCategoryFilter = QuestCategoryFilter.ALL,
    val rank: QuestRankFilter = QuestRankFilter.ALL,
    val stars: Set<Int> = emptySet()
)

/** Lightweight corpus index used by the filter dialog instead of copying Quest records. */
internal class QuestFilterIndex(quests: List<Quest>) {
    private val rows = quests

    fun availableRanks(category: QuestCategoryFilter): List<QuestRankFilter> =
        QuestRankFilter.entries.filter { rank ->
            rank != QuestRankFilter.ALL && rows.any { it.matches(category, rank, emptySet()) }
        }

    fun availableStars(category: QuestCategoryFilter, rank: QuestRankFilter): List<Int> =
        rows.asSequence()
            .filter { it.matches(category, rank, emptySet()) }
            .map { it.stars }
            .distinct()
            .sorted()
            .toList()

    private fun Quest.matches(
        categoryFilter: QuestCategoryFilter,
        rankFilter: QuestRankFilter,
        stars: Set<Int>
    ): Boolean =
        (categoryFilter.productionCategory() == null || category == categoryFilter.productionCategory()) &&
        rankFilter.matchesRank(rank) &&
            (stars.isEmpty() || this.stars in stars)
}

@Composable
internal fun CompanionApp(
    viewModel: AppViewModel,
    uiScaleStep: Int = UI_SCALE_DEFAULT_STEP,
    onUiScaleStepChange: (Int) -> Unit = {},
    homeShortcutSlots: List<String?> = DEFAULT_HOME_SHORTCUT_SLOTS,
    onHomeShortcutSlotsChange: (List<String?>) -> Unit = {},
    fieldGuideSwipeEnabled: Boolean = false,
    onFieldGuideSwipeEnabledChange: (Boolean) -> Unit = {},
    screenSaverTimeoutMinutes: Int = 0,
    screenSaverLastDurationMinutes: Int = 1,
    onScreenSaverTimeoutMinutesChange: (Int) -> Unit = {}
) {
    val nav = rememberNavController()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val weaponRepository by viewModel.weaponRepositoryState.collectAsStateWithLifecycle()
    val weaponRepositoryFailed by viewModel.weaponRepositoryFailed.collectAsStateWithLifecycle()
    val itemUsageIndexFailed by viewModel.itemUsageIndexFailed.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val searchListState = rememberLazyListState()
    val itemListState = rememberLazyListState()
    val monsterGridState = rememberLazyGridState()
    val smallMonsterGridState = rememberLazyGridState()
    val questListState = rememberLazyListState()
    val trainingListState = rememberLazyListState()
    val skillListState = rememberLazyListState()
    var expandedSkillTreeId by rememberSaveable("skill-expanded-tree") { mutableStateOf<String?>(null) }
    var pendingSkillFocusId by rememberSaveable("skill-focus-tree") { mutableStateOf<String?>(null) }
    // Quest filters are session-local, but saveable across activity recreation. Keep
    // the multi-select stars as a compact CSV rather than duplicating Quest rows.
    var questStarFilterCsv by rememberSaveable("quest-star-filter") { mutableStateOf("") }
    val questStarFilters = remember(questStarFilterCsv) {
        questStarFilterCsv.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    }
    var questRankFilterName by rememberSaveable("quest-rank-filter") { mutableStateOf(QuestRankFilter.ALL.name) }
    val questRankFilter = QuestRankFilter.entries.firstOrNull { it.name == questRankFilterName }
        ?: QuestRankFilter.ALL
    var keyQuestsOnly by rememberSaveable("quest-key-only") { mutableStateOf(false) }
    // Persist the stable enum name rather than its ordinal so adding corpus
    // categories does not reset a saved category selection on recreation.
    var questCategoryFilterName by rememberSaveable("quest-category-filter") { mutableStateOf(QuestCategoryFilter.ALL.name) }
    val questCategoryFilter = QuestCategoryFilter.entries.firstOrNull { it.name == questCategoryFilterName }
        ?: QuestCategoryFilter.ALL
    val context = LocalContext.current
    val monsterTabs = remember { mutableStateMapOf<String, Int>() }
    val monsterRewardContexts = remember { mutableStateMapOf<String, RewardContext>() }
    val monsterRewardFilters = remember { mutableStateMapOf<String, MonsterRewardFilter>() }
    val monsterRewardListStates = remember { mutableStateMapOf<String, LazyListState>() }
    val smallMonsterRewardContexts = remember { mutableStateMapOf<String, SmallMonsterRewardContext>() }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
    AppShell(
        nav = nav,
        query = state.query,
        queryResetKey = state.queryResetGeneration,
        onQueryChange = { value ->
            viewModel.setQuery(value)
            // The global empty-query Weapons state is the category chooser. Clear
            // any category/detail selection when returning to that entry point.
            if (value.isBlank() && state.filter == EntityType.WEAPON) {
                viewModel.weaponScreenState.selectedType = null
            }
            if (nav.currentDestination?.route != Routes.SEARCH) {
                nav.navigate(Routes.SEARCH) { launchSingleTop = true }
            }
        },
        onSearch = {
            if (nav.currentDestination?.route != Routes.SEARCH) {
                nav.navigate(Routes.SEARCH) { launchSingleTop = true }
            }
        },
        onOpenSettings = { showSettings = true },
        onMainNavigate = { route ->
            viewModel.resetQuery()
            viewModel.setFilter(if (route == Routes.SEARCH) EntityType.MONSTER else null)
            scope.launch {
                searchListState.scrollToItem(0)
                itemListState.scrollToItem(0)
                monsterGridState.scrollToItem(0)
                smallMonsterGridState.scrollToItem(0)
                questListState.scrollToItem(0)
                trainingListState.scrollToItem(0)
                skillListState.scrollToItem(0)
                expandedSkillTreeId = null
                pendingSkillFocusId = null
            }
            nav.navigate(route) {
                popUpTo(nav.graph.findStartDestination().id) { inclusive = false }
                launchSingleTop = true
                restoreState = false
            }
        },
        snackbar = snackbar
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    data = viewModel.fixture,
                    weaponRepository = null,
                    recent = state.recent,
                    favorites = state.favorites,
                    shortcutSlots = homeShortcutSlots,
                    onShortcut = { page ->
                        viewModel.selectFieldGuideRootPage(page)
                        viewModel.resetQuery()
                        if (page == FieldGuideRootPage.WEAPONS) viewModel.weaponScreenState.selectedType = null
                        nav.navigate(Routes.SEARCH) { launchSingleTop = true }
                    },
                    onFavorites = { nav.navigate(Routes.FAVORITES) },
                    onEntity = { type, id ->
                        when (type) {
                            ReferenceEntityType.MONSTER -> nav.navigate(Routes.monster(id))
                            ReferenceEntityType.SMALL_MONSTER -> nav.navigate(Routes.smallMonster(id))
                            ReferenceEntityType.MATERIAL -> nav.navigate(Routes.material(id))
                            ReferenceEntityType.WEAPON -> nav.navigate(Routes.weapon(id))
                            else -> Unit
                        }
                    }
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    query = state.query,
                    filter = state.filter,
                    results = results,
                    listState = searchListState,
                    itemListState = itemListState,
                    monsters = viewModel.fixture.monsters,
                    smallMonsters = viewModel.fixture.smallMonsters,
                    materials = viewModel.fixture.materials,
                    quests = viewModel.fixture.quests,
                    trainingQuests = viewModel.fixture.trainingQuests,
                    weapons = viewModel.fixture.weapons,
                    weaponRepository = weaponRepository,
                    weaponRepositoryFailed = weaponRepositoryFailed,
                    onPrepareWeapons = viewModel::prepareWeaponRepository,
                    weaponScreenState = viewModel.weaponScreenState,
                    maps = MapRegistry.maps,
                    monsterGridState = monsterGridState,
                    smallMonsterGridState = smallMonsterGridState,
                    questListState = questListState,
                    trainingListState = trainingListState,
                    skills = viewModel.fixture.skillTrees,
                    decorationSkillRelations = viewModel.fixture.decorationSkillRelations,
                    skillListState = skillListState,
                    expandedSkillTreeId = expandedSkillTreeId,
                    focusSkillTreeId = pendingSkillFocusId,
                    onSkillExpanded = { expandedSkillTreeId = it },
                    onSkillFocusConsumed = { pendingSkillFocusId = null },
                    onMaterial = { nav.navigate(Routes.material(it)) },
                    displayTerminology = viewModel.fixture.displayTerminology,
                    fieldGuideSwipeEnabled = fieldGuideSwipeEnabled,
                    selectedRootPage = state.fieldGuideRootPage,
                    onFieldGuidePageSelected = { page ->
                        viewModel.selectFieldGuideRootPage(page)
                        if (page == FieldGuideRootPage.CHARM_TABLES) {
                            viewModel.resetQuery()
                        } else {
                            selectFieldGuideCategory(
                                page.entityType ?: return@SearchScreen,
                                state.query.isBlank(),
                                onFilter = viewModel::setFilter,
                                onWeapons = {
                                    viewModel.resetQuery()
                                    viewModel.setFilter(EntityType.WEAPON)
                                    viewModel.weaponScreenState.selectedType = null
                                }
                            )
                        }
                    },
                    charmTablesContent = {
                        LaunchedEffect(Unit) { viewModel.prepareCharmIndex() }
                        val charmIndex by viewModel.charmIndex.collectAsStateWithLifecycle()
                        val charmLoadFailed by viewModel.charmLoadFailed.collectAsStateWithLifecycle()
                        val savedCharmSearches by viewModel.charmSavedSearches.collectAsStateWithLifecycle()
                        CharmTablesScreen(
                            index = charmIndex,
                            skillTrees = viewModel.fixture.skillTrees,
                            currentTable = state.currentCharmTable,
                            loadingFailed = charmLoadFailed,
                            identifyWorkingState = state.charmIdentifyWorkingState,
                            savedSearches = savedCharmSearches,
                            onUpdateIdentifyWorkingState = viewModel::updateCharmIdentifyWorkingState,
                            onSaveCurrentTable = viewModel::setCurrentCharmTable,
                            onSaveSearch = viewModel::saveCharmSearch,
                            onDeleteSearch = viewModel::deleteCharmSearch
                        )
                    },
                    questProgression = viewModel.questProgression,
                    keyQuestsOnly = keyQuestsOnly,
                    onKeyQuestsOnly = { keyQuestsOnly = it },
                    questRankFilter = questRankFilter,
                    questStarFilters = questStarFilters,
                    questCategoryFilter = questCategoryFilter,
                    onQuestFilters = { next ->
                        questCategoryFilterName = next.category.name
                        questRankFilterName = next.rank.name
                        questStarFilterCsv = next.stars.sorted().joinToString(",")
                        scope.launch { questListState.scrollToItem(0) }
                    },
                    onFilter = { filter ->
                        pendingSkillFocusId = null
                        expandedSkillTreeId = null
                        viewModel.setFilter(filter)
                    },
                    // Keep the accepted type chooser as the empty-query Weapons entry point;
                    // typed queries stay in the global result list and can deep-link by ID.
                    onWeapons = {
                        viewModel.resetQuery()
                        viewModel.setFilter(EntityType.WEAPON)
                        viewModel.weaponScreenState.selectedType = null
                    },
                    onWeaponType = { type ->
                        viewModel.weaponScreenState.selectedType = null
                        nav.navigate(Routes.weaponType(type))
                    },
                    onResult = { result ->
                        when (result.type) {
                            EntityType.MATERIAL -> nav.navigate(Routes.material(result.id))
                            EntityType.MONSTER -> nav.navigate(Routes.monster(result.id))
                            EntityType.SMALL_MONSTER -> nav.navigate(Routes.smallMonster(result.id))
                            EntityType.QUEST -> Unit
                            EntityType.TRAINING -> nav.navigate(Routes.training(result.id))
                            EntityType.MAP -> Unit
                            EntityType.WEAPON -> nav.navigate(Routes.weapon(result.id))
                            EntityType.SKILL -> {
                                viewModel.resetQuery()
                                viewModel.setFilter(EntityType.SKILL)
                                pendingSkillFocusId = result.id
                            }
                        }
                    },
                    onMap = { nav.navigate(Routes.map(it.mapId)) },
                    onTraining = { nav.navigate(Routes.training(it.id)) }
                )
            }
            composable(Routes.WEAPONS) {
                LaunchedEffect(Unit) { viewModel.prepareWeaponRepository() }
                if (weaponRepository == null) FirstUseLoadingContent("Preparing weapon guide…", isError = weaponRepositoryFailed)
                else WeaponsScreen(
                    repository = checkNotNull(weaponRepository),
                    screenState = viewModel.weaponScreenState,
                    onItem = { material -> nav.navigate(Routes.material(material.id)) },
                    isFavorite = { id -> state.favorites.any { it.type == ReferenceEntityType.WEAPON && it.entityId == id } },
                    onFavorite = { id -> viewModel.toggleFavorite(ReferenceEntityType.WEAPON, id) },
                    onWeaponOpened = { id -> viewModel.recordOpened(ReferenceEntityType.WEAPON, id) }
                )
            }
            composable(
                route = Routes.WEAPON_TYPE,
                arguments = listOf(navArgument("type") { type = NavType.StringType })
            ) { entry ->
                val type = entry.arguments?.getString("type")
                LaunchedEffect(type) { viewModel.prepareWeaponRepository() }
                if (type in WeaponRepository.PRODUCTION_WEAPON_TYPES && weaponRepository == null) {
                    FirstUseLoadingContent("Preparing weapon guide…", isError = weaponRepositoryFailed)
                } else if (type in WeaponRepository.PRODUCTION_WEAPON_TYPES) {
                    WeaponsScreen(
                        repository = checkNotNull(weaponRepository),
                        screenState = viewModel.weaponScreenState,
                        forcedType = type,
                        onBackFromForcedType = {
                            viewModel.weaponScreenState.selectedType = null
                            nav.popBackStack()
                        },
                        onItem = { material -> nav.navigate(Routes.material(material.id)) },
                        isFavorite = { id -> state.favorites.any { it.type == ReferenceEntityType.WEAPON && it.entityId == id } },
                        onFavorite = { id -> viewModel.toggleFavorite(ReferenceEntityType.WEAPON, id) },
                        onWeaponOpened = { id -> viewModel.recordOpened(ReferenceEntityType.WEAPON, id) }
                    )
                }
            }
            composable(Routes.WEAPON_DETAIL) { entry ->
                val id = entry.arguments?.getString("id")
                LaunchedEffect(id) { viewModel.prepareWeaponRepository() }
                val weapon = id?.let { weaponRepository?.weaponById?.get(it) }
                if (id != null && weaponRepository == null) FirstUseLoadingContent("Preparing weapon details…", isError = weaponRepositoryFailed)
                else if (weapon != null) {
                    LaunchedEffect(weapon.id) { viewModel.recordOpened(ReferenceEntityType.WEAPON, weapon.id) }
                    WeaponDeepLinkScreen(
                        weapon = weapon,
                        catalog = checkNotNull(weaponRepository).catalog(weapon.weaponType),
                        isFavorite = { selectedId -> state.favorites.any { it.type == ReferenceEntityType.WEAPON && it.entityId == selectedId } },
                        onFavorite = { selectedId -> viewModel.toggleFavorite(ReferenceEntityType.WEAPON, selectedId) },
                        onClose = { nav.popBackStack() },
                        onItem = { material -> nav.navigate(Routes.material(material.id)) },
                        onSelectWeapon = { next -> viewModel.recordOpened(ReferenceEntityType.WEAPON, next.id) }
                    )
                }
            }
            composable(Routes.MATERIAL) { entry ->
                val id = entry.arguments?.getString("id")
                val material = viewModel.fixture.materials.firstOrNull { it.id == id }
                val itemUsageIndex by viewModel.itemUsageIndexState.collectAsStateWithLifecycle()
                LaunchedEffect(material?.id) {
                    if (material != null) {
                        viewModel.prepareItemUsageIndex()
                        viewModel.prepareWeaponRepository()
                    }
                }
                if (material != null && itemUsageIndex != null && weaponRepository != null) {
                    LaunchedEffect(material.id) { viewModel.recordOpened(ReferenceEntityType.MATERIAL, material.id) }
                    MaterialScreen(
                        material = material,
                        // Sources resolve quest IDs directly; Related Quests is intentionally not projected here.
                        quests = viewModel.fixture.quests,
                        isFavorite = state.favorites.any { it.type == ReferenceEntityType.MATERIAL && it.entityId == id },
                        onBack = { nav.popBackStack() },
                        onFavorite = { viewModel.toggleFavorite(ReferenceEntityType.MATERIAL, material.id) },
                        onSmallMonster = { nav.navigate(Routes.smallMonster(it)) },
                        onMonster = { nav.navigate(Routes.monster(it)) },
                        onQuest = { nav.navigate(Routes.quest(it)) },
                        onTraining = { nav.navigate(Routes.training(it)) },
                        weaponUsages = material.gameItemId?.let(checkNotNull(weaponRepository).recipeUsageIndex::forItem).orEmpty(),
                        weaponRepository = checkNotNull(weaponRepository),
                        usageProjection = material.gameItemId?.let(checkNotNull(itemUsageIndex)::forItem),
                        onUsageFamily = { family -> nav.navigate(Routes.materialUsageFamily(material.id, family.name)) },
                        onUsageTarget = { target ->
                            when (target.targetKind) {
                                UsageTargetKind.WEAPON -> nav.navigate(Routes.weapon(target.targetId))
                                UsageTargetKind.ITEM -> target.targetId.takeIf { it != material.id }?.let { nav.navigate(Routes.material(it)) }
                                UsageTargetKind.TRAINING -> nav.navigate(Routes.training(target.targetId))
                            }
                        },
                        onWeapon = { nav.navigate(Routes.weapon(it)) },
                        onMaterial = { nav.navigate(Routes.material(it)) },
                        jewelSkillRelations = viewModel.fixture.decorationSkillRelations,
                        skillTrees = viewModel.fixture.skillTrees,
                        onSkill = { skillId ->
                            viewModel.resetQuery()
                            viewModel.setFilter(EntityType.SKILL)
                            pendingSkillFocusId = skillId
                            nav.navigate(Routes.SEARCH) { launchSingleTop = true }
                        },
                        materialIdForGameItem = { gameItemId -> viewModel.fixture.materials.firstOrNull { it.gameItemId == gameItemId }?.id },
                        onShowMap = { mapId, gameItemId, rank ->
                            nav.navigate(Routes.map(mapId, gameItemId, rank))
                        }
                    )
                } else if (material != null) FirstUseLoadingContent(
                    "Preparing item sources…",
                    isError = itemUsageIndexFailed || weaponRepositoryFailed
                )
            }
            composable(
                Routes.QUEST,
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val id = entry.arguments?.getString("id")
                viewModel.fixture.quests.firstOrNull { it.id == id }?.let { quest ->
                    QuestDetailScreen(quest = quest, onBack = nav::popBackStack)
                }
            }
            composable(Routes.MONSTER) { entry ->
                val id = entry.arguments?.getString("id")
                val monster = viewModel.fixture.monsters.firstOrNull { it.id == id }
                if (monster != null) {
                    LaunchedEffect(monster.id) { viewModel.recordOpened(ReferenceEntityType.MONSTER, monster.id) }
                    val rewardContextName = (monsterRewardContexts[monster.id]
                        ?: monster.rewards.availableContexts().firstOrNull())?.name ?: RewardContext.LOW.name
                    val rewardFilter = monsterRewardFilters[monster.id] ?: MonsterRewardFilter.ALL
                    val rewardStateKey = "${monster.id}|$rewardContextName|${rewardFilter.name}"
                    val rewardListState = monsterRewardListStates.getOrPut(rewardStateKey) { LazyListState() }
                    MonsterScreen(
                        monster = monster,
                        quests = viewModel.fixture.quests.filter { it.id in monster.questIds },
                        trainingQuests = viewModel.fixture.trainingQuests.filter { it.id in monster.trainingQuestIds },
                        materials = viewModel.fixture.materials,
                        selectedTab = monsterTabs[monster.id] ?: 0,
                        isFavorite = state.favorites.any { it.type == ReferenceEntityType.MONSTER && it.entityId == id },
                        onBack = nav::popBackStack,
                        onFavorite = { viewModel.toggleFavorite(ReferenceEntityType.MONSTER, monster.id) },
                        onTabChange = { monsterTabs[monster.id] = it },
                        onMaterial = { nav.navigate(Routes.material(it)) },
                        onTraining = { nav.navigate(Routes.training(it)) },
                        selectedRewardContext = monsterRewardContexts[monster.id],
                        onRewardContextChange = { monsterRewardContexts[monster.id] = it },
                        selectedRewardFilter = monsterRewardFilters[monster.id],
                        onRewardFilterChange = { monsterRewardFilters[monster.id] = it },
                        selectedRewardListState = rewardListState
                    )
                }
            }
            composable(Routes.MATERIAL_USAGE_FAMILY) { entry ->
                val materialId = entry.arguments?.getString("id")
                val family = entry.arguments?.getString("family")?.let { name ->
                    ItemUsageFamily.entries.firstOrNull { it.name == name }
                }
                val material = viewModel.fixture.materials.firstOrNull { it.id == materialId }
                val itemUsageIndex by viewModel.itemUsageIndexState.collectAsStateWithLifecycle()
                LaunchedEffect(material?.id) {
                    if (material != null) {
                        viewModel.prepareItemUsageIndex()
                        viewModel.prepareWeaponRepository()
                    }
                }
                val projection = material?.gameItemId?.let { gameItemId -> itemUsageIndex?.forItem(gameItemId) }
                val familyProjection = projection?.families?.firstOrNull { it.family == family }
                if (material != null && itemUsageIndex != null && weaponRepository != null && familyProjection != null) {
                    UsageFamilyScreen(
                        material = material,
                        family = familyProjection,
                        weaponRepository = checkNotNull(weaponRepository),
                        onBack = nav::popBackStack,
                        onTarget = { target ->
                            when (target.targetKind) {
                                UsageTargetKind.WEAPON -> nav.navigate(Routes.weapon(target.targetId))
                                UsageTargetKind.ITEM -> target.targetId.takeIf { it != material.id }?.let { nav.navigate(Routes.material(it)) }
                                UsageTargetKind.TRAINING -> nav.navigate(Routes.training(target.targetId))
                            }
                        }
                    )
                } else if (material != null && (itemUsageIndex == null || weaponRepository == null)) FirstUseLoadingContent(
                    "Preparing item sources…", isError = itemUsageIndexFailed || weaponRepositoryFailed
                )
            }
            composable(Routes.TRAINING) { entry ->
                val id = entry.arguments?.getString("id")
                val training = viewModel.fixture.trainingQuests.firstOrNull { it.id == id }
                if (training != null) {
                    TrainingDetailScreen(
                        training = training,
                        monsters = viewModel.fixture.monsters,
                        smallMonsters = viewModel.fixture.smallMonsters,
                        items = viewModel.fixture.materials,
                        weapons = viewModel.fixture.weapons,
                        displayTerminology = viewModel.fixture.displayTerminology,
                        onBack = nav::popBackStack,
                        onItem = { nav.navigate(Routes.material(it)) },
                        onWeapon = { nav.navigate(Routes.weapon(it)) },
                        skills = viewModel.fixture.skillTrees,
                        onSkill = { skillId ->
                            viewModel.resetQuery()
                            viewModel.setFilter(EntityType.SKILL)
                            pendingSkillFocusId = skillId
                            nav.navigate(Routes.SEARCH) { launchSingleTop = true }
                        }
                    )
                }
            }
            composable(Routes.SMALL_MONSTER) { entry ->
                val id = entry.arguments?.getString("id")
                val smallMonster = viewModel.fixture.smallMonsters.firstOrNull { it.id == id }
                if (smallMonster != null) {
                    LaunchedEffect(smallMonster.id) {
                        viewModel.recordOpened(ReferenceEntityType.SMALL_MONSTER, smallMonster.id)
                    }
                    SmallMonsterScreen(
                        smallMonster = smallMonster,
                        materials = viewModel.fixture.materials,
                        quests = viewModel.fixture.quests.filter { it.id in smallMonster.relatedQuestIds },
                        selectedContext = smallMonsterRewardContexts[smallMonster.id],
                        onContextChange = { smallMonsterRewardContexts[smallMonster.id] = it },
                        isFavorite = state.favorites.any {
                            it.type == ReferenceEntityType.SMALL_MONSTER && it.entityId == id
                        },
                        onFavorite = {
                            viewModel.toggleFavorite(ReferenceEntityType.SMALL_MONSTER, smallMonster.id)
                        },
                        onBack = nav::popBackStack,
                        onMaterial = { nav.navigate(Routes.material(it)) }
                    )
                }
            }
            composable(
                Routes.MAP,
                arguments = listOf(
                    navArgument("focusItemId") { type = NavType.IntType; defaultValue = -1 },
                    navArgument("rank") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val map = entry.arguments?.getString("id")?.let(MapRegistry::resolve)
                val fieldIndex by viewModel.fieldIndexState.collectAsStateWithLifecycle()
                val fieldIndexFailed by viewModel.fieldIndexFailed.collectAsStateWithLifecycle()
                val focusedItemId = entry.arguments?.getInt("focusItemId", -1)?.takeIf { it >= 0 }
                val initialRank = entry.arguments?.getString("rank")?.let { name ->
                    RewardContext.entries.firstOrNull { it.name == name }
                }
                LaunchedEffect(map?.mapId) { if (map != null) viewModel.prepareFieldIndex() }
                if (map != null && fieldIndex != null) MapDetailScreen(
                    map = map,
                    fieldIndex = checkNotNull(fieldIndex),
                    materials = viewModel.fixture.materials,
                    onBack = nav::popBackStack,
                    onClearFocus = { nav.navigate(Routes.map(map.mapId)) { launchSingleTop = true } },
                    focusedGameItemId = focusedItemId,
                    initialRankContext = initialRank,
                    onItem = { nav.navigate(Routes.material(it)) }
                ) else if (map != null) FirstUseLoadingContent(
                    message = if (fieldIndexFailed) "Unable to prepare map data." else "Preparing map…"
                )
            }
            composable(Routes.MATERIAL_USED_IN_WEAPONS) { entry ->
                val id = entry.arguments?.getString("id")
                val material = viewModel.fixture.materials.firstOrNull { it.id == id }
                val itemUsageIndex by viewModel.itemUsageIndexState.collectAsStateWithLifecycle()
                LaunchedEffect(material?.id) {
                    if (material != null) {
                        viewModel.prepareItemUsageIndex()
                        viewModel.prepareWeaponRepository()
                    }
                }
                val family = material?.gameItemId?.let { gameItemId -> itemUsageIndex?.forItem(gameItemId) }?.families
                    ?.firstOrNull { it.family == ItemUsageFamily.WEAPONS }
                if (material != null && itemUsageIndex != null && weaponRepository != null && family != null) {
                    UsageFamilyScreen(
                        material = material,
                        family = family,
                        weaponRepository = checkNotNull(weaponRepository),
                        onBack = nav::popBackStack,
                        onTarget = { target ->
                            if (target.targetKind == UsageTargetKind.WEAPON) nav.navigate(Routes.weapon(target.targetId))
                        }
                    )
                } else if (material != null && (itemUsageIndex == null || weaponRepository == null)) FirstUseLoadingContent(
                    "Preparing item sources…", isError = itemUsageIndexFailed || weaponRepositoryFailed
                )
            }
            composable(Routes.FAVORITES) {
                FavoritesScreen(
                    favorites = state.favorites,
                    data = viewModel.fixture,
                    weaponRepository = null,
                    onEntity = { type, id ->
                        when (type) {
                            ReferenceEntityType.MONSTER -> nav.navigate(Routes.monster(id))
                            ReferenceEntityType.SMALL_MONSTER -> nav.navigate(Routes.smallMonster(id))
                            ReferenceEntityType.MATERIAL -> nav.navigate(Routes.material(id))
                            ReferenceEntityType.WEAPON -> nav.navigate(Routes.weapon(id))
                            else -> Unit
                        }
                    }
                )
            }
        }
    }
    if (showSettings) {
        UiSettingsDialog(
            uiScaleStep = uiScaleStep,
            onScaleStepChange = onUiScaleStepChange,
            fieldGuideSwipeEnabled = fieldGuideSwipeEnabled,
            onFieldGuideSwipeEnabledChange = onFieldGuideSwipeEnabledChange,
            screenSaverTimeoutMinutes = screenSaverTimeoutMinutes,
            screenSaverLastDurationMinutes = screenSaverLastDurationMinutes,
            onScreenSaverTimeoutMinutesChange = onScreenSaverTimeoutMinutesChange,
            homeShortcutSlots = homeShortcutSlots,
            onHomeShortcutSlotsChange = onHomeShortcutSlotsChange,
            onDismiss = { showSettings = false },
            onAbout = {
                showSettings = false
                showAbout = true
            }
        )
    }
    if (showAbout) AboutDialog(onDismiss = { showAbout = false })
    }
}

private data class NavItem(val route: String, @param:StringRes val titleRes: Int, val icon: ImageVector)
private val navItems = listOf(
    NavItem(Routes.HOME, R.string.nav_home, Icons.Default.Home),
    NavItem(Routes.SEARCH, R.string.nav_field_guide, Icons.AutoMirrored.Filled.MenuBook),
    NavItem(Routes.FAVORITES, R.string.nav_favorites, Icons.Default.Star)
)

@Composable
private fun AppShell(
    nav: NavHostController,
    query: String,
    queryResetKey: Any = Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onMainNavigate: (String) -> Unit,
    snackbar: SnackbarHostState,
    content: @Composable (PaddingValues) -> Unit
) {
    val entry by nav.currentBackStackEntryAsState()
    val selectedRoute = entry?.destination?.route ?: Routes.HOME
    if (selectedRoute == Routes.MONSTER || selectedRoute == Routes.SMALL_MONSTER || selectedRoute == Routes.MAP || selectedRoute == Routes.WEAPON_DETAIL || selectedRoute == Routes.WEAPON_TYPE || selectedRoute == Routes.TRAINING) {
        DetailShell(selectedRoute, onMainNavigate, snackbar, content)
    } else {
        ShellFrame(
            selectedRoute = selectedRoute,
            query = query,
            queryResetKey = queryResetKey,
            onQueryChange = onQueryChange,
            onSearch = onSearch,
            onOpenSettings = onOpenSettings,
            onNavigate = onMainNavigate,
            snackbar = snackbar,
            content = content
        )
    }
}

@Composable
internal fun DetailShell(
    selectedRoute: String,
    onNavigate: (String) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = Modifier.gamePanel(GamePanel.Backdrop),
        containerColor = if (LocalGameUi.current) Color.Transparent else AppColors.Night,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { AppBottomBar(selectedRoute, onNavigate) },
        content = content
    )
}

@Composable
internal fun ShellFrame(
    selectedRoute: String,
    query: String,
    queryResetKey: Any = Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onNavigate: (String) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    onOpenSettings: () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = Modifier.gamePanel(GamePanel.Backdrop),
        containerColor = if (LocalGameUi.current) Color.Transparent else AppColors.Night,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AppTopBar(
                query = if (selectedRoute == Routes.SEARCH) query else "",
                queryResetKey = queryResetKey,
                onQueryChange = onQueryChange,
                onSearch = onSearch,
                onOpenSettings = onOpenSettings
            )
        },
        bottomBar = {
            AppBottomBar(selectedRoute = selectedRoute, onNavigate = onNavigate)
        },
        content = content
    )
}

@Composable
private fun AppTopBar(
    query: String,
    queryResetKey: Any,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top)).gamePanel(GamePanel.Bar),
        color = if (LocalGameUi.current) Color.Transparent else AppColors.NightRaised,
        shadowElevation = if (LocalGameUi.current) 0.dp else 5.dp
    ) {
        val profile = LocalAppWindowLayout.current.profile
        val compactPortrait = monsterRewardRowsStacked(profile)
        if (compactPortrait) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_title), color = AppColors.Gold, style = AppType.AppTitle, maxLines = 1)
                        Text(stringResource(R.string.app_subtitle), color = AppColors.ParchmentDeep, style = AppType.Metadata, maxLines = 1)
                    }
                    SettingsButton(onOpenSettings, Modifier.testTag("settings-button"))
                }
                SearchField(query, onQueryChange, onSearch, Modifier.fillMaxWidth(), queryResetKey)
            }
        } else {
        Row(
            Modifier.fillMaxWidth().height(76.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val compactLandscape = profile == AppLayoutProfile.COMPACT_LANDSCAPE
            Column(Modifier.width(if (compactLandscape) 104.dp else 138.dp)) {
                Text(stringResource(R.string.app_title), color = AppColors.Gold, style = AppType.AppTitle, maxLines = 1)
                Text(stringResource(R.string.app_subtitle), color = AppColors.ParchmentDeep, style = AppType.Metadata, maxLines = 1)
            }
            SettingsButton(onOpenSettings, Modifier.testTag("settings-button"))
            Spacer(Modifier.width(6.dp))
            SearchField(
                value = query,
                onValueChange = onQueryChange,
                onFocus = onSearch,
                modifier = Modifier.weight(1f),
                externalResetKey = queryResetKey
            )
        }
        }
    }
}

private val HeaderControlSize = 56.dp
private val HeaderOutline = AppColors.ParchmentDeep.copy(alpha = .55f)

@Composable
private fun SettingsButton(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onOpenSettings,
        modifier = modifier.size(HeaderControlSize).border(1.dp, HeaderOutline, CircleShape)
    ) {
        Icon(Icons.Default.Settings, stringResource(R.string.settings_title), tint = AppColors.Gold, modifier = Modifier.size(22.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UiSettingsDialog(
    uiScaleStep: Int,
    onScaleStepChange: (Int) -> Unit,
    homeShortcutSlots: List<String?>,
    onHomeShortcutSlotsChange: (List<String?>) -> Unit,
    fieldGuideSwipeEnabled: Boolean,
    onFieldGuideSwipeEnabledChange: (Boolean) -> Unit,
    screenSaverTimeoutMinutes: Int,
    screenSaverLastDurationMinutes: Int,
    onScreenSaverTimeoutMinutesChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onAbout: () -> Unit
) {
    var selectedStep by remember(uiScaleStep) {
        mutableIntStateOf(uiScaleStep.coerceIn(UI_SCALE_MIN_STEP, UI_SCALE_MAX_STEP))
    }
    val scaleStep = selectedStep
    val percentage = 80 + scaleStep * 5
    val scaleLabel = "${percentage / 100}.${(percentage % 100).toString().padStart(2, '0')}"
    val compactPortrait = LocalAppWindowLayout.current.profile == AppLayoutProfile.COMPACT_PORTRAIT
    var expandedShortcutSlot by remember { mutableIntStateOf(-1) }
    var homeShortcutsExpanded by remember { mutableStateOf(false) }
    var durationMenuExpanded by remember { mutableStateOf(false) }
    val normalizedShortcutSlots = remember(homeShortcutSlots) { normalizeHomeShortcutSlots(homeShortcutSlots) }

    BackHandler(onBack = onDismiss)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = .64f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        ParchmentSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (compactPortrait) 600.dp else 420.dp)
                .padding(if (compactPortrait) 8.dp else 24.dp)
                .heightIn(max = maxHeight - if (compactPortrait) 16.dp else 48.dp)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = CutCornerShape(topEnd = 20.dp),
            contentColor = AppColors.Ink,
            border = BorderStroke(2.dp, AppColors.Gold.copy(alpha = .8f)),
            shadowElevation = 12.dp
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("settings-content").padding(horizontal = 22.dp, vertical = 18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, null, tint = AppColors.Crimson)
                    Text(
                        stringResource(R.string.settings_title),
                        modifier = Modifier.weight(1f).padding(start = 10.dp),
                        style = AppType.SectionTitle,
                        color = AppColors.Ink
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("settings-close")) {
                        Icon(Icons.Default.Close, stringResource(R.string.action_close), tint = AppColors.Ink)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.settings_interface_scale),
                        modifier = Modifier.weight(1f),
                        style = AppType.CardTitle,
                        color = AppColors.Ink
                    )
                    Text(
                        scaleLabel,
                        style = AppType.CardTitle.copy(fontWeight = FontWeight.Bold),
                        color = AppColors.Crimson,
                        modifier = Modifier.testTag("settings-scale-value")
                    )
                }
                Text(
                    stringResource(R.string.settings_scale_description),
                    modifier = Modifier.padding(top = 4.dp),
                    style = AppType.Metadata,
                    color = AppColors.Ink.copy(alpha = .72f)
                )
                Slider(
                    value = scaleStep.toFloat(),
                    onValueChange = {
                        val nextStep = it.roundToInt().coerceIn(UI_SCALE_MIN_STEP, UI_SCALE_MAX_STEP)
                        selectedStep = nextStep
                        onScaleStepChange(nextStep)
                    },
                    valueRange = UI_SCALE_MIN_STEP.toFloat()..UI_SCALE_MAX_STEP.toFloat(),
                    steps = UI_SCALE_MAX_STEP - UI_SCALE_MIN_STEP - 1,
                    modifier = Modifier.fillMaxWidth().testTag("ui-scale-slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = AppColors.Crimson,
                        activeTrackColor = AppColors.Crimson,
                        inactiveTrackColor = AppColors.Gold.copy(alpha = .6f),
                        activeTickColor = AppColors.Parchment,
                        inactiveTickColor = AppColors.Ink.copy(alpha = .72f)
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("0.80", style = AppType.Metadata, color = AppColors.Ink.copy(alpha = .72f))
                    Text("1.10", style = AppType.Metadata, color = AppColors.Ink.copy(alpha = .72f))
                }
                TextButton(
                    onClick = { homeShortcutsExpanded = !homeShortcutsExpanded; expandedShortcutSlot = -1 },
                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp).testTag("home-shortcuts-toggle"),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
                ) {
                    Text("Customize Home shortcuts", modifier = Modifier.weight(1f), style = AppType.CardTitle, color = AppColors.Ink)
                    Icon(if (homeShortcutsExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (homeShortcutsExpanded) "Collapse Home shortcuts" else "Expand Home shortcuts",
                        tint = AppColors.Crimson)
                }
                if (homeShortcutsExpanded) {
                    repeat(HOME_SHORTCUT_SLOT_COUNT) { slotIndex ->
                        val selectedId = normalizedShortcutSlots[slotIndex]
                        val selectedPage = fieldGuideShortcutChoices.firstOrNull { it.id == selectedId }
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp).testTag("home-shortcut-slot-row-${slotIndex + 1}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Slot ${slotIndex + 1}", Modifier.width(58.dp), style = AppType.Metadata, color = AppColors.Ink)
                            Box(Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { expandedShortcutSlot = slotIndex },
                                    modifier = Modifier.fillMaxWidth().testTag("home-shortcut-slot-${slotIndex + 1}"),
                                    shape = AppDimens.ButtonShape,
                                    border = BorderStroke(1.dp, PaperControls.outline),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(selectedPage?.displayLabel() ?: "None", color = AppColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.weight(1f))
                                    Icon(Icons.Default.ExpandMore, null, tint = AppColors.Crimson, modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(
                                    expanded = expandedShortcutSlot == slotIndex,
                                    onDismissRequest = { expandedShortcutSlot = -1 },
                                    modifier = Modifier.heightIn(max = 360.dp)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("None") },
                                        onClick = {
                                            onHomeShortcutSlotsChange(selectHomeShortcut(normalizedShortcutSlots, slotIndex, null))
                                            expandedShortcutSlot = -1
                                        },
                                        modifier = Modifier.testTag("home-shortcut-option-${slotIndex + 1}-none")
                                    )
                                    fieldGuideShortcutChoices.forEach { page ->
                                        val usedInOtherSlot = normalizedShortcutSlots.indices.any {
                                            it != slotIndex && normalizedShortcutSlots[it] == page.id
                                        }
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (usedInOtherSlot) "${page.displayLabel()} · already in another slot" else page.displayLabel(),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            enabled = !usedInOtherSlot,
                                            onClick = {
                                                onHomeShortcutSlotsChange(selectHomeShortcut(normalizedShortcutSlots, slotIndex, page.id))
                                                expandedShortcutSlot = -1
                                            },
                                            modifier = Modifier.testTag("home-shortcut-option-${slotIndex + 1}-${page.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.settings_field_guide_swipe),
                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                        style = AppType.CardTitle,
                        color = AppColors.Ink
                    )
                    Switch(
                        checked = fieldGuideSwipeEnabled,
                        onCheckedChange = onFieldGuideSwipeEnabledChange,
                        modifier = Modifier.testTag("field-guide-swipe-toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AppColors.Parchment,
                            checkedTrackColor = AppColors.Crimson,
                            uncheckedThumbColor = AppColors.Parchment,
                            uncheckedTrackColor = AppColors.Ink.copy(alpha = .35f)
                        )
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.settings_game_ui), Modifier.weight(1f),
                        style = AppType.CardTitle, color = AppColors.Ink)
                    Switch(
                        checked = LocalGameUi.current,
                        onCheckedChange = LocalSetGameUi.current,
                        modifier = Modifier.testTag("game-ui-toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AppColors.Parchment,
                            checkedTrackColor = AppColors.Crimson,
                            uncheckedThumbColor = AppColors.Parchment,
                            uncheckedTrackColor = AppColors.Ink.copy(alpha = .35f)
                        )
                    )
                }
                if (LocalGameUi.current) GamePalettePicker()
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 5.dp)) {
                        Text(
                            stringResource(R.string.settings_oled_screen_saver),
                            style = AppType.CardTitle,
                            color = AppColors.Ink
                        )
                        Text(
                            stringResource(R.string.settings_oled_screen_saver_description),
                            style = AppType.Metadata,
                            color = AppColors.Ink.copy(alpha = .72f)
                        )
                    }
                    Box {
                    OutlinedButton(
                        onClick = { durationMenuExpanded = true },
                        enabled = screenSaverTimeoutMinutes > 0,
                        modifier = Modifier.height(32.dp).testTag("oled-duration-selector"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        colors = PaperControls.selectorColors(),
                        border = BorderStroke(1.dp, PaperControls.outline)
                    ) {
                        Text(oledScreenSaverTimeoutLabel(if (screenSaverTimeoutMinutes > 0) screenSaverTimeoutMinutes else screenSaverLastDurationMinutes), style = AppType.Metadata.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), maxLines = 1)
                        Icon(Icons.Default.ExpandMore, null, modifier = Modifier.size(17.dp))
                    }
                    DropdownMenu(expanded = durationMenuExpanded && screenSaverTimeoutMinutes > 0, onDismissRequest = { durationMenuExpanded = false }) {
                        OLED_SCREEN_SAVER_TIMEOUT_OPTIONS.filter { it > 0 }.forEach { minutes ->
                            DropdownMenuItem(
                                text = { Text(oledScreenSaverTimeoutLabel(minutes)) },
                                onClick = { onScreenSaverTimeoutMinutesChange(minutes); durationMenuExpanded = false },
                                modifier = Modifier.testTag("oled-screen-saver-duration-$minutes")
                            )
                        }
                    }
                    }
                    Switch(
                        checked = screenSaverTimeoutMinutes > 0,
                        onCheckedChange = { enabled ->
                            onScreenSaverTimeoutMinutesChange(
                                if (enabled) normalizeOledScreenSaverTimeoutMinutes(screenSaverLastDurationMinutes).takeIf { it > 0 } ?: 1
                                else 0
                            )
                        },
                        modifier = Modifier.testTag("oled-screen-saver-toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AppColors.Parchment,
                            checkedTrackColor = AppColors.Crimson,
                            uncheckedThumbColor = AppColors.Parchment,
                            uncheckedTrackColor = AppColors.Ink.copy(alpha = .35f)
                        )
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onAbout, modifier = Modifier.testTag("settings-about")) {
                        Text("About", color = AppColors.Crimson, style = AppType.ButtonLabel)
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings-done"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AppColors.Crimson,
                            contentColor = AppColors.Parchment
                        ),
                        shape = AppDimens.ButtonShape
                    ) {
                        Text(stringResource(R.string.action_done), style = AppType.ButtonLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun oledScreenSaverTimeoutLabel(minutes: Int): String = when (normalizeOledScreenSaverTimeoutMinutes(minutes)) {
    1 -> stringResource(R.string.settings_oled_screen_saver_1_minute)
    2 -> stringResource(R.string.settings_oled_screen_saver_2_minutes)
    5 -> stringResource(R.string.settings_oled_screen_saver_5_minutes)
    10 -> stringResource(R.string.settings_oled_screen_saver_10_minutes)
    15 -> stringResource(R.string.settings_oled_screen_saver_15_minutes)
    else -> stringResource(R.string.settings_oled_screen_saver_off)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GamePalettePicker() {
    val selected = LocalGamePalette.current
    val select = LocalSetGamePalette.current
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().testTag("game-palette"),
            shape = AppDimens.ButtonShape,
            colors = PaperControls.selectorColors(),
            border = BorderStroke(1.dp, PaperControls.outline)
        ) {
            PaletteSample(selected)
            Text("Palette: ${selected.label}", Modifier.weight(1f), style = AppType.ButtonLabel)
            Icon(Icons.Default.ExpandMore, null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            GamePalette.entries.forEach { option ->
                DropdownMenuItem(
                    leadingIcon = { PaletteSample(option) },
                    text = { Text(option.label, color = if (option == selected) AppColors.Gold else AppColors.Parchment) },
                    onClick = { open = false; select(option) },
                    modifier = Modifier.testTag("palette-${option.name}")
                )
            }
        }
    }
}

@Composable
private fun PaletteSample(option: GamePalette) {
    Row(Modifier.padding(end = 8.dp).border(1.dp, option.trim).padding(1.dp)) {
        listOf(option.banner, option.selection, option.paper).forEach {
            Box(Modifier.width(10.dp).height(16.dp).background(it))
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier,
    externalResetKey: Any = Unit
) {
    val focusManager = LocalFocusManager.current
    SearchInputField(
        query = value,
        onQueryChange = onValueChange,
        externalResetKey = externalResetKey,
        modifier = modifier.height(HeaderControlSize).border(1.dp, HeaderOutline, CircleShape)
            .onFocusChanged { if (it.isFocused) onFocus() },
        tag = "global-search",
        textStyle = AppType.Body,
        suppressEmptyLabel = true,
        placeholder = { Text(stringResource(R.string.search_hint), style = AppType.Body, maxLines = 1) },
        leadingIcon = { Icon(Icons.Default.Search, null, tint = AppColors.Gold, modifier = Modifier.size(21.dp)) },
        trailingIcon = if (value.isNotEmpty()) {
            { clear -> IconButton(onClick = clear) { Icon(Icons.Default.Close, stringResource(R.string.action_clear), modifier = Modifier.size(20.dp)) } }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onImeAction = { focusManager.clearFocus() },
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AppColors.Gold,
            unfocusedBorderColor = Color.Transparent,
            focusedTextColor = AppColors.Parchment,
            unfocusedTextColor = AppColors.Parchment,
            focusedContainerColor = AppColors.Night,
            unfocusedContainerColor = AppColors.Night
        )
    )
}

@Composable
private fun AppBottomBar(selectedRoute: String, onNavigate: (String) -> Unit, height: androidx.compose.ui.unit.Dp = 54.dp) {
    val focusManager = LocalFocusManager.current
    val compactPortrait = LocalAppWindowLayout.current.profile == AppLayoutProfile.COMPACT_PORTRAIT
    Surface(
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)).gamePanel(GamePanel.Bar),
        color = if (LocalGameUi.current) Color.Transparent else AppColors.NightRaised,
        shadowElevation = if (LocalGameUi.current) 0.dp else 7.dp
    ) {
        Row(Modifier.fillMaxWidth().height(if (compactPortrait) 62.dp else height).testTag("bottom-navigation")) {
            navItems.forEach { item ->
                val selected = selectedRoute == item.route ||
                    (item.route == Routes.SEARCH && selectedRoute in listOf(Routes.MATERIAL, Routes.MONSTER, Routes.SMALL_MONSTER, Routes.MAP, Routes.WEAPON_TYPE, Routes.TRAINING))
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (selected) AppColors.Crimson else Color.Transparent)
                        .then(if (selected) Modifier.gamePanel(GamePanel.Selection) else Modifier)
                        .testTag("nav-${item.route}")
                        .clickable {
                            focusManager.clearFocus(force = true)
                            onNavigate(item.route)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (compactPortrait) Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            item.icon,
                            null,
                            tint = if (selected) AppColors.Gold else AppColors.ParchmentDeep,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.height(1.dp))
                        Text(
                            stringResource(item.titleRes),
                            color = if (selected) AppColors.Gold else AppColors.ParchmentDeep,
                            style = AppType.Metadata.copy(fontSize = 11.sp, lineHeight = 13.sp),
                            maxLines = 1,
                            softWrap = false
                        )
                    } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(item.icon, null, tint = if (selected) AppColors.Gold else AppColors.ParchmentDeep, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(stringResource(item.titleRes), color = if (selected) AppColors.Gold else AppColors.ParchmentDeep,
                            style = AppType.ButtonLabel, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeScreen(
    data: FixtureData,
    weaponRepository: WeaponRepository? = null,
    recent: List<RecentEntry>,
    favorites: List<FavoriteEntry>,
    shortcutSlots: List<String?> = DEFAULT_HOME_SHORTCUT_SLOTS,
    onShortcut: (FieldGuideRootPage) -> Unit,
    onFavorites: () -> Unit,
    onEntity: (ReferenceEntityType, String) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().testTag("screen-home")) {
        val density = LocalDensity.current
        val configuration = LocalConfiguration.current
        val view = LocalView.current
        val compactPortrait = LocalAppWindowLayout.current.profile == AppLayoutProfile.COMPACT_PORTRAIT
        val categoryHeight = if (compactPortrait) 48.dp else 42.dp
        val shortcutPages = remember(shortcutSlots) {
            normalizeHomeShortcutSlots(shortcutSlots).filterNotNull().mapNotNull { id ->
                fieldGuideShortcutChoices.firstOrNull { it.id == id }
            }
        }
        LaunchedEffect(maxWidth, maxHeight, view.width, view.height) {
            if (BuildConfig.DEBUG) {
                Log.d(
                    "MHP3rdHomeMetrics",
                    "windowPx=${view.rootView.width}x${view.rootView.height}, density=${density.density}, " +
                        "screenDp=${configuration.screenWidthDp}x${configuration.screenHeightDp}, " +
                        "constraints=${maxWidth.value}x${maxHeight.value}dp"
                )
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .testTag("home-content")
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (shortcutPages.isNotEmpty()) {
                val columns = if (compactPortrait) {
                    if (shortcutPages.size > 1) 2 else 1
                } else {
                    shortcutPages.size.coerceAtLeast(1)
                }
                Column(
                    Modifier.fillMaxWidth().testTag("home-shortcuts"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    shortcutPages.chunked(columns.coerceAtLeast(1)).forEach { rowPages ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            rowPages.forEach { page ->
                                CategoryButton(
                                    title = page.displayLabel(),
                                    icon = page.shortcutIcon(),
                                    color = page.accentColor(),
                                    height = categoryHeight,
                                    modifier = Modifier.weight(1f).testTag("home-shortcut-${page.id}"),
                                    onClick = { onShortcut(page) }
                                )
                            }
                        }
                    }
                }
            }
            ReferenceSection(
                title = stringResource(R.string.favorites),
                entries = favorites.take(4).mapNotNull { data.resolveReference(it.type, it.entityId, weaponRepository) },
                emptyText = stringResource(R.string.home_favorites_empty),
                modifier = Modifier.testTag("home-favorites-card"),
                accent = AppColors.Moss,
                onTitle = onFavorites,
                onEntity = onEntity
            )
            ReferenceSection(
                title = stringResource(R.string.recently_opened),
                entries = recent.take(6).mapNotNull { data.resolveReference(it.type, it.entityId, weaponRepository) },
                emptyText = stringResource(R.string.recent_empty),
                modifier = Modifier.testTag("recently-opened-card"),
                accent = AppColors.Steel,
                onEntity = onEntity
            )
        }
    }
}

@Composable
internal fun FieldGuideCategorySelector(
    selectedPage: FieldGuideRootPage,
    onSelectPage: (FieldGuideRootPage) -> Unit
) {
    val scrollState = rememberScrollState()
    val chipRequesters = remember { List(fieldGuideCategoryOrder.size) { BringIntoViewRequester() } }
    val selectedIndex = fieldGuideCategoryOrder.indexOf(selectedPage)
    LaunchedEffect(selectedPage) {
        if (selectedIndex >= 0) chipRequesters[selectedIndex].bringIntoView()
    }
    Box(
        Modifier.fillMaxWidth().padding(vertical = 9.dp)
            .testTag("field-guide-category-strip")
    ) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(scrollState).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            fieldGuideCategoryOrder.forEachIndexed { index, page ->
                val chipModifier = Modifier.bringIntoViewRequester(chipRequesters[index])
                CompactFilter(
                    page.displayLabel(),
                    page == selectedPage,
                    chipModifier.testTag("field-filter-${page.selectorTagSuffix()}"),
                    selectedColor = page.accentColor()
                ) { onSelectPage(page) }
            }
        }
    }
}

private fun FieldGuideRootPage.selectorTagSuffix(): String = when (this) {
    FieldGuideRootPage.ALL -> "all"
    FieldGuideRootPage.CHARM_TABLES -> id
    FieldGuideRootPage.WEAPONS -> "weapons"
    else -> requireNotNull(entityType).name.lowercase()
}

@Composable
private fun CategoryButton(
    title: String,
    icon: ImageVector,
    color: Color,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(height),
        color = if (LocalGameUi.current) Color.Transparent else color,
        shape = AppDimens.ButtonShape,
        border = BorderStroke(AppDimens.CardBorder, AppColors.Gold.copy(alpha = .7f))
    ) {
        Row(
            // Paint within Surface's border, excluding its extra minimum touch-target space.
            Modifier.then(if (LocalGameUi.current) Modifier.fillMaxSize() else Modifier)
                .gamePanel(GamePanel.Banner, AppDimens.ButtonShape, color).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, null, tint = AppColors.Gold, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Text(
                title,
                color = AppColors.Parchment,
                style = AppType.ButtonLabel.copy(lineHeight = 16.sp),
                maxLines = 2,
                softWrap = true
            )
        }
    }
}

@Composable
private fun FieldGuideRootPage.displayLabel(): String =
    entityType?.localizedTitle() ?: stringResource(requireNotNull(labelResource))

private fun FieldGuideRootPage.shortcutIcon(): ImageVector = when (this) {
    FieldGuideRootPage.ALL -> Icons.Default.Search
    FieldGuideRootPage.LARGE_MONSTERS -> Icons.Default.Pets
    FieldGuideRootPage.SMALL_MONSTERS -> Icons.Default.BugReport
    FieldGuideRootPage.ITEMS -> Icons.Default.Inventory2
    FieldGuideRootPage.MAPS -> Icons.Default.Map
    FieldGuideRootPage.WEAPONS -> Icons.Default.Build
    FieldGuideRootPage.SKILLS -> Icons.Default.AutoAwesome
    FieldGuideRootPage.QUESTS -> Icons.AutoMirrored.Filled.Assignment
    FieldGuideRootPage.CHARM_TABLES -> Icons.Default.Casino
    FieldGuideRootPage.TRAINING -> Icons.Default.SportsMartialArts
}

internal fun FieldGuideRootPage.accentColor(): Color = when (this) {
    FieldGuideRootPage.LARGE_MONSTERS, FieldGuideRootPage.SMALL_MONSTERS -> AppColors.Steel
    FieldGuideRootPage.ITEMS -> AppColors.Moss
    FieldGuideRootPage.CHARM_TABLES -> AppColors.Plum
    else -> AppColors.Crimson
}

private data class ResolvedReference(
    val type: ReferenceEntityType,
    val id: String,
    val name: String,
    val subtitle: String,
    val monster: Monster? = null,
    val smallMonster: SmallMonster? = null,
    val weapon: Weapon? = null,
    val gameItemId: Int? = null
)

private fun FixtureData.resolveReference(type: ReferenceEntityType, id: String, weaponRepository: WeaponRepository? = null): ResolvedReference? = when (type) {
    ReferenceEntityType.MONSTER -> monsters.firstOrNull { it.id == id }?.let {
        ResolvedReference(type, id, it.name, it.type, it)
    }
    ReferenceEntityType.SMALL_MONSTER -> smallMonsters.firstOrNull { it.id == id }?.let {
        ResolvedReference(type, id, it.name, it.monsterClass, smallMonster = it)
    }
    ReferenceEntityType.MATERIAL -> materials.firstOrNull { it.id == id }?.let {
        ResolvedReference(type, id, it.name, it.description, gameItemId = it.gameItemId)
    }
    ReferenceEntityType.WEAPON -> (weaponRepository?.weaponById?.get(id) ?: weapons.firstOrNull { it.stableWeaponId == id })?.let { weapon ->
        ResolvedReference(
            type,
            id,
            weapon.name,
            "${weaponTypeLabel(weapon.weaponType)} · R${weapon.rarity} · ${weapon.attack}",
            weapon = weapon
        )
    }
    else -> null
}

@Composable
private fun ReferenceSection(
    title: String,
    entries: List<ResolvedReference>,
    emptyText: String,
    modifier: Modifier = Modifier,
    accent: Color,
    onTitle: (() -> Unit)? = null,
    onEntity: (ReferenceEntityType, String) -> Unit
) {
    SectionCard(title, modifier.fillMaxWidth(), accent = accent, headerHeight = 29.dp, contentPadding = 6.dp) {
        if (entries.isEmpty()) {
            Text(emptyText, color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, modifier = Modifier.padding(3.dp))
        } else {
            entries.chunked(2).forEach { rowEntries ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowEntries.forEach { entry -> ReferenceItem(entry, Modifier.weight(1f), onEntity) }
                    if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                }
                if (entries.size > 2) Spacer(Modifier.height(5.dp))
            }
        }
        if (onTitle != null) {
            TextButton(onClick = onTitle, colors = PaperControls.actionColors(), modifier = Modifier.align(Alignment.End).height(30.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text(stringResource(R.string.view_all), style = AppType.ButtonLabel)
                Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun ReferenceItem(entry: ResolvedReference, modifier: Modifier, onEntity: (ReferenceEntityType, String) -> Unit) {
    Surface(
        color = AppColors.ParchmentDeep.copy(alpha = .35f),
        shape = AppDimens.ButtonShape,
        modifier = modifier.height(43.dp).clickable { onEntity(entry.type, entry.id) }.testTag("reference-${entry.type.name.lowercase()}-${entry.id}")
    ) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                entry.monster != null -> MonsterArtworkImage(entry.monster, Modifier.size(34.dp))
                entry.smallMonster != null -> SmallMonsterIconImage(entry.smallMonster, Modifier.size(34.dp))
                entry.weapon != null -> WeaponIcon(entry.weapon.weaponType, entry.weapon.rarity, Modifier.size(34.dp))
                else -> ItemIcon(entry.gameItemId, entry.name, Modifier.size(34.dp))
            }
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.name, color = AppColors.Ink, style = AppType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val typeLabel = entry.type.localizedReferenceType()
                Text(
                    if (entry.subtitle.isNotBlank()) "$typeLabel · ${entry.subtitle}" else typeLabel,
                    color = AppColors.Ink.copy(alpha = .65f),
                    style = AppType.Metadata,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReferenceEntityType.localizedReferenceType(): String = when (this) {
    ReferenceEntityType.MONSTER -> stringResource(R.string.favorite_type_monster)
    ReferenceEntityType.SMALL_MONSTER -> stringResource(R.string.favorite_type_small_monster)
    ReferenceEntityType.MATERIAL -> stringResource(R.string.favorite_type_material)
    ReferenceEntityType.WEAPON -> stringResource(R.string.favorite_type_weapon)
    ReferenceEntityType.MAP -> stringResource(R.string.favorite_type_map)
}

@Composable
internal fun AutoFitCompactText(text: String, modifier: Modifier = Modifier) {
    val minimum = 11.sp
    val maximum = 14.sp
    var size by remember(text) { mutableStateOf(maximum) }
    var fitted by remember(text) { mutableStateOf(false) }
    Text(
        text = text,
        color = AppColors.Ink,
        style = AppType.Body.copy(fontSize = size, lineHeight = (size.value + 2).sp),
        maxLines = 2,
        softWrap = true,
        overflow = TextOverflow.Clip,
        modifier = modifier.alpha(if (fitted) 1f else 0f),
        onTextLayout = { result ->
            if (result.hasVisualOverflow && size > minimum) size = (size.value - 1).sp
            else fitted = true
        }
    )
}

@Composable
internal fun FirstUseLoadingContent(message: String, isError: Boolean = false) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (isError) Text(message, color = AppColors.Crimson)
        else Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = AppColors.Gold)
            Text(message, color = AppColors.Ink)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SearchScreen(
    query: String,
    filter: EntityType?,
    results: List<SearchResult>,
    listState: LazyListState,
    itemListState: LazyListState = rememberLazyListState(),
    monsters: List<Monster> = emptyList(),
    smallMonsters: List<SmallMonster> = emptyList(),
    materials: List<Material> = emptyList(),
    quests: List<Quest> = emptyList(),
    trainingQuests: List<TrainingQuest> = emptyList(),
    weapons: List<Weapon> = emptyList(),
    weaponRepository: WeaponRepository? = null,
    weaponScreenState: WeaponScreenState? = null,
    maps: List<MapDefinition> = emptyList(),
    monsterGridState: LazyGridState = rememberLazyGridState(),
    smallMonsterGridState: LazyGridState = rememberLazyGridState(),
    questListState: LazyListState = rememberLazyListState(),
    trainingListState: LazyListState = rememberLazyListState(),
    displayTerminology: DisplayTerminology = DisplayTerminology(),
    questProgression: QuestProgressionData = QuestProgressionData.empty(),
    keyQuestsOnly: Boolean = false,
    onKeyQuestsOnly: (Boolean) -> Unit = {},
    questStarFilter: Int? = null,
    questRankFilter: QuestRankFilter = QuestRankFilter.ALL,
    questStarFilters: Set<Int> = emptySet(),
    questCategoryFilter: QuestCategoryFilter = QuestCategoryFilter.ALL,
    onQuestStarFilter: (Int?) -> Unit = {},
    onQuestCategoryFilter: (QuestCategoryFilter) -> Unit = {},
    onQuestFilters: (QuestFilterState) -> Unit = {},
    onFilter: (EntityType?) -> Unit,
    onWeapons: () -> Unit = {},
    onWeaponType: (String) -> Unit = {},
    onResult: (SearchResult) -> Unit,
    onMap: (MapDefinition) -> Unit = {},
    onTraining: (TrainingQuest) -> Unit = {},
    skills: List<SkillTree> = emptyList(),
    decorationSkillRelations: List<DecorationSkillRelation> = emptyList(),
    skillListState: LazyListState = rememberLazyListState(),
    expandedSkillTreeId: String? = null,
    focusSkillTreeId: String? = null,
    onSkillExpanded: (String?) -> Unit = {},
    onSkillFocusConsumed: () -> Unit = {},
    onMaterial: (String) -> Unit = {},
    fieldGuideSwipeEnabled: Boolean = false,
    selectedRootPage: FieldGuideRootPage = fieldGuidePageForCategory(filter),
    onFieldGuidePageSelected: ((FieldGuideRootPage) -> Unit)? = null,
    onPrepareWeapons: () -> Unit = {},
    weaponRepositoryFailed: Boolean = false,
    charmTablesContent: @Composable () -> Unit = {}
) {
    val needsResultLookups = query.isNotBlank()
    val monstersById = remember(monsters, needsResultLookups) { if (needsResultLookups) monsters.associateBy { it.id } else emptyMap() }
    val smallMonstersById = remember(smallMonsters, needsResultLookups) { if (needsResultLookups) smallMonsters.associateBy { it.id } else emptyMap() }
    val weaponsById = remember(weapons, needsResultLookups) { if (needsResultLookups) weapons.associateBy { it.stableWeaponId } else emptyMap() }
    val displayResults = remember(results, query) {
        if (query.isNotBlank()) {
            // SearchCorpus already filters small-monster names off Main; retain the
            // existing name-only / alphabetical presentation without rescanning data.
            val normalized = query.trim()
            results.filterNot { it.type == EntityType.SMALL_MONSTER } + results
                .filter { it.type == EntityType.SMALL_MONSTER && it.name.contains(normalized, ignoreCase = true) }
                .sortedBy { it.name.lowercase() }
        } else results
    }
    val itemResults = remember(results) { results.filter { it.type == EntityType.MATERIAL } }
    val selectedPage = selectedRootPage
    val firstPageTimings = remember { mutableSetOf<String>() }
    LaunchedEffect(selectedPage, query) {
        if (selectedPage == FieldGuideRootPage.WEAPONS && query.isBlank()) onPrepareWeapons()
    }
    val selectedPageIndex = fieldGuideCategoryOrder.indexOf(selectedPage).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = selectedPageIndex) { fieldGuideCategoryOrder.size }
    val pageSelection: (FieldGuideRootPage) -> Unit = onFieldGuidePageSelected ?: { page ->
        if (page != FieldGuideRootPage.CHARM_TABLES) {
            selectFieldGuideCategory(
                page.entityType,
                query.isBlank(),
                onFilter = onFilter,
                onWeapons = onWeapons
            )
        }
    }
    val latestPageSelection by rememberUpdatedState(pageSelection)
    LaunchedEffect(selectedPage) {
        val targetPage = fieldGuideCategoryOrder.indexOf(selectedPage)
        if (targetPage >= 0 && pagerState.currentPage != targetPage) pagerState.animateScrollToPage(targetPage)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { index -> fieldGuideCategoryOrder.getOrNull(index)?.let(latestPageSelection) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = AppDimens.ScreenPadding).testTag("screen-search")) {
        FieldGuideCategorySelector(selectedPage, pageSelection)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("field-guide-pager"),
            userScrollEnabled = fieldGuideSwipeAllowed(
                enabled = fieldGuideSwipeEnabled,
                page = selectedPage,
                childOwnsHorizontalGesture = selectedPage == FieldGuideRootPage.WEAPONS && weaponScreenState?.selectedType != null
            ),
            key = { fieldGuideCategoryOrder[it].id }
        ) { pageIndex ->
            val page = fieldGuideCategoryOrder[pageIndex]
            val pageComposeStart = remember(page.id) { SystemClock.elapsedRealtimeNanos() }
            SideEffect {
                if (BuildConfig.DEBUG && firstPageTimings.add(page.id)) {
                    val elapsedMs = (SystemClock.elapsedRealtimeNanos() - pageComposeStart) / 1_000_000.0
                    Log.d("MHP3rdFirstUse", "field-guide-page-first-compose ${page.id} ${"%.2f".format(java.util.Locale.US, elapsedMs)}ms")
                }
            }
            val pageFilter = page.entityType
            Box(Modifier.fillMaxSize().testTag("field-guide-page-${page.id}")) {
                if (page == FieldGuideRootPage.CHARM_TABLES) {
                    charmTablesContent()
                } else when {
                pageFilter == EntityType.WEAPON && query.isBlank() -> {
                    val preparedWeapons = weaponRepository
                    if (preparedWeapons == null) FirstUseLoadingContent("Preparing weapon guide…", isError = weaponRepositoryFailed)
                    else WeaponsScreen(
                        repository = preparedWeapons,
                        screenState = weaponScreenState ?: remember { WeaponScreenState() },
                        onTypeSelected = onWeaponType,
                        onItem = { material ->
                            onResult(SearchResult(material.id, material.name, material.description, EntityType.MATERIAL, material.aliases, material.gameItemId))
                        },
                        onWeaponOpened = {}
                    )
                }
                pageFilter == EntityType.MONSTER -> MonsterIndex(
                    monsters = filterMonsters(monsters, query),
                    totalCount = monsters.size,
                    query = query,
                    gridState = monsterGridState,
                    onMonster = { monster ->
                        onResult(SearchResult(monster.id, monster.name, monster.subtitle, EntityType.MONSTER))
                    }
                )
                pageFilter == EntityType.SMALL_MONSTER -> SmallMonsterIndex(
                    smallMonsters = filterSmallMonsters(smallMonsters, query),
                    totalCount = smallMonsters.size,
                    query = query,
                    gridState = smallMonsterGridState,
                    onSmallMonster = { monster ->
                        onResult(SearchResult(monster.id, monster.name, monster.monsterClass, EntityType.SMALL_MONSTER))
                    }
                )
                pageFilter == EntityType.MATERIAL -> ItemIndex(
                    itemResults = itemResults,
                    totalCount = itemResults.size,
                    query = query,
                    listState = itemListState,
                    onItem = onResult
                )
                pageFilter == EntityType.QUEST -> QuestBrowser(
                    quests = quests,
                    query = query,
                    selectedRank = questRankFilter,
                    selectedStars = if (questStarFilters.isNotEmpty()) questStarFilters else questStarFilter?.let { setOf(it) }.orEmpty(),
                    selectedCategory = questCategoryFilter,
                    listState = questListState,
                    monsters = monsters,
                    smallMonsters = smallMonsters,
                    displayTerminology = displayTerminology,
                    progression = questProgression,
                    keyQuestsOnly = keyQuestsOnly,
                    onKeyQuestsOnly = onKeyQuestsOnly,
                    onApplyFilters = onQuestFilters
                )
                pageFilter == EntityType.TRAINING -> TrainingBrowser(
                    trainingQuests = trainingQuests,
                    monsters = monsters,
                    smallMonsters = smallMonsters,
                    materials = materials,
                    query = query,
                    listState = trainingListState,
                    displayTerminology = displayTerminology,
                    onTraining = onTraining
                )
                pageFilter == EntityType.SKILL -> SkillsBrowser(
                    skills = skills,
                    query = query,
                    listState = skillListState,
                    expandedSkillTreeId = expandedSkillTreeId,
                    focusSkillTreeId = focusSkillTreeId,
                    onExpandedChange = onSkillExpanded,
                    onFocusConsumed = onSkillFocusConsumed,
                    decorationSkillRelations = decorationSkillRelations,
                    materials = materials,
                    onMaterial = onMaterial
                )
                pageFilter == EntityType.MAP -> MapsIndex(maps, onMap)
                query.isBlank() && page == FieldGuideRootPage.ALL -> EmptyState(Icons.Default.Search, stringResource(R.string.search_start_title), stringResource(R.string.search_start_body))
                displayResults.isEmpty() -> EmptyState(Icons.Default.SearchOff, stringResource(R.string.search_empty_title), stringResource(R.string.search_empty_body))
                else -> LazyColumn(
                    modifier = Modifier.testTag("search-results"),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    val orderedTypes = listOf(
                        EntityType.MONSTER,
                        EntityType.SMALL_MONSTER,
                        EntityType.MATERIAL,
                        EntityType.QUEST,
                        EntityType.TRAINING,
                        EntityType.WEAPON,
                        EntityType.SKILL
                    ).sortedBy { type ->
                        if (displayResults.any { it.type == type && it.name.equals(query, ignoreCase = true) }) 0 else 1
                    }
                    orderedTypes.forEach { type ->
                        val group = displayResults.filter { it.type == type }
                        if (group.isNotEmpty()) {
                            item(key = "header-$type") {
                                Text(
                                    stringResource(R.string.result_group_count, type.localizedTitle(), group.size),
                                    color = AppColors.Gold,
                                    style = AppType.SectionTitle,
                                    modifier = Modifier.padding(top = 3.dp, bottom = 1.dp)
                                )
                            }
                            items(group, key = { "${it.type}-${it.id}" }) { result ->
                                SearchResultRow(
                                    result,
                                    quests.firstOrNull { it.id == result.id },
                                    monstersById[result.id],
                                    smallMonstersById[result.id],
                                    weaponsById[result.id],
                                    trainingQuests.firstOrNull { it.id == result.id },
                                    onResult,
                                    displayTerminology
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

internal fun filterMonsters(monsters: List<Monster>, query: String): List<Monster> {
    val normalized = query.trim()
    return monsters
        .filter { normalized.isBlank() || it.name.contains(normalized, ignoreCase = true) }
        .sortedBy { it.name.lowercase() }
}

internal fun filterSmallMonsters(monsters: List<SmallMonster>, query: String): List<SmallMonster> {
    val normalized = query.trim()
    return monsters
        .filter { normalized.isBlank() || it.name.contains(normalized, ignoreCase = true) }
        .sortedBy { it.name.lowercase() }
}

internal fun monsterInitialLetters(monsters: List<Monster>): List<Char> = monsters
    .mapNotNull { it.name.trim().firstOrNull()?.uppercaseChar() }
    .distinct()
    .sorted()

internal fun firstMonsterIndexForLetter(monsters: List<Monster>, letter: Char): Int =
    monsters.indexOfFirst { it.name.trim().startsWith(letter, ignoreCase = true) }

internal fun smallMonsterInitialLetters(monsters: List<SmallMonster>): List<Char> = monsters
    .mapNotNull { it.name.trim().firstOrNull()?.uppercaseChar() }
    .distinct()
    .sorted()

internal fun firstSmallMonsterIndexForLetter(monsters: List<SmallMonster>, letter: Char): Int =
    monsters.indexOfFirst { it.name.trim().startsWith(letter, ignoreCase = true) }

internal fun itemInitialLetters(items: List<SearchResult>): List<Char> = items
    .mapNotNull { it.name.trim().firstOrNull()?.uppercaseChar() }
    .distinct()
    .sorted()

internal fun firstItemIndexForLetter(items: List<SearchResult>, letter: Char): Int =
    items.indexOfFirst { it.name.trim().startsWith(letter, ignoreCase = true) }

internal fun itemResultsForQuery(materials: List<Material>, query: String): List<SearchResult> {
    val q = query.trim()
    return materials.asSequence()
        .filter { material ->
            q.isBlank() || material.name.contains(q, ignoreCase = true) ||
                material.description.contains(q, ignoreCase = true) ||
                material.aliases.any { it.contains(q, ignoreCase = true) }
        }
        .map { material -> SearchResult(material.id, material.name, material.description, EntityType.MATERIAL, material.aliases, material.gameItemId) }
        .sortedWith(compareBy<SearchResult>(
            { !it.name.equals(q, ignoreCase = true) },
            { !it.name.startsWith(q, ignoreCase = true) },
            { it.name.lowercase() }
        ))
        .toList()
}

internal fun skillInitialLetters(skills: List<SkillTree>): List<Char> = skills
    .mapNotNull { it.displayName.trim().firstOrNull()?.uppercaseChar() }
    .distinct()
    .sorted()

internal fun firstSkillIndexForLetter(skills: List<SkillTree>, letter: Char): Int =
    skills.indexOfFirst { it.displayName.trim().startsWith(letter, ignoreCase = true) }

@Composable
internal fun MonsterIndex(
    monsters: List<Monster>,
    totalCount: Int,
    query: String,
    gridState: LazyGridState,
    onMonster: (Monster) -> Unit
) {
    Column(Modifier.fillMaxSize().testTag("monster-index")) {
        if (monsters.isEmpty()) {
            EmptyState(
                Icons.Default.SearchOff,
                stringResource(R.string.search_empty_title),
                if (query.isBlank()) stringResource(R.string.monster_index_empty_body) else stringResource(R.string.search_empty_body)
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                val letters = remember(monsters) { monsterInitialLetters(monsters) }
                val showScrubber = query.isBlank() && letters.isNotEmpty()
                val layout = LocalAppWindowLayout.current
                val columns = responsiveGridColumns(layout.widthDp - 70, layout.profile, minimumCardWidthDp = 340)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    modifier = Modifier.fillMaxSize().padding(end = if (showScrubber) 34.dp else 0.dp).testTag("monster-grid"),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    gridItems(monsters, key = { it.id }) { monster ->
                        MonsterIndexCard(monster, onMonster)
                    }
                }
                if (showScrubber) {
                    val visibleLetter by remember(monsters, gridState) {
                        derivedStateOf {
                            monsters.getOrNull(gridState.firstVisibleItemIndex)?.name?.trim()?.firstOrNull()?.uppercaseChar()
                        }
                    }
                    val scope = rememberCoroutineScope()
                    AlphabetScrubber(
                        letters = letters,
                        selectedLetter = visibleLetter,
                        onJump = { letter ->
                            firstMonsterIndexForLetter(monsters, letter).takeIf { it >= 0 }?.let { index ->
                                scope.launch { gridState.scrollToItem(index) }
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }
}

@Composable
internal fun AlphabetScrubber(
    letters: List<Char>,
    selectedLetter: Char?,
    onJump: (Char) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var scrubberHeight by remember { mutableIntStateOf(1) }
    var dragging by remember { mutableStateOf(false) }
    var dragLetter by remember { mutableStateOf<Char?>(null) }
    val latestScrubberHeight = rememberUpdatedState(scrubberHeight)
    val latestOnJump = rememberUpdatedState(onJump)
    val latestOnDraggingChange = rememberUpdatedState(onDraggingChange)
    val selected = dragLetter ?: selectedLetter ?: letters.first()
    fun jump(letter: Char) {
        dragLetter = letter
        latestOnJump.value(letter)
    }
    fun letterAt(y: Float): Char = letters[
        ((y / latestScrubberHeight.value.coerceAtLeast(1)) * letters.size)
            .toInt()
            .coerceIn(0, letters.lastIndex)
    ]

    BoxWithConstraints(modifier.fillMaxHeight().width(36.dp).padding(vertical = 5.dp)) {
        val density = LocalDensity.current
        val perLetterDp = maxHeight.value / letters.size.coerceAtLeast(1)
        val fittedSelectedSize = (perLetterDp / density.fontScale / .88f).coerceIn(11f, 15f).sp
        val fittedDefaultSize = if (fittedSelectedSize.value < 10f) fittedSelectedSize else 10.sp
        Column(
            Modifier.fillMaxSize().testTag("alphabet-scrubber")
                .onGloballyPositioned { scrubberHeight = it.size.height.coerceAtLeast(1) }
                .pointerInput(letters) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            latestOnDraggingChange.value(true)
                            jump(letterAt(offset.y))
                        },
                        onVerticalDrag = { change, _ -> change.consume(); jump(letterAt(change.position.y)) },
                        onDragEnd = { dragging = false; dragLetter = null; latestOnDraggingChange.value(false) },
                        onDragCancel = { dragging = false; dragLetter = null; latestOnDraggingChange.value(false) }
                    )
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            letters.forEach { letter ->
                Box(
                    Modifier.weight(1f).fillMaxWidth().testTag("alphabet-letter-$letter")
                        .clickable { jump(letter); dragLetter = null },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        letter.toString(),
                        color = if (letter == selected) AppColors.Gold else AppColors.ParchmentDeep,
                        style = AppType.Metadata.copy(
                            fontSize = if (letter == selected) fittedSelectedSize else fittedDefaultSize,
                            fontWeight = if (letter == selected) FontWeight.Bold else FontWeight.Normal
                        ),
                        maxLines = 1,
                        modifier = Modifier.testTag("alphabet-letter-label-$letter")
                    )
                }
            }
        }
        if (dragging) {
            Surface(
                modifier = Modifier.align(Alignment.CenterEnd).offset(x = (-42).dp).size(46.dp).testTag("alphabet-indicator"),
                shape = RoundedCornerShape(23.dp),
                color = AppColors.Crimson,
                border = BorderStroke(AppDimens.CardBorder, AppColors.Gold)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(selected.toString(), color = AppColors.Gold, style = AppType.ScreenTitle)
                }
            }
        }
    }
}

@Composable
private fun MonsterIndexCard(monster: Monster, onMonster: (Monster) -> Unit) {
    ParchmentSurface(
        Modifier
            .fillMaxWidth()
            .height(88.dp)
            .testTag("monster-card-${monster.id}")
            .clickable { onMonster(monster) }
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(76.dp)
                    .fillMaxHeight()
                    .background(AppColors.Steel.copy(alpha = .14f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = AppColors.NightRaised,
                    shape = AppDimens.ButtonShape,
                    border = BorderStroke(AppDimens.CardBorder, AppColors.Steel.copy(alpha = .8f)),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MonsterArtworkImage(monster, Modifier.fillMaxSize().padding(3.dp))
                    }
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.Center) {
                Text(
                    monster.name,
                    color = AppColors.Ink,
                    style = AppType.CardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (monster.type.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        monster.type, color = AppColors.Ink.copy(alpha = .72f),
                        style = AppType.Metadata,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.padding(end = 7.dp).size(20.dp))
        }
    }
}

@Composable
internal fun SmallMonsterIndex(
    smallMonsters: List<SmallMonster>,
    totalCount: Int,
    query: String,
    gridState: LazyGridState,
    onSmallMonster: (SmallMonster) -> Unit
) {
    Column(Modifier.fillMaxSize().testTag("small-monster-index")) {
        if (smallMonsters.isEmpty()) {
            EmptyState(
                Icons.Default.SearchOff,
                stringResource(R.string.search_empty_title),
                if (query.isBlank()) stringResource(R.string.small_monster_index_empty_body) else stringResource(R.string.search_empty_body)
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                val letters = remember(smallMonsters) { smallMonsterInitialLetters(smallMonsters) }
                val showScrubber = query.isBlank() && letters.isNotEmpty()
                val layout = LocalAppWindowLayout.current
                val columns = responsiveGridColumns(layout.widthDp - 70, layout.profile, minimumCardWidthDp = 340)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    modifier = Modifier.fillMaxSize().padding(end = if (showScrubber) 34.dp else 0.dp).testTag("small-monster-grid"),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    gridItems(smallMonsters, key = { it.id }) { monster ->
                        SmallMonsterIndexCard(monster, onSmallMonster)
                    }
                }
                if (showScrubber) {
                    val visibleLetter by remember(smallMonsters, gridState) {
                        derivedStateOf {
                            smallMonsters.getOrNull(gridState.firstVisibleItemIndex)?.name?.trim()?.firstOrNull()?.uppercaseChar()
                        }
                    }
                    val scope = rememberCoroutineScope()
                    AlphabetScrubber(
                        letters = letters,
                        selectedLetter = visibleLetter,
                        onJump = { letter ->
                            firstSmallMonsterIndexForLetter(smallMonsters, letter).takeIf { it >= 0 }?.let { index ->
                                scope.launch { gridState.scrollToItem(index) }
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ItemIndex(
    itemResults: List<SearchResult>,
    totalCount: Int,
    query: String,
    listState: LazyListState,
    onItem: (SearchResult) -> Unit
) {
    Column(Modifier.fillMaxSize().testTag("item-index")) {
        if (itemResults.isEmpty()) {
            EmptyState(
                Icons.Default.SearchOff,
                stringResource(R.string.search_empty_title),
                stringResource(R.string.search_empty_body)
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                val letters = remember(itemResults) { itemInitialLetters(itemResults) }
                val showScrubber = query.isBlank() && letters.isNotEmpty()
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(end = if (showScrubber) 34.dp else 0.dp).testTag("search-results"),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(itemResults, key = { "item-${it.id}" }) { result ->
                        SearchResultRow(result, null, null, null, null, null, onItem)
                    }
                }
                if (showScrubber) {
                    val visibleLetter by remember(itemResults, listState) {
                        derivedStateOf {
                            itemResults.getOrNull(listState.firstVisibleItemIndex)?.name?.trim()?.firstOrNull()?.uppercaseChar()
                        }
                    }
                    val scope = rememberCoroutineScope()
                    AlphabetScrubber(
                        letters = letters,
                        selectedLetter = visibleLetter,
                        onJump = { letter ->
                            firstItemIndexForLetter(itemResults, letter).takeIf { it >= 0 }?.let { index ->
                                scope.launch { listState.scrollToItem(index) }
                            }
                        },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallMonsterIndexCard(monster: SmallMonster, onSmallMonster: (SmallMonster) -> Unit) {
    ParchmentSurface(
        Modifier.fillMaxWidth().height(88.dp).testTag("small-monster-card-${monster.id}")
            .clickable { onSmallMonster(monster) }
    ) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.width(76.dp).fillMaxHeight().background(AppColors.Steel.copy(alpha = .14f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = AppColors.NightRaised,
                    shape = AppDimens.ButtonShape,
                    border = BorderStroke(AppDimens.CardBorder, AppColors.Steel.copy(alpha = .8f)),
                    modifier = Modifier.size(54.dp)
                ) {
                    SmallMonsterIconImage(monster, Modifier.fillMaxSize().padding(3.dp))
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.Center) {
                Text(monster.name, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(monster.monsterClass, color = AppColors.Ink.copy(alpha = .72f), style = AppType.Metadata, maxLines = 1)
            }
            Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.padding(end = 7.dp).size(20.dp))
        }
    }
}

@Composable
internal fun SmallMonsterIconImage(monster: SmallMonster, modifier: Modifier = Modifier) {
    when (val icon = SmallMonsterIconRegistry.resolve(monster.id)) {
        is SmallMonsterIcon.Resource -> Image(
            painter = painterResource(icon.resourceId),
            contentDescription = "${monster.name} icon",
            contentScale = ContentScale.Fit,
            modifier = modifier.testTag("small-monster-icon-${monster.id}")
        )
        SmallMonsterIcon.Placeholder -> Box(
            modifier = modifier.testTag("small-monster-icon-fallback-${monster.id}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Pets, null, tint = AppColors.Gold.copy(alpha = .82f), modifier = Modifier.fillMaxSize().padding(10.dp))
        }
    }
}

@Composable
internal fun MonsterArtworkImage(monster: Monster, modifier: Modifier = Modifier) {
    when (val artwork = MonsterArtworkRegistry.resolve(monster.id)) {
        is MonsterArtwork.Resource -> Image(
            painter = painterResource(artwork.resourceId),
            contentDescription = "${monster.name} artwork",
            contentScale = ContentScale.Fit,
            modifier = modifier.testTag("monster-artwork-${monster.id}")
        )
        MonsterArtwork.Placeholder -> Box(
            modifier = modifier.testTag("monster-artwork-fallback-${monster.id}"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Pets,
                contentDescription = null,
                tint = AppColors.Gold.copy(alpha = .82f),
                modifier = Modifier.fillMaxSize().padding(10.dp)
            )
        }
    }
}

@Composable
private fun EntityType.localizedTitle(): String = when (this) {
    EntityType.MATERIAL -> stringResource(R.string.category_materials)
    EntityType.MONSTER -> stringResource(R.string.category_large_monsters)
    EntityType.SMALL_MONSTER -> stringResource(R.string.category_small_monsters)
    EntityType.QUEST -> stringResource(R.string.category_quests)
    EntityType.TRAINING -> "Training"
    EntityType.MAP -> "Maps"
    EntityType.WEAPON -> "Weapons"
    EntityType.SKILL -> stringResource(R.string.category_skills)
}

@Composable
internal fun CompactFilter(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    selectedColor: Color = AppColors.Crimson,
    onClick: () -> Unit
) {
    AppFilterChip(text, selected, onClick, modifier, selectedColor)
}

@Composable
private fun SearchResultRow(
    result: SearchResult,
    quest: Quest?,
    monster: Monster?,
    smallMonster: SmallMonster?,
    weapon: Weapon?,
    training: TrainingQuest?,
    onClick: (SearchResult) -> Unit,
    displayTerminology: DisplayTerminology = DisplayTerminology()
) {
    val accent = when (result.type) {
        EntityType.MATERIAL -> AppColors.Moss
        EntityType.MONSTER -> AppColors.Steel
        EntityType.SMALL_MONSTER -> AppColors.Steel
        EntityType.QUEST -> AppColors.Crimson
        EntityType.TRAINING -> AppColors.Gold
        EntityType.MAP -> AppColors.Moss
        EntityType.WEAPON -> AppColors.Crimson
        EntityType.SKILL -> AppColors.Gold
    }
    // Regular Quest search rows retain their established non-navigating behavior;
    // Training rows are real deep links while preserving nested badge semantics.
    val interaction = if (result.type == EntityType.QUEST) Modifier else Modifier.clickable { onClick(result) }
    ParchmentSurface(Modifier.fillMaxWidth().testTag("result-${result.type.name.lowercase()}-${result.id}").then(interaction)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (result.type == EntityType.MATERIAL) {
                ItemIcon(result.gameItemId, result.name, Modifier.size(AppDimens.EntitySize))
            } else if (result.type == EntityType.MONSTER && monster != null) {
                MonsterArtworkImage(monster, Modifier.size(AppDimens.EntitySize))
            } else if (result.type == EntityType.SMALL_MONSTER && smallMonster != null) {
                SmallMonsterIconImage(smallMonster, Modifier.size(AppDimens.EntitySize))
            } else if (result.type == EntityType.QUEST) {
                QuestBadge(quest ?: result.asBadgeQuest())
            } else if (result.type == EntityType.TRAINING && training != null) {
                TrainingBadge(training)
            } else if (result.type == EntityType.WEAPON && weapon != null) {
                WeaponIcon(weapon.weaponType, weapon.rarity, Modifier.size(AppDimens.EntitySize))
            } else {
                EntityEmblem(result.name, accent)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    result.name,
                    color = AppColors.Ink,
                    style = AppType.CardTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (result.type == EntityType.TRAINING && training != null) {
                        displayTerminology.objectiveByStableId[training.id] ?: result.subtitle
                    } else result.subtitle,
                    color = AppColors.Ink.copy(alpha = .78f),
                    style = AppType.Metadata,
                    maxLines = 2
                )
            }
            Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
internal fun EmptyState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = AppColors.Gold, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = AppColors.Parchment, style = AppType.ScreenTitle, maxLines = 2)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = AppColors.ParchmentDeep, style = AppType.Body)
    }
}

internal fun SmallMonsterRewardContext.displayLabel(): String = when (this) {
    SmallMonsterRewardContext.LOW -> "Low Rank"
    SmallMonsterRewardContext.HIGH -> "High Rank"
    SmallMonsterRewardContext.GUILD_1_2 -> "Guild ★1–2"
}

@Composable
internal fun SmallMonsterScreen(
    smallMonster: SmallMonster,
    materials: List<Material>,
    quests: List<Quest>,
    selectedContext: SmallMonsterRewardContext?,
    onContextChange: (SmallMonsterRewardContext) -> Unit,
    isFavorite: Boolean = false,
    onFavorite: () -> Unit = {},
    onBack: () -> Unit,
    onMaterial: (String) -> Unit
) {
    val contexts = remember(smallMonster.rewards) { smallMonster.rewards.availableSmallMonsterContexts() }
    val effectiveContext = selectedContext?.takeIf { it in contexts } ?: contexts.firstOrNull()
    val rewardGroups = remember(smallMonster.rewards, effectiveContext) {
        effectiveContext?.let(smallMonster.rewards::groupForSmallMonsterDisplay).orEmpty()
    }
    val materialsByGameItemId = remember(materials) { materials.mapNotNull { item -> item.gameItemId?.let { it to item } }.toMap() }
    val listState = rememberLazyListState()

    LaunchedEffect(effectiveContext) {
        if (effectiveContext != null && selectedContext != effectiveContext) onContextChange(effectiveContext)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = AppDimens.ScreenPadding).testTag("screen-small-monster"),
        verticalArrangement = Arrangement.spacedBy(AppDimens.CardGap),
        contentPadding = PaddingValues(bottom = 12.dp)
    ) {
        item(key = "header") {
            Column(Modifier.fillMaxWidth()) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.action_back), style = AppType.ButtonLabel)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = AppColors.NightRaised,
                        shape = AppDimens.ButtonShape,
                        border = BorderStroke(AppDimens.CardBorder, AppColors.Gold),
                        modifier = Modifier.size(72.dp)
                    ) {
                        SmallMonsterIconImage(smallMonster, Modifier.fillMaxSize().padding(4.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(smallMonster.name, color = AppColors.Parchment, style = AppType.ScreenTitle, maxLines = 2)
                        Spacer(Modifier.height(3.dp))
                        Text(smallMonster.monsterClass, color = AppColors.Gold, style = AppType.Body, maxLines = 1)
                    }
                    Spacer(Modifier.width(12.dp))
                    FavoriteButton(isFavorite, onFavorite, "small-monster-favorite")
                }
            }
        }

        if (smallMonster.tips.isNotEmpty()) {
            item(key = "important-note") {
                SectionCard(stringResource(R.string.important_note), Modifier.fillMaxWidth(), accent = AppColors.Gold) {
                    smallMonster.tips.forEachIndexed { index, tip ->
                        Text(
                            tip.text,
                            color = AppColors.Ink,
                            style = AppType.Body,
                            modifier = Modifier.testTag("small-monster-tip-${tip.id}")
                        )
                        if (index != smallMonster.tips.lastIndex) Spacer(Modifier.height(7.dp))
                    }
                }
            }
        }

        if (contexts.isNotEmpty()) {
            item(key = "contexts") {
                Column(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.drops_carves), color = AppColors.Parchment, style = AppType.SectionTitle)
                    Spacer(Modifier.height(5.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        contexts.forEach { context ->
                            CompactFilter(
                                context.displayLabel(),
                                context == effectiveContext,
                                Modifier.testTag("small-reward-context-${context.name}")
                            ) { onContextChange(context) }
                        }
                    }
                }
            }
        }

        rewardGroups.forEachIndexed { groupIndex, group ->
            item(key = "reward-group-${effectiveContext?.name}-$groupIndex") {
                Text(
                    group.title,
                    color = AppColors.Gold,
                    style = AppType.ButtonLabel,
                    modifier = Modifier.fillMaxWidth().background(AppColors.NightRaised)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("small-reward-group-$groupIndex"),
                    maxLines = 2
                )
            }
            items(group.rewards, key = { it.id }) { reward ->
                val material = materialsByGameItemId[reward.gameItemId]
                ParchmentSurface(
                    Modifier.fillMaxWidth().testTag("small-reward-${reward.id}")
                        .then(if (material != null) Modifier.clickable { onMaterial(material.id) } else Modifier)
                ) {
                    Row(Modifier.padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        ItemIcon(reward.gameItemId, reward.itemName, Modifier.size(31.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(reward.itemName, color = AppColors.Ink, style = AppType.Body, modifier = Modifier.weight(1f), maxLines = 2)
                        val chance = buildString {
                            append("${reward.chancePercent}%")
                            if (reward.quantity > 1) append(" · x${reward.quantity}")
                        }
                        Text(chance, color = AppColors.Crimson, style = AppType.ButtonLabel, maxLines = 1)
                    }
                }
            }
        }

        if (quests.isNotEmpty()) {
            item(key = "related-quests-title") {
                Text(stringResource(R.string.related_quests), color = AppColors.Parchment, style = AppType.SectionTitle)
            }
            items(quests, key = { it.id }) { quest ->
                QuestRow(
                    quest,
                    emptyMap(),
                    emptyMap(),
                    modifier = Modifier.testTag("small-monster-quest-${quest.id}")
                )
            }
        }
    }
}

@Composable
internal fun FavoritesScreen(
    favorites: List<FavoriteEntry>,
    data: FixtureData,
    weaponRepository: WeaponRepository? = null,
    onEntity: (ReferenceEntityType, String) -> Unit
) {
    val resolved = favorites.mapNotNull { data.resolveReference(it.type, it.entityId, weaponRepository) }
    Column(Modifier.fillMaxSize().padding(horizontal = AppDimens.ScreenPadding).testTag("screen-favorites")) {
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.favorites), color = AppColors.Parchment, style = AppType.ScreenTitle, maxLines = 1)
                Text(stringResource(R.string.favorites_saved), color = AppColors.ParchmentDeep, style = AppType.Metadata)
            }
            Text(resolved.size.toString(), color = AppColors.Gold, style = AppType.SectionTitle)
        }
        if (resolved.isEmpty()) {
            EmptyState(Icons.Default.StarBorder, stringResource(R.string.favorites_empty_title), stringResource(R.string.favorites_empty_body))
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.testTag("favorites-list")
            ) {
                items(resolved, key = { "${it.type}-${it.id}" }) { entry ->
                    ParchmentSurface(
                        Modifier.fillMaxWidth().height(66.dp)
                            .testTag("favorite-${entry.type.name.lowercase()}-${entry.id}")
                            .clickable { onEntity(entry.type, entry.id) }
                    ) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            when {
                                entry.monster != null -> MonsterArtworkImage(entry.monster, Modifier.size(48.dp))
                                entry.smallMonster != null -> SmallMonsterIconImage(entry.smallMonster, Modifier.size(48.dp))
                                entry.weapon != null -> WeaponIcon(entry.weapon.weaponType, entry.weapon.rarity, Modifier.size(48.dp))
                                else -> ItemIcon(entry.gameItemId, entry.name, Modifier.size(48.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, color = AppColors.Ink, style = AppType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val typeLabel = entry.type.localizedReferenceType()
                                Text(
                                    if (entry.subtitle.isNotBlank()) "$typeLabel · ${entry.subtitle}" else typeLabel,
                                    color = AppColors.Ink.copy(alpha = .68f),
                                    style = AppType.Metadata,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = AppColors.Crimson, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}
