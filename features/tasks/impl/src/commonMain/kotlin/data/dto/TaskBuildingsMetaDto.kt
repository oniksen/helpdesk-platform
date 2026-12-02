package data.dto

import data.serializer.TaskBuildingsMetaDtoSerializer
import kotlinx.serialization.Serializable

@Serializable(with = TaskBuildingsMetaDtoSerializer::class)
internal data class TaskBuildingsMetaDto(val values: Map<String, String> = emptyMap())
