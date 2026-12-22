import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.compose)
    alias(libs.plugins.conveyor)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.multiplatform)
}

group = rootProject.extra["groupName"].toString()
version = rootProject.extra["versionName"].toString()

val javaVersionEnum: JavaVersion = rootProject.extra["javaVersionEnum"] as JavaVersion
val jvmTargetVersion = JvmTarget.fromTarget(javaVersionEnum.toString())
val appVersionCode: Int = rootProject.extra["versionCode"] as Int
val appVersionName: String = rootProject.extra["versionName"].toString()
val appName: String = rootProject.extra["appName"].toString()
val packageId: String = rootProject.extra["packageName"].toString()

kotlin {
    jvm {
        compilerOptions {
            jvmTarget.set(jvmTargetVersion)
        }
    }

    sourceSets {
        jvmMain.dependencies {
            implementation(project(":common"))
            implementation(compose.desktop.currentOs)
            implementation(libs.jna)
            implementation(libs.jna.platform)
        }
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    compilerOptions {
        jvmTarget.set(jvmTargetVersion)
    }
}

tasks.withType<org.gradle.jvm.tasks.Jar> {
    exclude("META-INF/*.RSA", "META-INF/*.DSA", "META-INF/*.SF")
}

compose.desktop {
    application {
        mainClass = "app.vercel.newwaycommunity.MainKt"
        jvmArgs("-Dapp.version.code=$appVersionCode", "-Dapp.version.name=$appVersionName")

        buildTypes.release.proguard {
            isEnabled.set(false)
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = appName
            packageVersion = appVersionName
            description = appName
            vendor = appName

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
                menuGroup = appName
                upgradeUuid = "8f5cf500-2026-4a11-9b00-000000000001"
                iconFile.set(project.file("src/jvmMain/resources/icon.ico"))
            }
            macOS {
                bundleID = packageId
                iconFile.set(project.file("src/jvmMain/resources/icon.icns"))
            }
            linux {
                packageName = "newwaycommunity"
                iconFile.set(project.file("src/jvmMain/resources/icon.png"))
            }
        }
    }
}

project.configurations.create("desktopRuntimeClasspath") {
    extendsFrom(project.configurations.findByName("jvmRuntimeClasspath")!!)
}

tasks.named<hydraulic.conveyor.gradle.WriteConveyorConfigTask>("writeConveyorConfig") {
    dependsOn(tasks.named("build"))

    doLast {
        val config = StringBuilder()
        config.appendLine("app.fsname = newwaycommunity")
        config.appendLine("app.display-name = $appName")
        config.appendLine("app.rdns-name = $packageId")
        destination.get().asFile.appendText(config.toString())
    }
}

dependencies {
    linuxAarch64(libs.compose.linux.arm64)
    linuxAmd64(libs.compose.linux.x64)
    macAarch64(libs.compose.macos.arm64)
    macAmd64(libs.compose.macos.x64)
    windowsAarch64(libs.compose.windows.arm64)
    windowsAmd64(libs.compose.windows.x64)
}
