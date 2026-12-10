@file:OptIn(ExperimentalDistributionDsl::class)

import org.jetbrains.kotlin.gradle.targets.js.dsl.ExperimentalDistributionDsl

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    js {
        browser {
            distribution {
                outputDirectory.set(projectDir.parentFile.resolve("dist/web"))
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.di)
            implementation(projects.core.di.infra)

            implementation(projects.core.authorization.api)
            implementation(projects.core.navigation.api)
            implementation(projects.core.navigation.impl)
            implementation(projects.core.update.api)
            implementation(projects.features.parking.api)
            implementation(projects.features.parking.impl)
            implementation(projects.features.tasks.api)
            implementation(projects.features.tasks.impl)
            implementation(projects.features.settings.api)
            implementation(projects.features.settings.impl)
            implementation(projects.maxminiappapi.api)
            implementation(projects.maxminiappapi.impl)

            implementation(libs.compose.ui)
            implementation(libs.bundles.compose)
            implementation(libs.koin.core)
        }
    }
}

// Общие веб-ресурсы (Service Worker, стили), разделяемые с webShell.
// Source set webMain создаётся композ-плагином на поздних этапах конфигурации,
// поэтому подключаем каталог после evaluation проекта.
gradle.projectsEvaluated {
    kotlin.sourceSets.getByName("webMain").resources.srcDir(rootProject.projectDir.resolve("webResources"))
}