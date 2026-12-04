package utils

import domain.model.TaskModel
import kotlinx.coroutines.flow.MutableSharedFlow
import model.PreviewPageData
import presentation.list.effect.TasksPageEffect
import presentation.list.state.TasksPageState

internal class PreviewBuilder {
    private var state: TasksPageState = TasksPageState(currentList = defaultList)
    private var effect: MutableSharedFlow<TasksPageEffect> = MutableSharedFlow()

    fun updateState(block: TasksPageState.() -> TasksPageState) {
        state = block(state)
    }

    fun sendEffect(effect: TasksPageEffect) {
        this.effect.tryEmit(effect)
    }

    fun build(): PreviewPageData {
        return PreviewPageData(state, effect)
    }

    companion object {
        private val defaultList = mutableListOf<TaskModel>().apply {
            repeat(10) { index ->
                add(
                    TaskModel(
                        id = index.toLong(),
                        title = "Task $index",
                        service = "Ремонт",
                        dateCreate = "01.01.2027",
                        description = "Нужна помощь открыть кран на батареи.\\nДоступ в помещение с 11.30 до 18 час.",
                        building = "Корпус 2",
                        status = "На проверке",
                        category = "Текущая",
                        categoryColor = "#FFA500",
                    )
                )
            }
        }

        const val DEFAULT_LIST_PREVIEW_ERROR = "Loading list error"
    }
}

internal fun previewPageData(block: PreviewBuilder.() -> Unit): PreviewPageData {
    return PreviewBuilder().apply(block).build()
}
