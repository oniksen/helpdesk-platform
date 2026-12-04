package presentation.list.screen.compact

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import domain.model.Tabs
import domain.model.TaskModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import presentation.list.actions.TasksPageActions
import presentation.list.effect.TasksPageEffect
import presentation.list.screen.LocalTasksPageActions
import presentation.shared.bars.AnimatedTabBar
import presentation.shared.card.TaskItemCard
import presentation.shared.errors.ListLoadErrorText
import presentation.list.state.TasksPageState
import utils.ListPosition

/** Тег списка для Compose UI-тестов пагинации. */
internal const val TASKS_LIST_TEST_TAG = "tasks_list"

/** Тег индикатора загрузки следующей страницы для Compose UI-тестов. */
internal const val TASKS_LOADING_TEST_TAG = "tasks_loading"

@Composable
internal fun TasksPageContentCompact(
    state: TasksPageState,
    effect: SharedFlow<TasksPageEffect>,
) {
    val actions = LocalTasksPageActions.current

    val pagerState = rememberPagerState(pageCount = { Tabs.entries.size })
    val coroutineScope = rememberCoroutineScope()
    val snackbarState = remember { SnackbarHostState() }

    LaunchedEffect(effect) {
        effect.collect { effect ->
            when (effect) {
                is TasksPageEffect.ShowSnackBar -> {
                    snackbarState.showSnackbar(effect.message)
                }
            }
        }
    }

    Scaffold(
        topBar = { TasksTopBar() },
        snackbarHost = {  SnackbarHost(snackbarState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Кастомный контейнер для вкладок
            AnimatedTabBar(
                modifier = Modifier,
                tabs = Tabs.entries,
                pagerState = pagerState,
                onTabSelected = { index ->
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(index)
                    }
                }
            )

            // Контент под вкладками, синхронизированный с Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { page ->
                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    when(Tabs.entries[page]) {
                        Tabs.Current -> {
                            if (!state.listCriticalError.isNullOrEmpty()) {
                                ListLoadErrorText(state.listCriticalError)
                            } else {
                                TasksList(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    list = state.currentList,
                                    hasNextPage = state.hasNextPage,
                                    selectedTaskId = state.selectedTaskId,
                                    actions = actions,
                                    onLastVisibleIndexChange = { index -> actions.changeLastVisibleIndex(index) }
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = "В разработке",
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = TextUnit(24f, TextUnitType.Sp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksTopBar() {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = "Задачи",
            )
        }
    )
}

@Composable
private fun TasksList(
    modifier: Modifier = Modifier,
    list: List<TaskModel>,
    hasNextPage: Boolean,
    selectedTaskId: Int?,
    actions: TasksPageActions,
    onLastVisibleIndexChange: (Int) -> Unit,
) {
    val listState = rememberLazyListState()

    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .distinctUntilChanged()
            .collect { index ->
                index?.let { onLastVisibleIndexChange(it) }
            }
    }

    LazyColumn(
        modifier = modifier.testTag(TASKS_LIST_TEST_TAG),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        state = listState,
    ) {
        itemsIndexed(items = list) { index, taskModel  ->
            TaskItemCard(
                data = taskModel,
                listPosition = when (index) {
                    0 -> ListPosition.First
                    list.lastIndex -> ListPosition.Last
                    else -> ListPosition.Middle
                },
                selected = taskModel.id == selectedTaskId?.toLong(),
                onClick = { actions.openDetailsPage(taskModel.id.toInt()) },
            )
        }
        if (!hasNextPage) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    text = "Конец списка",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.outline,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        } else {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularWavyProgressIndicator(
                        modifier = Modifier
                            .size(24.dp)
                            .testTag(TASKS_LOADING_TEST_TAG),
                    )
                }
            }
        }
    }
}
