plugins {
    alias(libs.plugins.android.library)
    id("flex.android.publish")
}

android {
    namespace = "com.zion.flexmqtt.engine.paho"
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

}

dependencies {

    implementation(project(":flex-mqtt-core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.paho.mqtt)
    implementation(libs.kotlinx.coroutines.android)

//    implementation(libs.androidx.appcompat)
//    implementation(libs.material)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}