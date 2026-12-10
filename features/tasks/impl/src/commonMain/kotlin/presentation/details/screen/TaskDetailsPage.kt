package presentation.details.screen

import AdaptiveLayoutWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import domain.intent.details.TaskDetailsIntent
import domain.model.TaskAction
import domain.model.TaskDetails
import domain.model.TasksMeta
import helpdesk_platform.features.tasks.impl.generated.resources.Res
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_assignee
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_back
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_complete
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_discussion
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_number
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_retry
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_unknown_value
import helpdesk_platform.features.tasks.impl.generated.resources.task_details_work_progress
import helpdesk_platform.features.tasks.impl.generated.resources.tasks_error_unknown
import kotlinx.coroutines.flow.SharedFlow
import org.jetbrains.compose.resources.stringResource
import presentation.details.actions.TaskDetailsActions
import presentation.details.component.ActionsFabMenu
import presentation.details.component.AssigneeCard
import presentation.details.component.InfoCard
import presentation.details.component.StatusFreshnessIndicator
import presentation.details.component.TaskTimeline
import presentation.details.effect.TaskDetailsEffect
import presentation.details.screen.compact.TaskDetailsContentCompact
import presentation.details.screen.expanded.TaskDetailsContentExpanded
import presentation.details.state.TaskDetailsState
import presentation.details.viewmodel.TaskDetailsViewModel
import presentation.shared.label.CategoryLabel
import presentation.shared.label.StatusLabel

/** Цвет чипа категории, если сервер не передал цвет в метаданных. */
private const val DEFAULT_CATEGORY_COLOR = "#9E9E9E"

internal val LocalTaskDetailsActions = staticCompositionLocalOf<TaskDetailsActions> {
    error("No actions provided")
}

/** Экран деталей задачи: подписка на состояние, эффекты и адаптивная вёрстка. */
@Composable
internal fun TaskDetailsPage(taskDetailsViewModel: TaskDetailsViewModel) {
    val uiState by taskDetailsViewModel.uiState.collectAsState()
    val effect = taskDetailsViewModel.effect
    val actions = remember(taskDetailsViewModel) {
        TaskDetailsActions(
            onBack = { taskDetailsViewModel.sendIntent(TaskDetailsIntent.Back) },
            onOpenDiscussion = { taskDetailsViewModel.sendIntent(TaskDetailsIntent.OpenDiscussion) },
            onChangeInfo = { taskDetailsViewModel.sendIntent(TaskDetailsIntent.ChangeInfo) },
            onAction = { action -> taskDetailsViewModel.sendIntent(TaskDetailsIntent.Action(action)) },
            onRetry = { taskDetailsViewModel.sendIntent(TaskDetailsIntent.Retry) },
        )
    }

    CompositionLocalProvider(LocalTaskDetailsActions provides actions) {
        AdaptiveLayoutWrapper(
            state = uiState,
            effect = effect,
            compact = { state, currentEffect ->
                TaskDetailsContentCompact(state, currentEffect, actions)
            },
            expanded = { state, currentEffect ->
                TaskDetailsContentExpanded(state, currentEffect, actions)
            },
        )
    }
}

/** Общий каркас экрана: фон, snackbar и меню действий. */
@Composable
internal fun TaskDetailsScaffold(
    effect: SharedFlow<TaskDetailsEffect>,
    actions: TaskDetailsActions,
    availableActions: List<TaskAction> = emptyList(),
    content: @Composable (PaddingValues) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val retryLabel = stringResource(Res.string.task_details_retry)
    var actionsExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(effect) {
        effect.collect { currentEffect ->
            when (currentEffect) {
                is TaskDetailsEffect.ShowSnackBar -> snackbarHostState.showSnackbar(message = currentEffect.message)
                is TaskDetailsEffect.ShowSnackBarWithRetryAction -> {
                    val result = snackbarHostState.showSnackbar(
                        message = currentEffect.message,
                        actionLabel = retryLabel,
                        duration = SnackbarDuration.Indefinite,
                    )
                    if (result == SnackbarResult.ActionPerformed) actions.onRetry()
                }
                // Навигацию выполняет ViewModel, экран только отображает состояние.
                TaskDetailsEffect.NavigateBack -> Unit
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.testTag(SNACKBAR_HOST_TEST_TAG),
            )
        },
        floatingActionButton = {
            ActionsFabMenu(
                expanded = actionsExpanded,
                onExpandedChange = { actionsExpanded = it },
                onAction = actions.onAction,
                availableActions = availableActions,
            )
        },
    ) { innerPadding ->
        content(innerPadding)
    }
}

/** Тег карточки деталей задачи для Compose UI-тестов. */
internal const val TASK_DETAILS_HERO_CARD_TEST_TAG = "task_details_hero_card"

/** Тег хоста snackbar, чтобы тесты находили именно snackbar с действием повтора. */
internal const val SNACKBAR_HOST_TEST_TAG = "task_details_snackbar_host"

/** Содержимое экрана без адаптивной раскладки: используется compact и expanded. */
@Composable
internal fun TaskDetailsBody(
    state: TaskDetailsState,
    actions: TaskDetailsActions,
    modifier: Modifier = Modifier,
) {
    when {
        state.loading && state.details == null -> TaskDetailsLoading(modifier = modifier)
        state.details == null -> TaskDetailsError(
            message = state.error,
            onRetry = actions.onRetry,
            modifier = modifier,
        )

        else -> {
            TaskDetailsHeroCard(
                details = state.details,
                meta = state.meta,
                modifier = modifier.testTag(TASK_DETAILS_HERO_CARD_TEST_TAG),
            )
            InfoCard(
                details = state.details,
                meta = state.meta,
                onChange = actions.onChangeInfo,
            )
            TaskDetailsWorkProgress(state = state)
        }
    }
}

@Composable
internal fun TaskDetailsHeroCard(
    details: TaskDetails,
    meta: TasksMeta,
    modifier: Modifier = Modifier,
) {
    val unknown = stringResource(Res.string.task_details_unknown_value)
    val category = meta.categories[details.category]
    val categoryName = category?.name ?: unknown
    val categoryColor = category?.defaultLabelColor ?: DEFAULT_CATEGORY_COLOR
    val statusName = details.status?.let { meta.statuses[it] } ?: unknown

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryLabel(value = categoryName, colorHex = categoryColor)
                StatusLabel(value = statusName)
            }
            Text(
                text = details.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = details.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
internal fun TaskDetailsHeader(
    state: TaskDetailsState,
    actions: TaskDetailsActions,
    modifier: Modifier = Modifier,
) {
    val details = state.details

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledIconButton(
                onClick = actions.onBack,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(Res.string.task_details_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                details?.let {
                    Text(
                        text = stringResource(Res.string.task_details_number, it.id),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    it.dateCreate?.let { date ->
                        Text(
                            text = date,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            DiscussionButton(
                enabled = details != null,
                onClick = actions.onOpenDiscussion,
            )
            CompleteButton(
                enabled = details != null && TaskAction.Close in state.availableActions,
                onClick = { actions.onAction(TaskAction.Close) },
            )
        }
        details?.let { TaskDetailsHeaderTitle(title = it.title) }
    }
}

@Composable
private fun TaskDetailsHeaderTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun DiscussionButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Text(text = "0")
                }
            },
        ) {
            Icon(
                imageVector = Icons.Default.ChatBubbleOutline,
                contentDescription = stringResource(Res.string.task_details_discussion),
            )
        }
    }
}

@Composable
private fun CompleteButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Black,
            contentColor = Color.White,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = stringResource(Res.string.task_details_complete))
    }
}

@Composable
internal fun TaskDetailsWorkProgress(
    state: TaskDetailsState,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(Res.string.task_details_work_progress),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                StatusFreshnessIndicator(lastUpdatedAt = state.lastUpdatedAt)
            }
            state.assignee?.let { assignee ->
                Text(
                    text = stringResource(Res.string.task_details_assignee),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AssigneeCard(assignee = assignee)
            }
            if (state.timeline.isNotEmpty()) {
                TaskTimeline(steps = state.timeline)
            }
        }
    }
}

@Composable
internal fun TaskDetailsLoading(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun TaskDetailsError(
    message: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = message ?: stringResource(Res.string.tasks_error_unknown),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        // Повтор доступен и после свайпа snackbar, чтобы экран ошибки не оставался тупиковым.
        TextButton(onClick = onRetry) {
            Text(text = stringResource(Res.string.task_details_retry))
        }
    }
}
