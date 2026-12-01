package data.dto

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class TaskCategoriesMetaDto(val values: Map<String, TaskCategoryMetaDto>)