plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.buildkonfig)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kotlinx.kover)
}

kotlin {
    js {
        browser()
        binaries.executable()
    }
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(projects.features.settings.api)
            implementation(projects.features.authorization.api)
            implementation(projects.core.navigation.api)
            implementation(projects.core.uiadaptive)
            implementation(projects.core.update.api)
            implementation(projects.core.architecture)
            implementation(projects.core.authorization.api)

            implementation(libs.bundles.compose)
            implementation(libs.bundles.composeResources)
            implementation(libs.bundles.koin)
        }
        jvmMain.dependencies {
            implementation(libs.bundles.composePreview)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.junit)
            implementation(libs.bundles.composeUiTest)
        }
    }
}