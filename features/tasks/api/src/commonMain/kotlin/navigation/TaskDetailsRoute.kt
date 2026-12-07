package navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data class TaskDetailsRoute(val taskId: Int) : NavKey
