package org.lpmti.helpdeskplatform.gate

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class GateAppLogTest {
    @Test
    fun `channel selection log contains only channel and selection`() {
        val output: String = renderChannelSelectionLog(
            selected = "stable",
            channel = "beta",
        )

        assertEquals(
            "[gate] Каналы пользователя: selected=stable, channel=beta",
            output,
            "В лог должны попадать только selected и channel; входные данные: selected=stable, channel=beta",
        )
    }

    @Test
    fun `channel selection log omits personal data when channels file is unavailable`() {
        val personalData = "person@example.invalid"
        val output: String = renderChannelSelectionLog(
            selected = null,
            channel = "stable",
        )

        assertEquals(
            "[gate] Каналы пользователя: selected=null, channel=stable",
            output,
            "При ошибке каналов выводить только selected=null и channel=stable",
        )
        assertFalse(output.contains(personalData), "Email не должен попадать в output; output=$output")
        assertFalse(output.contains("email="), "Поле email не должно попадать в output; output=$output")
        assertFalse(output.contains("allowed="), "Поле allowed не должно попадать в output; output=$output")
        assertFalse(output.contains("users="), "Поле users не должно попадать в output; output=$output")
    }

    @Test
    fun `target resolved log contains channel and version without personal data`() {
        val personalData = "person@example.invalid"
        val output = renderTargetResolvedLog("dev.canary", "1.5.1000")

        assertEquals(
            "[gate] Сборка: channel=dev.canary, version=1.5.1000",
            output,
            "В лог должны попадать только канал и версия; output=$output",
        )
        assertFalse(output.contains(personalData), "Email не должен попадать в output; output=$output")
        assertFalse(output.contains("email="), "Поле email не должно попадать в output; output=$output")
        assertFalse(output.contains("allowed="), "Поле allowed не должно попадать в output; output=$output")
        assertFalse(output.contains("users="), "Поле users не должно попадать в output; output=$output")
    }

    @Test
    fun `no version log contains channel without personal data`() {
        val personalData = "person@example.invalid"
        val output = renderNoVersionLog("prod")

        assertEquals(
            "[gate] Нет доступной версии: channel=prod",
            output,
            "В лог должен попадать только канал; output=$output",
        )
        assertFalse(output.contains(personalData), "Email не должен попадать в output; output=$output")
        assertFalse(output.contains("email="), "Поле email не должно попадать в output; output=$output")
        assertFalse(output.contains("allowed="), "Поле allowed не должно попадать в output; output=$output")
        assertFalse(output.contains("users="), "Поле users не должно попадать в output; output=$output")
    }

    @Test
    fun `startup error log contains only safe exception type`() {
        val personalData = "person@example.invalid"
        val output: String = renderStartupErrorLog(Throwable(personalData))

        assertEquals(
            "[gate] Ошибка запуска: Throwable",
            output,
            "При ошибке запуска выводить только безопасный тип исключения, а не message/toString",
        )
        assertFalse(output.contains(personalData), "Email из exception message не должен попадать в output; output=$output")
        assertFalse(output.contains("email="), "Поле email не должно попадать в output; output=$output")
        assertFalse(output.contains("allowed="), "Поле allowed не должно попадать в output; output=$output")
    }
}
