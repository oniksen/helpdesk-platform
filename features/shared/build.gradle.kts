plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    js { browser() }
    jvm()

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.authorization.api)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}