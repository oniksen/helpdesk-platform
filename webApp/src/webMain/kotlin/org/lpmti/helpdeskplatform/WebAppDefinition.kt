package org.lpmti.helpdeskplatform

import AppDefinition
import CurrentChannelProvider
import HomePageContainerModule
import RootNavModule
import FeatureNavModule
import domain.AppUpdateService
import domain.NoOpAppUpdateService
import MaxAuthorization
import QrCodeScanner
import androidx.navigation3.runtime.NavKey
import createAuthorizationObject
import createQrCodeScanner

import navigation.SettingsModule
import navigation.TasksModule
import navigation.TasksPageRoute
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Определение полного приложения: все фичи (задачи, парковка, настройки)
 * и старт с домашнего экрана.
 *
 * Экраны авторизации и обновлений в web-сборку не входят: авторизацию
 * выполняет гейт webShell, актуальную версию определяет сервер в манифесте,
 * к которому гейт обращается перед каждым запуском.
 */
class WebAppDefinition : AppDefinition {
    // Модуль фич-навигации (внутренняя навигация MainNavigation)
    private val featuresNavModule = module {
        single { TasksModule() } bind FeatureNavModule::class
        single { SettingsModule() } bind FeatureNavModule::class
    }

    // Модуль рутовой навигации (экраны корня приложения)
    private val rootNavModule = module {
        single { HomePageContainerModule() } bind RootNavModule::class
    }

    private val updateModule = module {
        single<AppUpdateService> {
            NoOpAppUpdateService(initialChannel = get<CurrentChannelProvider>().provide())
        }
    }

    override val koinModules: List<Module> = listOf(
        featuresNavModule,
        rootNavModule,
        updateModule,
        WebAuthModules.login,
        WebAuthModules.maxBridge,
    )

    override fun startRoute(koin: Koin): NavKey = TasksPageRoute
}
