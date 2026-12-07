package presentation.list.screen.expanded

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import domain.model.Tabs
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import presentation.list.actions.TasksPageActions
import presentation.list.effect.TasksPageEffect
import presentation.list.screen.LocalTasksPageActions
import presentation.list.state.TasksPageState
import presentation.shared.TasksGrid
import presentation.shared.bars.AnimatedTabBar
import presentation.shared.errors.ListLoadErrorText

@Composable
internal fun TasksPageContentExpanded(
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
                is TasksPageEffect.ShowSnackBar -> snackbarState.showSnackbar(effect.message)
            }
        }
    }

    Scaffold(
        topBar = { TasksTopBar() },
        snackbarHost = { SnackbarHost(snackbarState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            TasksTabBar(pagerState) { index ->
                coroutineScope.launch { pagerState.animateScrollToPage(index) }
            }
            TasksPager(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                state = state,
                pagerState = pagerState,
                actions = actions,
            )
        }
    }
}

@Composable
private fun TasksTopBar() {
    CenterAlignedTopAppBar(
        title = { Text(text = "Задачи") },
    )
}

@Composable
private fun TasksTabBar(
    pagerState: PagerState,
    onTabSelected: (Int) -> Unit,
) {
    AnimatedTabBar(
        modifier = Modifier,
        tabs = Tabs.entries,
        pagerState = pagerState,
        onTabSelected = onTabSelected,
    )
}

@Composable
private fun TasksPager(
    modifier: Modifier = Modifier,
    state: TasksPageState,
    pagerState: PagerState,
    actions: TasksPageActions,
) {
    HorizontalPager(
        state = pagerState,
        modifier = modifier,
    ) { page ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            when (Tabs.entries[page]) {
                Tabs.Current -> TasksCurrentTab(state = state, actions = actions)
                else -> DevelopmentTab()
            }
        }
    }
}

@Composable
private fun TasksCurrentTab(
    state: TasksPageState,
    actions: TasksPageActions,
) {
    if (!state.listCriticalError.isNullOrEmpty()) {
        ListLoadErrorText(state.listCriticalError)
    } else {
        TasksTable(
            modifier = Modifier.fillMaxSize(),
            state = state,
            actions = actions,
        )
    }
}

@Composable
private fun TasksTable(
    modifier: Modifier = Modifier,
    state: TasksPageState,
    actions: TasksPageActions,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        TasksGrid(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1440.dp)
                .padding(horizontal = 16.dp),
            list = state.currentList,
            hasNextPage = state.hasNextPage,
            selectedTaskId = state.selectedTaskId,
            actions = actions,
            onLastVisibleIndexChange = { index -> actions.changeLastVisibleIndex(index) },
            columns = GridCells.Adaptive(minSize = 300.dp),
        )
    }
}

@Composable
private fun DevelopmentTab() {
    Text(
        text = "В разработке",
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.Bold,
        fontSize = TextUnit(24f, TextUnitType.Sp),
    )
}
