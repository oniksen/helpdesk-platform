package navigation

import AppNavigator
import FeatureNavModule
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import data.repository.TasksRepositoryImpl
import data.repository.UsersRepositoryImpl
import domain.usecase.TaskActionsUseCase
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.koin.compose.koinInject
import presentation.TasksSelectionStore
import presentation.details.viewmodel.TaskDetailsViewModel
import presentation.error.TasksErrorMessageMapper
import presentation.list.screen.TasksPage
import presentation.list.viewmodel.TasksPageViewModel

class TasksModule : FeatureNavModule {
    private val selectionStore = TasksSelectionStore()

    override val serializerModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(TasksPageRoute::class, TasksPageRoute.serializer())
            subclass(TaskDetailsRoute::class, TaskDetailsRoute.serializer())
        }
    }

    override fun canResolve(key: NavKey): Boolean = key is TasksPageRoute || key is TaskDetailsRoute

    override fun resolve(
        key: NavKey,
        navigator: AppNavigator,
    ): NavEntry<out NavKey> = when (key) {
        is TasksPageRoute -> NavEntry(key = key) {
            val tasksPageViewModel = TasksPageViewModel(
                navigator = navigator,
                tasksRepository = TasksRepositoryImpl(
                    client = koinInject()
                ),
                errorTextMapper = TasksErrorMessageMapper(),
                selectionStore = selectionStore,
            )

            TasksPage(
                tasksPageViewModel = tasksPageViewModel,
            )
        }

        is TaskDetailsRoute -> NavEntry(key = key) {
            val taskDetailsViewModel = TaskDetailsViewModel(
                taskId = key.taskId,
                tasksRepository = TasksRepositoryImpl(
                    client = koinInject()
                ),
                usersRepository = UsersRepositoryImpl(
                    client = koinInject()
                ),
                actionsUseCase = TaskActionsUseCase(),
                selectionStore = selectionStore,
                navigator = navigator,
                errorTextMapper = TasksErrorMessageMapper(),
            )

            // Экран деталей появится в следующей задаче; показываем временную заглушку.
            TaskDetailsPlaceholder(taskDetailsViewModel)
        }

        else -> error("Unsupported route: $key")
    }
}

@Composable
private fun TaskDetailsPlaceholder(taskDetailsViewModel: TaskDetailsViewModel) {
    val state by taskDetailsViewModel.uiState.collectAsState()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        if (state.loading) {
            CircularProgressIndicator()
        } else {
            Text(text = "В разработке")
        }
    }
}
