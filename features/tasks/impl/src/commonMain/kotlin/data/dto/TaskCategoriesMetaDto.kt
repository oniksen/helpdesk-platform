package data.dto

import data.serializer.TaskCategoriesMetaDtoSerializer
import kotlinx.serialization.Serializable

@Serializable(with = TaskCategoriesMetaDtoSerializer::class)
data class TaskCategoriesMetaDto(val values: Map<String, TaskCategoryMetaDto> = emptyMap())
