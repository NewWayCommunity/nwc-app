plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
}

val compileSdkVersion: Int = rootProject.extra["compileSdk"] as Int
val targetSdkVersion: Int = rootProject.extra["targetSdk"] as Int
val minSdkVersion: Int = rootProject.extra["minSdk"] as Int
val appVersionCode: Int = rootProject.extra["versionCode"] as Int
val appVersionName: String = rootProject.extra["versionName"] as String
val javaVersionEnum: JavaVersion = rootProject.extra["javaVersionEnum"] as JavaVersion

android {
    namespace = rootProject.extra["packageName"].toString()
    compileSdk {
        version = release(compileSdkVersion) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = rootProject.extra["packageName"].toString()
        minSdk = minSdkVersion
        targetSdk = targetSdkVersion
        versionCode = appVersionCode
        versionName = appVersionName

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val envPath = System.getenv("KEYSTORE_PATH") ?: "nwc-release-key.jks"
            val envPassword = System.getenv("KEYSTORE_PASSWORD") ?: ""

            storeFile = file(envPath)
            storePassword = envPassword
            keyAlias = "nwc-app"
            keyPassword = envPassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = javaVersionEnum
        targetCompatibility = javaVersionEnum
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
}
