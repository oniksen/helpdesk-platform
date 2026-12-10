package data.mapper

import data.dto.user.MessageDto
import data.dto.user.UserDataDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import user.AccessLevel
import user.UserAccess
import user.UserRole

internal class UserDataMapperTest {

    @Test
    fun `takes role from groups and ignores legacy access level`() {
        val user = UserDataDto(
            messageDto = MESSAGE.copy(
                userGroupsDto = listOf("5", "7"),
                accessLevelDto = "MANAGER",
            ),
        ).toDomain()

        assertEquals(
            UserAccess(role = UserRole.DISPATCHER, accessLevel = AccessLevel.EMPLOYEE),
            user.access,
            "Обе группы и legacy-уровень MANAGER должны дать диспетчера с уровнем работника",
        )
    }

    @Test
    fun `maps absent access level to employee`() {
        val user = UserDataDto(
            messageDto = MESSAGE.copy(accessLevelDto = null),
        ).toDomain()

        assertEquals(
            AccessLevel.EMPLOYEE,
            user.access.accessLevel,
            "Отсутствующий уровень доступа не должен ронять разбор",
        )
    }

    @Test
    fun `fails when message is missing`() {
        assertFailsWith<IllegalStateException>("Ответ без message должен считаться ошибкой") {
            UserDataDto(messageDto = null).toDomain()
        }
    }

    private companion object {
        val MESSAGE = MessageDto(
            idDto = "42",
            nameDto = "Иван",
            emailDto = "user@example.com",
        )
    }
}
