package presentation.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import domain.model.TaskModel
import kotlinx.coroutines.flow.distinctUntilChanged
import presentation.list.actions.TasksPageActions
import presentation.list.screen.TASKS_LIST_TEST_TAG
import presentation.list.screen.TASKS_LOADING_TEST_TAG
import presentation.shared.card.TaskItemCard
import utils.ListPosition

/** Тег внешней обёртки сетки задач для Compose UI-тестов. */
internal const val TASKS_GRID_TEST_TAG = "tasks_grid"

@Composable
internal fun TasksGrid(
    list: List<TaskModel>,
    hasNextPage: Boolean,
    selectedTaskId: Int?,
    actions: TasksPageActions,
    onLastVisibleIndexChange: (Int) -> Unit,
    columns: GridCells,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .distinctUntilChanged()
            .collect { index ->
                index?.let { onLastVisibleIndexChange(it) }
            }
    }

    Box(
        modifier = modifier.testTag(TASKS_GRID_TEST_TAG),
    ) {
        LazyVerticalGrid(
            columns = columns,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TASKS_LIST_TEST_TAG),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            state = gridState,
        ) {
            itemsIndexed(items = list) { index, taskModel ->
                TaskItemCard(
                    data = taskModel,
                    listPosition = ListPosition.Middle,
                    shape = RoundedCornerShape(24.dp),
                    selected = taskModel.id == selectedTaskId?.toLong(),
                    onClick = { actions.openDetailsPage(taskModel.id.toInt()) },
                )
            }
            tasksGridFooter(hasNextPage = hasNextPage)
        }
    }
}

private fun LazyGridScope.tasksGridFooter(hasNextPage: Boolean) {
    if (!hasNextPage) {
        item(span = { GridItemSpan(maxLineSpan) }) {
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
        item(span = { GridItemSpan(maxLineSpan) }) {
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
