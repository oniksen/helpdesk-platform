package presentation.list.actions

internal data class TasksPageActions(
    val openDetailsPage: (id: Int) -> Unit,
    val changeLastVisibleIndex: (index: Int) -> Unit,
    val cancelJobs: () -> Unit,
)
