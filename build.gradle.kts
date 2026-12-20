extra["versionCode"] = 17
extra["versionName"] = "3.0.3"

extra["compileSdk"] = 37
extra["targetSdk"] = 37
extra["minSdk"] = 24

extra["javaVersionEnum"] = JavaVersion.VERSION_17

extra["groupName"] = "app.vercel.newwaycommunity"
extra["packageName"] = "app.vercel.newwaycommunity"
extra["appName"] = "New Way Community"

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.multiplatform.android.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.conveyor) apply false
    alias(libs.plugins.google.services) apply false
}

group = extra["groupName"].toString()
version = extra["versionName"].toString()
