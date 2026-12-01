package data.dto

import data.serializer.TaskStatusesMetaDtoSerializer
import kotlinx.serialization.Serializable

@Serializable(with = TaskStatusesMetaDtoSerializer::class)
internal data class TaskStatusesMetaDto(val values: Map<String, String> = emptyMap())
