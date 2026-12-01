package data.dto

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class TaskBuildingsMetaDto(val values: Map<String, String>)