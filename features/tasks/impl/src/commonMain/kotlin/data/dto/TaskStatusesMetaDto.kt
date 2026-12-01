package data.dto

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class TaskStatusesMetaDto(val values: Map<String, String>)