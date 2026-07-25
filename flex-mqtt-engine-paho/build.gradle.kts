plugins {
    id("flex.android.library")
    id("flex.android.publish")
}

android {
    namespace = "com.zion.flexmqtt.engine.paho"
}

dependencies {

//    implementation(project(":flex-mqtt-core"))
    implementation("io.github.zion-zgq:flex-mqtt-core:1.0.0")
    
    implementation(libs.androidx.core.ktx)
    implementation(libs.paho.mqtt)
    implementation(libs.kotlinx.coroutines.android)

//    implementation(libs.androidx.appcompat)
//    implementation(libs.material)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}