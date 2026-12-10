package org.lpmti.helpdeskplatform.gate

import ChannelStorage
import kotlinx.browser.localStorage

/**
 * Локальное состояние гейта между запусками.
 *
 * @property lastChannel последний успешно использованный канал.
 * Используется только для отображения канала в web-настройках; при выборе
 * канала для запуска не участвует.
 */
internal class GateStorage {
    var lastChannel: String?
        get() = localStorage.getItem(ChannelStorage.LAST_CHANNEL_KEY)
        set(value) {
            if (value == null) {
                localStorage.removeItem(ChannelStorage.LAST_CHANNEL_KEY)
            } else {
                localStorage.setItem(ChannelStorage.LAST_CHANNEL_KEY, value)
            }
        }
}
