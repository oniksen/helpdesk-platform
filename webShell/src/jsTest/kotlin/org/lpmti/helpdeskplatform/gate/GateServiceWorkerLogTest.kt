package org.lpmti.helpdeskplatform.gate

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class GateServiceWorkerLogTest {
    @Test
    fun `service worker error log contains only safe exception type`() {
        val personalData = "person@example.invalid"
        val output: String = renderServiceWorkerErrorLog(Throwable(personalData))

        assertEquals(
            "[gate] Не удалось зарегистрировать Service Worker: Throwable",
            output,
            "При ошибке Service Worker выводить только безопасный тип исключения, а не message/toString",
        )
        assertFalse(output.contains(personalData), "Email из exception message не должен попадать в output; output=$output")
    }
}
