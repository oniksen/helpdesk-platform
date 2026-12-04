package domain.intent.details

internal sealed interface TaskDetailsIntent {
    data object Load : TaskDetailsIntent
    data object Retry : TaskDetailsIntent
    data object Back : TaskDetailsIntent
    data object OpenDiscussion : TaskDetailsIntent
    data object ChangeInfo : TaskDetailsIntent
    data class Action(val action: domain.model.TaskAction) : TaskDetailsIntent
}
