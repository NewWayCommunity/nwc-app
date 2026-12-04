import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    androidLibrary {
        namespace = "app.vercel.newwaycommunity.shared"
        compileSdk = 37
        minSdk = 24
        experimentalProperties["android.experimental.kmp.enableAndroidResources"] = true

        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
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
        val desktopMain by getting

        commonMain.dependencies {
            api(compose.runtime)
            api(compose.foundation)
            api(compose.ui)
            api(compose.components.resources)
            api("org.jetbrains.compose.material3:material3:1.10.0-alpha05")

            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.1")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")

            implementation("io.ktor:ktor-client-core:3.6.2")
            implementation("io.coil-kt.coil3:coil-compose:3.6.3")
            implementation("io.coil-kt.coil3:coil-network-ktor3:3.6.3")
        }

        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.10.0")
            implementation("io.ktor:ktor-client-okhttp:3.6.2")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.1")

            implementation(project.dependencies.platform("com.google.firebase:firebase-bom:33.7.0"))
            implementation("com.google.firebase:firebase-firestore-ktx")
            implementation("com.google.firebase:firebase-auth-ktx")
        }

        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation("io.ktor:ktor-client-okhttp:3.6.2")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.1")
        }

        iosMain.dependencies {
            implementation("io.ktor:ktor-client-darwin:3.6.2")
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "app.vercel.newwaycommunity.resources"
    generateResClass = always
}

val androidGradleText = rootProject.file("androidApp/build.gradle.kts").readText()
val appVersionCode = Regex("""versionCode\s*=\s*(\d+)""").find(androidGradleText)?.groupValues?.get(1)?.toIntOrNull() ?: 1
val appVersionName = Regex("""versionName\s*=\s*"([^"]+)"""").find(androidGradleText)?.groupValues?.get(1) ?: "1.0.0"

compose.desktop {
    application {
        mainClass = "app.vercel.newwaycommunity.MainKt"
        jvmArgs("-Dapp.version.code=$appVersionCode", "-Dapp.version.name=$appVersionName")

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "NewWayCommunity"
            packageVersion = appVersionName
            description = "New Way Community"
            vendor = "New Way Community"

            modules(
                "java.desktop",
                "java.prefs",
                "java.logging",
                "jdk.crypto.ec",
                "jdk.unsupported"
            )

            windows {
                menu = true
                shortcut = true
                menuGroup = "New Way Community"
                upgradeUuid = "8f5cf500-2026-4a11-9b00-000000000001"
                iconFile.set(project.file("icons/windows.ico"))
            }
            macOS {
                bundleID = "app.vercel.newwaycommunity"
                iconFile.set(project.file("icons/macos.icns"))
            }
            linux {
                packageName = "newwaycommunity"
                iconFile.set(project.file("icons/linux.png"))
            }
        }

        buildTypes.release.proguard {
            version.set("7.10.0")
            isEnabled.set(true)
            obfuscate.set(false)
            configurationFiles.from(project.file("compose-desktop.pro"))
        }
    }
}
