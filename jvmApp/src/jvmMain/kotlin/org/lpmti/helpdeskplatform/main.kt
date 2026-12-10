package org.lpmti.helpdeskplatform

import Authorization
import DiProvider
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() {
    val di = DiProvider(JvmAppDefinition())
    val koinApplication = di.startKoin()
    val authorization = koinApplication.koin.get<Authorization>()

    Runtime.getRuntime().addShutdownHook(Thread(
        {
            runCatching {
                if (!authorization.getAutoLogin()) {
                    authorization.clearAuthState()
                }
            }
        },
        "auth-state-cleanup",
    ))

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Helpdesk Platform",
        ) {
            di.MainKoinApplication(koinApplication)
        }
    }
}
