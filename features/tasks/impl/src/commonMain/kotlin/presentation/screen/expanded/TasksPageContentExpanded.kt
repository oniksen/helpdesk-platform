package presentation.screen.expanded

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import domain.model.Tabs
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import presentation.screen.LocalTasksPageActions
import presentation.screen.shared.TasksGrid
import presentation.screen.shared.bars.AnimatedTabBar
import presentation.screen.shared.errors.ListLoadErrorText
import presentation.effect.TasksPageEffect
import presentation.state.TasksPageState

@Suppress("LongMethod")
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
                is TasksPageEffect.ShowSnackBar -> {
                    snackbarState.showSnackbar(effect.message)
                }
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

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) { page ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    when (Tabs.entries[page]) {
                        Tabs.Current -> {
                            if (!state.listCriticalError.isNullOrEmpty()) {
                                ListLoadErrorText(state.listCriticalError)
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    TasksGrid(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 1440.dp)
                                            .padding(horizontal = 16.dp),
                                        list = state.currentList,
                                        hasNextPage = state.hasNextPage,
                                        onLastVisibleIndexChange = { index -> actions.changeLastVisibleIndex(index) },
                                        columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(minSize = 300.dp),
                                    )
                                }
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
