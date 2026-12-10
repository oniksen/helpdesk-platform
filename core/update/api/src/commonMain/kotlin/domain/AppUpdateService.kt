package domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Проверка и установка обновлений, доступные общему UI.
 *
 * Реализация на JVM запускает существующий AppUpdateManager,
 * на web используется [NoOpAppUpdateService].
 */
interface AppUpdateService {
    /** Текущее состояние обновления для UI. */
    val state: StateFlow<AppUpdateStatus>

    /** Эффективный канал проверки; null, если проверка ещё не запускалась. */
    val channel: StateFlow<String?>

    /**
     * Вызывается после успешной авторизации. suspend нужен, чтобы вызывающий
     * дождался результата проверки перед переходом на главный экран.
     *
     * @param email email авторизованного пользователя; null, если он неизвестен.
     */
    suspend fun onAuthorized(email: String?): UpdateCheckOutcome
}

/** Исход проверки, который нужен экрану авторизации до перехода. */
sealed interface UpdateCheckOutcome {
    /** Продолжить вход: обновления нет или установка запущена в фоне. */
    data object Continue : UpdateCheckOutcome

    /** Нет доступной версии: сбросить сессию и остаться на экране входа. */
    data object NoVersionAvailable : UpdateCheckOutcome
}

/** Состояние обновления, которое умеет отображать общий UI. */
sealed interface AppUpdateStatus {
    /** Карточку показывать не нужно: обновлений нет или платформа их не поддерживает. */
    data object Hidden : AppUpdateStatus

    /** Проверка или установка идёт. */
    data class InProgress(
        val phase: AppUpdatePhase,
        val version: String? = null,
        /** Процент текущего этапа 0..100 из CurrentStageState.Progress; null, если неизвестен. */
        val progress: Float? = null,
        val secondsToRestart: Int? = null,
    ) : AppUpdateStatus

    /** Ошибка проверки или установки: карточка остаётся и показывает детали. */
    data class Failed(
        val phase: AppUpdatePhase? = null,
        val details: String? = null,
    ) : AppUpdateStatus
}

/** Этапы, которые видит пользователь. */
enum class AppUpdatePhase {
    CHECKING,
    DOWNLOADING,
    VERIFYING,
    UNPACKING,
    INSTALLING,
    CLEANING,
    RESTARTING,
}

/** Реализация для платформ без обновлений (web). */
class NoOpAppUpdateService(
    initialChannel: String? = null,
) : AppUpdateService {
    override val state: StateFlow<AppUpdateStatus> =
        MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Hidden)
    override val channel: StateFlow<String?> = MutableStateFlow(initialChannel)

    override suspend fun onAuthorized(email: String?): UpdateCheckOutcome =
        UpdateCheckOutcome.Continue
}
