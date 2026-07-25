plugins {
    id("flex.android.library")
    id("flex.android.publish")
}

android {
    namespace = "com.zion.flex.mqtt.engine.hivemq"
}

dependencies {
    // 🎯 子模块也同步引进来，确保打包时生成 Lambda 桥接类
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")

//    implementation(project(":flex-mqtt-core"))
    implementation("io.github.zion-zgq:flex-mqtt-core:1.0.0")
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