package data.mapper

import AppException.ValidationError.MappingFailed
import data.dto.TaskDataDto
import data.dto.TasksPageDto
import domain.model.CategoryMeta
import domain.model.TasksMeta
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class TasksPageMapperTest {

    @Test
    fun `maps metadata into final task labels`() {
        val dto = TasksPageDto(
            dataDto = listOf(
                TaskDataDto(
                    buildingDto = 221,
                    categoryDto = "CURRENT",
                    idDto = "42",
                    serviceIdDto = "18",
                    statusDto = "ACCEPTED",
                    titleDto = "Замена лампы",
                ),
            ),
        )
        val meta = TasksMeta(
            statuses = mapOf("ACCEPTED" to "Принято в работу"),
            categories = mapOf("CURRENT" to CategoryMeta(4571, "Текущая", "#FFA500")),
            buildings = mapOf("221" to "1"),
            services = mapOf("18" to "Электрики"),
        )

        val task = dto.toDomain(meta).data.single()

        assertEquals("Корпус 1", task.building, "Неверное здание: $task")
        assertEquals("Текущая", task.category, "Неверная категория: $task")
        assertEquals("Электрики", task.service, "Неверный сервис: $task")
        assertEquals("Принято в работу", task.status, "Неверный статус: $task")
    }

    @Test
    fun `uses placeholders for unknown metadata`() {
        val cases = listOf(
            Triple("Корпус 999", "Не указано", "Не указан"),
            Triple("Не указано", "Текущая", "Не указан"),
        )
        val dtos = listOf(
            TaskDataDto(buildingDto = 999, categoryDto = "UNKNOWN", serviceIdDto = "999", statusDto = "UNKNOWN"),
            TaskDataDto(),
        )

        dtos.forEachIndexed { index, dto ->
            val task = TasksPageDto(dataDto = listOf(dto.copy(idDto = "1"))).toDomain(TasksMeta.EMPTY).data.single()
            assertEquals(cases[index].first, task.building, "Неверное здание для $dto")
            assertEquals(cases[index].second, task.category, "Неверная категория для $dto")
            assertEquals(cases[index].third, task.service, "Неверный сервис для $dto")
            assertEquals("Не указано", task.status, "Неверный статус для $dto")
        }
    }

    @Test
    fun `rejects task without id`() {
        val dto = TasksPageDto(dataDto = listOf(TaskDataDto(titleDto = "Без ID")))

        assertFailsWith<MappingFailed>("Ожидалась ошибка маппинга для $dto") { dto.toDomain() }
    }
}
