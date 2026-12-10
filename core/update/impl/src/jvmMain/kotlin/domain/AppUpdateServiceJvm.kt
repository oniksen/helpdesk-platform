package domain

import domain.model.CurrentStageState
import domain.model.UnavailableReason
import domain.model.UpdateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Адаптер JVM-менеджера обновлений к общему контракту [AppUpdateService].
 *
 * Внутренние JVM-модели остаются в jvmMain: в общий UI попадает только
 * [AppUpdateStatus] с этапом, процентом и очищенным текстом ошибки.
 */
class AppUpdateServiceJvm(
    private val manager: AppUpdateManager,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : AppUpdateService {

    private val _state = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Hidden)
    override val state: StateFlow<AppUpdateStatus> = _state

    private val _channel = MutableStateFlow<String?>(null)
    override val channel: StateFlow<String?> = _channel

    private val started = AtomicBoolean(false)

    override suspend fun onAuthorized(email: String?): UpdateCheckOutcome {
        if (!started.compareAndSet(false, true)) return UpdateCheckOutcome.Continue

        _state.value = AppUpdateStatus.InProgress(AppUpdatePhase.CHECKING)
        scope.launch {
            manager.channelAccessState.collect { snapshot ->
                _channel.value = snapshot.current.alias
            }
        }

        manager.checkUpdate(email)

        return when (val checkState = manager.checkUpdateState.value) {
            is domain.model.CheckUpdateState.Available -> {
                val version = checkState.update.version.toString()
                println("[AppUpdateService] Найдена версия $version")
                scope.launch {
                    manager.updateState.collect { updateState ->
                        mapUpdateState(updateState, version)?.let { _state.value = it }
                    }
                }
                manager.startUpdate()
                UpdateCheckOutcome.Continue
            }

            is domain.model.CheckUpdateState.IsUpToDate -> {
                _state.value = AppUpdateStatus.Hidden
                UpdateCheckOutcome.Continue
            }

            is domain.model.CheckUpdateState.Unavailable -> {
                _state.value = AppUpdateStatus.Hidden
                when (checkState.reason) {
                    UnavailableReason.NO_PUBLISHED_BUILD -> UpdateCheckOutcome.NoVersionAvailable
                    UnavailableReason.UNSUPPORTED_PLATFORM -> UpdateCheckOutcome.Continue
                }
            }

            is domain.model.CheckUpdateState.Error -> {
                _state.value = AppUpdateStatus.Failed(
                    phase = AppUpdatePhase.CHECKING,
                    details = renderCheckErrorDetails(checkState.error),
                )
                UpdateCheckOutcome.Continue
            }

            domain.model.CheckUpdateState.Idle,
            domain.model.CheckUpdateState.Loading,
            -> {
                _state.value = AppUpdateStatus.Hidden
                UpdateCheckOutcome.Continue
            }
        }
    }
}

/** Чистый маппинг состояния установки в статус общего UI. */
internal fun mapUpdateState(
    updateState: UpdateState,
    version: String,
): AppUpdateStatus? {
    val (phase, stage) = when (updateState) {
        UpdateState.Idle -> return null
        is UpdateState.Loading -> AppUpdatePhase.DOWNLOADING to updateState.stage
        is UpdateState.Verification -> AppUpdatePhase.VERIFYING to updateState.stage
        is UpdateState.IntegrityChecking -> AppUpdatePhase.VERIFYING to updateState.stage
        is UpdateState.Unpacking -> AppUpdatePhase.UNPACKING to updateState.stage
        is UpdateState.Installation -> AppUpdatePhase.INSTALLING to updateState.stage
        is UpdateState.CleaningTemporaryFiles -> AppUpdatePhase.CLEANING to updateState.stage
        is UpdateState.Restarting -> {
            return AppUpdateStatus.InProgress(
                phase = AppUpdatePhase.RESTARTING,
                version = version,
                secondsToRestart = updateState.remaining,
            )
        }
    }

    return when (stage) {
        is CurrentStageState.Error -> AppUpdateStatus.Failed(
            phase = phase,
            details = sanitizeErrorText(
                stage.message?.takeIf { it.isNotBlank() } ?: "Неизвестная ошибка этапа",
            ),
        )

        is CurrentStageState.Progress -> AppUpdateStatus.InProgress(
            phase = phase,
            version = version,
            progress = stage.value,
        )

        CurrentStageState.Idle,
        CurrentStageState.Success,
        -> AppUpdateStatus.InProgress(phase = phase, version = version)
    }
}
