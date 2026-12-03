package data.mapper

import data.dto.FiltersDto
import domain.model.Filters

internal fun Filters.toDto(): FiltersDto = FiltersDto(
    buildings = this.buildings,
)
