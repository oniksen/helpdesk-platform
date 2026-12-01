package data.mapper

import data.dto.TaskBuildingsMetaDto
import data.dto.TaskCategoriesMetaDto
import data.dto.TaskServicesMetaDto
import data.dto.TaskStatusesMetaDto
import domain.model.CategoryMeta
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TasksMetaMapperTest {

    @Test
    fun `parses flat metadata maps from json`() {
        val statuses = Json.decodeFromString<TaskStatusesMetaDto>(STATUSES_JSON)
        val buildings = Json.decodeFromString<TaskBuildingsMetaDto>(BUILDINGS_JSON)

        assertEquals(mapOf("ACCEPTED" to "Принято в работу"), statuses.toDomain(), "Неверный статус: $STATUSES_JSON")
        assertEquals(mapOf("221" to "1"), buildings.toDomain(), "Неверное здание: $BUILDINGS_JSON")
    }

    @Test
    fun `maps category entries with color`() {
        val dto = Json.decodeFromString<TaskCategoriesMetaDto>(CATEGORIES_JSON)

        assertEquals(
            CategoryMeta(4571, "Текущая", "#FFA500"),
            dto.toDomain()["CURRENT"],
            "Неверная категория: $CATEGORIES_JSON",
        )
    }

    @Test
    fun `maps services ids to names as strings`() {
        val dto = Json.decodeFromString<TaskServicesMetaDto>(SERVICES_JSON)

        assertEquals(
            mapOf("18" to "Электрики"),
            dto.toDomain(),
            "Неверный сервис: $SERVICES_JSON",
        )
    }

    @Test
    fun `returns empty domain for empty metadata`() {
        assertEquals(emptyMap(), Json.decodeFromString<TaskStatusesMetaDto>("{}").toDomain(), "Пустой ответ статусов")
        assertEquals(emptyMap(), Json.decodeFromString<TaskServicesMetaDto>("[]").toDomain(), "Пустой ответ сервисов")
    }

    private companion object {
        const val STATUSES_JSON = """{"ACCEPTED":"Принято в работу"}"""
        const val BUILDINGS_JSON = """{"221":"1"}"""
        const val CATEGORIES_JSON = """{"CURRENT":{"id":4571,"name":"Текущая","default_label_color":"#FFA500"}}"""
        const val SERVICES_JSON = """[{"id":18,"name":"Электрики","path":"http://example/img.png"},{"id":19,"name":null,"path":null}]"""
    }
}
