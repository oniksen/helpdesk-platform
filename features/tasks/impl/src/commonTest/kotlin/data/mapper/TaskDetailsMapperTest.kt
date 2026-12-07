package data.mapper

import AppException.ValidationError.MappingFailed
import data.dto.StatusesDto
import data.dto.TaskDetailsDto
import data.dto.TaskHistoryItemDto
import data.dto.TaskRejectDto
import data.dto.TaskRejectHistoryItemDto
import data.dto.TaskReopenDto
import data.dto.TaskReopenHistoryItemDto
import data.dto.TaskReworkDto
import data.dto.TaskReworkHistoryItemDto
import domain.model.Statuses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class TaskDetailsMapperTest {

    @Test
    fun `maps complete task details response to domain model`() {
        val dto = TaskDetailsDto(
            idDto = 6936,
            titleDto = "\"Дизайн парк\"",
            descriptionDto = "1 корп, 2 эт, в коридоре, возле офиса № 203, моргает лампа, необходимо заменить, с собой взять лестницу.",
            dateCreateDto = "30.11.2026 11:11:33",
            dateCloseDto = null,
            serviceIdDto = 18,
            initiatorDto = "Александра",
            contactsDto = listOf("8-953-356-03-97"),
            buildingDto = 221,
            floorDto = "2",
            roomDto = null,
            statusDto = "ACCEPTED",
            commercialDto = false,
            categoryDto = "CURRENT",
            statusesDto = StatusesDto(
                assignedUsersDto = emptyList(),
                completedUsersDto = emptyList(),
                inProgressUsersDto = listOf(39),
            ),
            historyDto = listOf(
                TaskHistoryItemDto(
                    userIdDto = 39,
                    assignedDto = listOf("2026-11-30 11:40:15"),
                    inProgressDto = listOf("2026-11-30 11:40:15"),
                    completedDto = emptyList(),
                ),
            ),
            reopenDto = TaskReopenDto(countDto = null, historyDto = emptyList()),
            reworkDto = TaskReworkDto(countDto = null, historyDto = emptyList()),
            rejectDto = TaskRejectDto(countDto = null, historyDto = emptyList()),
        )

        val result = dto.toDomain()

        assertEquals(6936, result.id, "Неверный ID для деталей $dto")
        assertEquals("\"Дизайн парк\"", result.title, "Неверный заголовок для деталей $dto")
        assertEquals(18, result.serviceId, "Неверный service_id для деталей $dto")
        assertEquals("30.11.2026 11:11:33", result.dateCreate, "Неверная дата создания для деталей $dto")
        assertNull(result.dateClose, "Дата закрытия должна быть null для деталей $dto")
        assertEquals(221, result.building, "Неверный корпус для деталей $dto")
        assertEquals("2", result.floor, "Неверный этаж для деталей $dto")
        assertNull(result.room, "Кабинет должен быть null для деталей $dto")
        assertEquals(listOf("8-953-356-03-97"), result.contacts, "Неверные контакты для деталей $dto")
        assertEquals(
            Statuses(emptyList(), emptyList(), listOf(39)),
            result.statuses,
            "Неверные статусы для деталей $dto",
        )
        assertEquals(1, result.history.size, "Неверная история для деталей $dto")
        assertEquals(39, result.history.single().userId, "Неверный пользователь в истории $dto")
        assertEquals(listOf("2026-11-30 11:40:15"), result.history.single().assigned, "Неверные метки назначения $dto")
        assertEquals(
            listOf("2026-11-30 11:40:15"),
            result.history.single().inProgress,
            "Неверные метки in_progress в истории $dto",
        )
        assertEquals(0, result.reopen.count, "Неверный reopen_count для деталей $dto")
        assertEquals(0, result.rework.count, "Неверный rework_count для деталей $dto")
        assertEquals(0, result.reject.count, "Неверный reject_count для деталей $dto")
    }

    @Test
    fun `fills defaults for missing detail fields`() {
        val dto = TaskDetailsDto(idDto = 42)

        val result = dto.toDomain()

        assertEquals("Не указано", result.title, "Неверный заголовок по умолчанию для $dto")
        assertEquals("Не указано", result.description, "Неверное описание по умолчанию для $dto")
        assertEquals("Не указан инициатор", result.initiator, "Неверный инициатор по умолчанию для $dto")
        assertEquals("CURRENT", result.category, "Неверная категория по умолчанию для $dto")
        assertFalse(result.commercial, "Коммерческая задача по умолчанию для $dto")
        assertEquals(0, result.serviceId, "Неверный service_id по умолчанию для $dto")
        assertTrue(result.contacts.isEmpty(), "Контакты по умолчанию должны быть пустыми для $dto")
        assertTrue(result.history.isEmpty(), "История по умолчанию должна быть пустой для $dto")
        assertEquals(0, result.reopen.count, "reopen_count по умолчанию для $dto")
        assertTrue(result.reopen.history.isEmpty(), "reopen_history по умолчанию пустой для $dto")
        assertEquals(
            Statuses(emptyList(), emptyList(), emptyList()),
            result.statuses,
            "Статусы по умолчанию для $dto",
        )
        assertNull(result.dateCreate, "Дата создания по умолчанию для $dto")
        assertNull(result.dateClose, "Дата закрытия по умолчанию для $dto")
        assertNull(result.building, "Корпус по умолчанию для $dto")
        assertNull(result.floor, "Этаж по умолчанию для $dto")
        assertNull(result.room, "Кабинет по умолчанию для $dto")
        assertNull(result.status, "Статус по умолчанию для $dto")
    }

    @Test
    fun `filters null entries from detail collections`() {
        val dto = TaskDetailsDto(
            idDto = 42,
            contactsDto = listOf("8-953-356-03-97", null),
            historyDto = listOf(
                null,
                TaskHistoryItemDto(
                    userIdDto = 39,
                    assignedDto = listOf(null, "2026-11-30 11:40:15"),
                    inProgressDto = listOf("2026-11-30 11:40:15", null),
                    completedDto = null,
                ),
            ),
            reopenDto = TaskReopenDto(
                countDto = 1,
                historyDto = listOf(null, TaskReopenHistoryItemDto(dateTimeDto = "25.04.2025 10:24:59")),
            ),
            reworkDto = TaskReworkDto(
                countDto = 1,
                historyDto = listOf(null, TaskReworkHistoryItemDto(dateTimeDto = "03.12.2026 16:31:35")),
            ),
            rejectDto = TaskRejectDto(
                countDto = 1,
                historyDto = listOf(null, TaskRejectHistoryItemDto(dateTimeDto = "22.05.2025 11:16:32")),
            ),
        )

        val result = dto.toDomain()

        assertEquals(listOf("8-953-356-03-97"), result.contacts, "Не отфильтрованы контакты $dto")
        assertEquals(1, result.history.size, "Не отфильтрована история $dto")
        assertEquals(
            listOf("2026-11-30 11:40:15"),
            result.history.single().assigned,
            "Не отфильтрованы метки назначения $dto",
        )
        assertEquals(
            listOf("2026-11-30 11:40:15"),
            result.history.single().inProgress,
            "Не отфильтрованы метки in_progress $dto",
        )
        assertTrue(result.history.single().completed.isEmpty(), "completed должен быть пустым для $dto")
        assertEquals(
            listOf("25.04.2025 10:24:59"),
            result.reopen.history,
            "Не отфильтрован reopen_history $dto",
        )
        assertEquals(
            listOf("03.12.2026 16:31:35"),
            result.rework.history,
            "Не отфильтрован rework_history $dto",
        )
        assertEquals(
            listOf("22.05.2025 11:16:32"),
            result.reject.history,
            "Не отфильтрован reject_history $dto",
        )
    }

    @Test
    fun `rejects details without id`() {
        val dto = TaskDetailsDto(titleDto = "Без ID")

        val exception = assertFailsWith<MappingFailed>("Ожидалась ошибка для деталей без ID: $dto") {
            dto.toDomain()
        }
        assertEquals("TaskDetailsDto.id", exception.field, "Неверное поле ошибки для $dto")
        assertEquals("Не указан ID задачи", exception.message, "Неверное сообщение ошибки для $dto")
    }
}
