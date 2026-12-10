package org.lpmti.helpdeskplatform.gate

import Authorization
import auth.AuthData
import data.UpdateDataSource
import domain.ChannelSelection
import domain.targetFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.browser.window
import login.LoginStrategy

/**
 * Гейт запуска (web-таргет): авторизация → канал пользователя → манифест →
 * редирект на папку версии приложения.
 *
 * Гейт не содержит версии проекта и не сравнивает версии: актуальную версию
 * определяет сервер в манифесте, гейт лишь выполняет редирект на её папку.
 * Если подходящей публикации нет, гейт показывает ошибку и не редиректит.
 */
internal class GateApp(
    private val authorization: Authorization,
    private val dataSource: UpdateDataSource,
    private val storage: GateStorage,
    private val ui: GateUi,
    private val strategy: LoginStrategy,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun start() {
        ui.onRetry { run() }
        run()
    }

    private fun run() {
        scope.launch {
            try {
                proceed()
            } catch (e: Throwable) {
                console.error(renderStartupErrorLog(e))
                ui.showError(renderStartupErrorLog(e))
            }
        }
    }

    private suspend fun proceed() {
        ui.showStatus("Авторизация...")
        ensureAuthorized()

        ui.showStatus("Определение канала")
        val link = resolveLink(authorization.getUserData().email)
        if (link == null) {
            ui.showError(NO_VERSION_AVAILABLE)
            return
        }

        ui.showStatus("Загрузка приложения")
        ensureServiceWorker()
        window.location.replace(link)
    }

    /**
     * Восстанавливает сохранённую сессию или выполняет автоматическую
     * авторизацию: MAX initData → helpdesk → данные пользователя.
     */
    private suspend fun ensureAuthorized() {
        if (authorization.restoreAuthState()) return

        ui.showStatus("Авторизация на сервере")
        val authResponse = strategy.authorize()

        ui.showStatus("Получение данных пользователя")
        val userData = authorization.fetchUserData(authResponse.email)

        authorization.saveAuthData(
            AuthData(
                token = authResponse.bearerToken,
                cookies = authResponse.cookies,
            )
        )
        authorization.saveUser(userData)
        authorization.persistAuthState()
    }

    /**
     * Определяет ссылку на сборку: канал из файла каналов → таргет из манифеста.
     *
     * Канал выбирается строго по настройкам: selected → первый allowed →
     * DEFAULT_CHANNEL. Последний известный канал в выборе не участвует.
     * Манифест недоступен или в нём нет публикации → null: гейт показывает
     * ошибку «Нет доступной версии» и не редиректит на устаревшую сборку.
     */
    private suspend fun resolveLink(email: String): String? = coroutineScope {
        val channelsDeferred = async { runCatching { dataSource.fetchChannelsFile() }.getOrNull() }
        val manifestDeferred = async { runCatching { dataSource.fetchManifest() }.getOrNull() }

        val access = channelsDeferred.await()?.accessFor(email)
        val channel = ChannelSelection.select(access)
        console.log(renderChannelSelectionLog(selected = access?.selected, channel = channel))

        val manifest = manifestDeferred.await()
        val target = manifest?.targetFor(channel)
        if (target == null) {
            console.log(renderNoVersionLog(channel))
            return@coroutineScope null
        }

        console.log(renderTargetResolvedLog(channel, target.version))
        storage.lastChannel = channel
        target.link
    }

    private companion object {
        const val NO_VERSION_AVAILABLE = "Нет доступной версии"
    }
}

/** Формирует безопасное сообщение о выборе канала без персональных данных. */
internal fun renderChannelSelectionLog(selected: String?, channel: String): String =
    "[gate] Каналы пользователя: selected=$selected, channel=$channel"

/** Формирует сообщение о найденной сборке без персональных данных. */
internal fun renderTargetResolvedLog(channel: String, version: String): String =
    "[gate] Сборка: channel=$channel, version=$version"

/** Формирует сообщение об отсутствии опубликованной версии. */
internal fun renderNoVersionLog(channel: String): String =
    "[gate] Нет доступной версии: channel=$channel"

/** Формирует безопасное сообщение об ошибке запуска без содержимого исключения. */
internal fun renderStartupErrorLog(error: Throwable): String =
    "[gate] Ошибка запуска: ${error::class.simpleName ?: "Throwable"}"
