package user

import kotlin.test.Test
import kotlin.test.assertEquals

internal class UserAccessTest {

    @Test
    fun `groups define role`() {
        ROLE_CASES.forEach { (groups, expected) ->
            assertEquals(
                expected,
                resolveUserAccess(groups, rawAccessLevel = null).role,
                "Неверная роль для групп $groups",
            )
        }
    }

    @Test
    fun `dispatcher wins for both groups`() {
        assertEquals(
            UserRole.DISPATCHER,
            resolveUserAccess(listOf(5, 7), rawAccessLevel = "MANAGER").role,
            "При обеих группах приоритет у диспетчера",
        )
    }

    @Test
    fun `access level is parsed safely`() {
        LEVEL_CASES.forEach { (rawAccessLevel, expected) ->
            assertEquals(
                expected,
                resolveUserAccess(emptyList(), rawAccessLevel).accessLevel,
                "Неверный уровень доступа для '$rawAccessLevel'",
            )
        }
    }

    private companion object {
        val ROLE_CASES = listOf(
            listOf(5) to UserRole.DISPATCHER,
            listOf(7) to UserRole.MANAGER,
            listOf(5, 7) to UserRole.DISPATCHER,
            listOf(1, 3) to UserRole.EMPLOYEE,
            emptyList<Int>() to UserRole.EMPLOYEE,
        )

        val LEVEL_CASES = listOf(
            "EMPLOYEE" to AccessLevel.EMPLOYEE,
            " department_head " to AccessLevel.DEPARTMENT_HEAD,
            "COMPANY_DIRECTOR" to AccessLevel.COMPANY_DIRECTOR,
            "HOLDING_DIRECTOR" to AccessLevel.HOLDING_DIRECTOR,
            "MANAGER" to AccessLevel.EMPLOYEE,
            "DISPATCHER" to AccessLevel.EMPLOYEE,
            "unknown" to AccessLevel.EMPLOYEE,
            null to AccessLevel.EMPLOYEE,
        )
    }
}
