package data.mapper

import data.dto.ServiceUserDto
import domain.model.ServiceUser
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class ServiceUserMapperTest {

    @Test
    fun `maps complete user response to domain model`() {
        val dto = ServiceUserDto(
            idDto = 11,
            nameDto = "Константин",
            surnameDto = "Кузьмин",
            patronymicDto = "Андреевич",
            servicesDto = listOf(11, 12),
            buildingsDto = emptyList(),
            accessLevelDto = "EMPLOYEE",
            groupsDto = listOf(3, 4),
        )
        val user = dto.toDomain()
        assertEquals(11, user.id, "Неверный id: $user")
        assertEquals("Кузьмин Константин Андреевич", user.fullName, "Неверный fullName: $user")
        assertEquals("Кузьмин К. А.", user.shortName, "Неверный shortName: $user")
    }

    @Test
    fun `filters null entries from user collections`() {
        val dto = ServiceUserDto(
            idDto = 1,
            servicesDto = listOf(1, null, 2),
            buildingsDto = listOf(null),
            groupsDto = listOf(null, 5),
        )
        val user = dto.toDomain()
        assertEquals(listOf(1, 2), user.services, "Неверные services: $user")
        assertEquals(emptyList(), user.buildings, "Неверные buildings: $user")
        assertEquals(listOf(5), user.groups, "Неверные groups: $user")
    }

    @Test
    fun `rejects user without id`() {
        val dto = ServiceUserDto(idDto = null)
        assertFailsWith<IllegalStateException> { dto.toDomain() }
    }
}
