package presentation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Общее состояние выбранной задачи.
 *
 * Живёт вне ViewModel, чтобы выбор переживал пересоздание экранов списка и деталей:
 * список рисует рамку у выбранной карточки, детали отмечают открытую задачу.
 */
internal class TasksSelectionStore {
    private val _selectedTaskId = MutableStateFlow<Int?>(null)
    val selectedTaskId: StateFlow<Int?> = _selectedTaskId.asStateFlow()

    fun select(id: Int?) {
        _selectedTaskId.value = id
    }

    fun clear() {
        _selectedTaskId.value = null
    }
}
