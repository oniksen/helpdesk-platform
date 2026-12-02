package presentation.viewmodel

import AppNavigator
import AppUpdater
import BaseViewModel
import CANARY_WEB_BUILD_URL
import ErrorTextMapper
import UpdateDecision
import UpdateScreenRoute
import helpdesk_platform.features.update.impl.generated.resources.Res
import helpdesk_platform.features.update.impl.generated.resources.update_error_platform_not_ready
import helpdesk_platform.features.update.impl.generated.resources.update_error_push_failed
import helpdesk_platform.features.update.impl.generated.resources.update_error_reload_failed
import helpdesk_platform.features.update.impl.generated.resources.update_error_result
import presentation.intent.UpdateScreenIntent
import kotlinx.coroutines.*
import presentation.effect.UpdateScreenEffect
import presentation.state.UpdateState
import presentation.state.UpdateStatus
import kotlin.time.Duration.Companion.milliseconds

internal class UpdateScreenViewModel(
    private val navigator: AppNavigator,
    private val updater: AppUpdater,
    private val isUpdateSkippable: () -> Boolean,
    errorTextMapper: ErrorTextMapper,
    private val registerServiceWorker: suspend () -> Boolean = { platformRegisterServiceWorker() },
    private val pushBuild: suspend (url: String, files: Map<String, ByteArray>) -> Boolean =
        { url, files -> platformPushBuild(url, files) },
    private val finishInstall: suspend () -> FinishInstallResult = { platformFinishInstall(navigator) },
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BaseViewModel<UpdateState, UpdateScreenEffect>(UpdateState(), errorTextMapper) {

    private var buildFiles: Map<String, ByteArray>? = null

    // Адрес сборки: по умолчанию первичный канал, но манифест всегда побеждает.
    private var buildUrl: String = CANARY_WEB_BUILD_URL

    fun sendIntent(intent: UpdateScreenIntent) {
        when (intent) {
            UpdateScreenIntent.StartUpdate -> startUpdate()
        }
    }

    init {
        startUpdate()
    }

    private fun startUpdate() {
        scope.launch {
            val updateDecision = updater.checkForUpdate()

            if (updateDecision is UpdateDecision.UpdateAvailable) buildUrl = updateDecision.url

            if (isUpdateSkippable()) {
                // Установка выполняется платформой, поэтому при актуальной версии
                // ставить нечего. Если проверка не удалась, сообщаем об этом и
                // оставляем пользователю возможность повторить.
                if (updateDecision is UpdateDecision.ManifestError) {
                    showError(updateDecision.error)
                    return@launch
                }

                if (updateDecision !is UpdateDecision.UpdateAvailable) {
                    scope.launch { completeInstall() }
                    return@launch
                }
            }

            updateState {
                copy(
                    inProgress = true,
                    status = UpdateStatus.Downloading,
                    message = "Загрузка...",
                )
            }

            scope.launch(backgroundDispatcher) {
                try {
                    val hasNewVersion = updateDecision is UpdateDecision.UpdateAvailable
                    val cached = if (hasNewVersion) null else updater.getCachedBuild(buildUrl)
                    // При найденном обновлении кэш игнорируется: иначе в Service Worker
                    // уедет уже знакомая сборка и перезагрузка вернёт прежнюю версию.
                    buildFiles = cached ?: downloadBuild()
                    applyUpdate()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    showError(e)
                }
            }
        }
    }

    /**
     * Качает сборку всегда без HTTP-кэша: архив канала отдаётся с долгим max-age,
     * поэтому фетч из кэша принёс бы прежнюю сборку под новой версией.
     * */
    private suspend fun downloadBuild(): Map<String, ByteArray> {
        val files = updater.downloadAndUnpack(buildUrl, forceRefresh = true)

        updateState {
            copy(
                status = UpdateStatus.Unpacking,
                message = "Распаковка...",
            )
        }

        delay(300.milliseconds)
        return files
    }

    private suspend fun applyUpdate() {
        updateState {
            copy(
                status = UpdateStatus.Installing,
                message = "Установка...",
            )
        }

        val canInstall = registerServiceWorker()
        if (!canInstall) {
            showErrorByKey(Res.string.update_error_platform_not_ready.key)
            return
        }

        val files = buildFiles
        if (files != null) {
            val pushed = pushBuild(buildUrl, files)
            if (!pushed) {
                showErrorByKey(Res.string.update_error_push_failed.key)
                return
            }
        }

        updateState {
            copy(
                inProgress = false,
                status = UpdateStatus.Success,
                message = "Успешная установка",
            )
        }

        delay(1_000.milliseconds)
        completeInstall()
    }

    private suspend fun completeInstall() {
        val result = finishInstall()
        if (result == FinishInstallResult.Failed) {
            showErrorByKey(Res.string.update_error_reload_failed.key)
        }
    }

    private suspend fun showError(error: Throwable) {
        showErrorWithMessage(error.toUserMessage())
    }

    private suspend fun showErrorByKey(key: String) {
        showErrorWithMessage(userMessageOf(key))
    }

    private suspend fun showErrorWithMessage(message: String) {
        val resultMessage = userMessageOf(Res.string.update_error_result.key)
        updateEffect { UpdateScreenEffect.ShowSnackBar(message) }

        updateState {
            copy(
                inProgress = false,
                status = UpdateStatus.Error,
                message = resultMessage,
            )
        }
    }
}
