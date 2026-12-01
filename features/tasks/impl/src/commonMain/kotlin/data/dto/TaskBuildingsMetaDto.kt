package data.dto

import data.serializer.TaskBuildingsMetaDtoSerializer
import kotlinx.serialization.Serializable

@Serializable(with = TaskBuildingsMetaDtoSerializer::class)
data class TaskBuildingsMetaDto(val values: Map<String, String> = emptyMap())
