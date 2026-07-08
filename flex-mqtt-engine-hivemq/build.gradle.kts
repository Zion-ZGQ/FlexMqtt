plugins {
    alias(libs.plugins.android.library)
    id("flex.android.publish")
}

android {
    namespace = "com.zion.flex.mqtt.engine.hivemq"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 21

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        // 🎯 子模块也必须同步打开脱糖开关！
        isCoreLibraryDesugaringEnabled = true

        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

}

dependencies {
    // 🎯 子模块也同步引进来，确保打包时生成 Lambda 桥接类
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")

    implementation(project(":flex-mqtt-core"))
    implementation(libs.hive.mqtt)
    // 2. 引入协程支持
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
//    implementation(libs.androidx.appcompat)
//    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}