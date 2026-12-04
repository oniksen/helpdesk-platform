package navigation

import AppNavigator
import FeatureNavModule
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import data.repository.TasksRepositoryImpl
import data.repository.UsersRepositoryImpl
import domain.usecase.TaskActionsUseCase
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import org.koin.compose.koinInject
import presentation.TasksSelectionStore
import presentation.details.screen.TaskDetailsPage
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

            TaskDetailsPage(taskDetailsViewModel = taskDetailsViewModel)
        }

        else -> error("Unsupported route: $key")
    }
}
