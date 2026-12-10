package domain

import domain.models.channels.ChannelAccess
import kotlin.test.Test
import kotlin.test.assertEquals

class ChannelSelectionTest {

    @Test
    fun `selects channel by priority rules`() {
        CASES.forEach { (name, access, expected) ->
            assertEquals(
                expected,
                ChannelSelection.select(access),
                "Неверный канал для случая: $name",
            )
        }
    }

    @Test
    fun `falls back to default channel when nothing is allowed`() {
        assertEquals(
            ChannelSelection.DEFAULT_CHANNEL,
            ChannelSelection.select(null),
            "Без данных о доступе должен использоваться канал по умолчанию",
        )
    }

    @Test
    fun `uses prod as the client default channel`() {
        assertEquals(
            UpdateChannel.PROD,
            ChannelSelection.DEFAULT_CHANNEL,
            "Канал по умолчанию должен указывать на prod для всех таргетов",
        )
    }

    private data class Case(
        val name: String,
        val access: ChannelAccess?,
        val expected: String,
    )

    private companion object {
        val CASES = listOf(
            Case(
                name = "выбранный канал входит в доступные",
                access = ChannelAccess(allowed = listOf("dev.canary", "prod"), selected = "prod"),
                expected = "prod",
            ),
            Case(
                name = "выбранный канал вне списка доступных — берём первый доступный",
                access = ChannelAccess(allowed = listOf("dev.canary"), selected = "prod"),
                expected = "dev.canary",
            ),
            Case(
                name = "канал не выбран — берём первый доступный",
                access = ChannelAccess(allowed = listOf("dev.rc", "dev.canary"), selected = null),
                expected = "dev.rc",
            ),
            Case(
                name = "список доступных пуст — берём выбранный канал",
                access = ChannelAccess(allowed = emptyList(), selected = "prod"),
                expected = "prod",
            ),
            Case(
                name = "выбранный канал пустой — берём первый доступный",
                access = ChannelAccess(allowed = listOf("dev.canary"), selected = "   "),
                expected = "dev.canary",
            ),
            Case(
                name = "пустые строки в доступных игнорируются",
                access = ChannelAccess(allowed = listOf("", "prod"), selected = null),
                expected = "prod",
            ),
            Case(
                name = "файла каналов нет — канал по умолчанию",
                access = null,
                expected = ChannelSelection.DEFAULT_CHANNEL,
            ),
            Case(
                name = "записи о пользователе нет — канал по умолчанию",
                access = ChannelAccess(allowed = emptyList(), selected = null),
                expected = ChannelSelection.DEFAULT_CHANNEL,
            ),
        )
    }
}
