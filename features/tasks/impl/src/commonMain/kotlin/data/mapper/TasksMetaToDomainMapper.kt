package data.mapper

import data.dto.*
import domain.model.*

internal fun TaskStatusesMetaDto.toDomain(): Map<String, String> = this.values

internal fun TaskBuildingsMetaDto.toDomain(): Map<String, String> = this.values

internal fun TaskCategoriesMetaDto.toDomain(): Map<String, CategoryMeta> =
    this.values.mapValues { (_, dto) ->
        CategoryMeta(
            id = dto.idDto,
            name = dto.nameDto ?: "Не указано",
            defaultLabelColor = dto.defaultLabelColorDto,
        )
    }

internal fun TaskServicesMetaDto.toDomain(): Map<String, String> =
    this.values.mapNotNull { dto ->
        val id = dto.idDto ?: return@mapNotNull null
        val name = dto.nameDto ?: return@mapNotNull null
        id.toString() to name
    }.toMap()
