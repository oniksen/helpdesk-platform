package domain

import domain.models.channels.ChannelAccess

/**
 * Выбор канала обновлений для пользователя.
 *
 * Приоритет: выбранный пользователем канал (если он входит в список
 * доступных) → первый доступный → канал по умолчанию ([DEFAULT_CHANNEL]).
 * Последний известный канал в выборе не участвует: канал определяется
 * только серверными настройками или значением по умолчанию.
 */
object ChannelSelection {
    /** Канал, выбираемый когда настройки доступа определить не удалось. */
    const val DEFAULT_CHANNEL: String = UpdateChannel.DEV_CANARY

    /**
     * @param access доступ пользователя из файла каналов; null, если файл
     * недоступен или записи для пользователя нет.
     * @return канал для запуска; всегда непустой.
     */
    fun select(access: ChannelAccess?): String {
        val allowed = access?.allowed.orEmpty().filter { it.isNotBlank() }
        val selected = access?.selected?.trim()?.takeIf { it.isNotEmpty() }

        if (selected != null && (allowed.isEmpty() || selected in allowed)) return selected
        allowed.firstOrNull()?.let { return it }

        return DEFAULT_CHANNEL
    }
}
