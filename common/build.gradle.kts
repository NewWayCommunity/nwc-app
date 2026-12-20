import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.multiplatform.android.library)
    alias(libs.plugins.compose)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val compileSdkVersion: Int = rootProject.extra["compileSdk"] as Int
val minSdkVersion: Int = rootProject.extra["minSdk"] as Int
val javaVersionEnum: JavaVersion = rootProject.extra["javaVersionEnum"] as JavaVersion
val jvmTargetVersion = JvmTarget.fromTarget(javaVersionEnum.toString())

kotlin {
    androidLibrary {
        namespace = "app.vercel.newwaycommunity.shared"
        compileSdk = compileSdkVersion
        minSdk = minSdkVersion
        experimentalProperties["android.experimental.kmp.enableAndroidResources"] = true

        compilerOptions {
            jvmTarget.set(jvmTargetVersion)
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(jvmTargetVersion)
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.resources)
            api(libs.compose.material3)

            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.serialization.json)

            api(libs.ktor.client.core)
            api(libs.coil.compose)
            api(libs.coil.network.ktor3)
        }

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.kotlinx.coroutines.play.services)

            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.firestore.ktx)
            implementation(libs.firebase.auth.ktx)
        }

        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            api(libs.kotlinx.coroutines.swing)
        }

        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "app.vercel.newwaycommunity.resources"
    generateResClass = always
}
