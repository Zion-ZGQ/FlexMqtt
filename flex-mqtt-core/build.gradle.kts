plugins {
    alias(libs.plugins.android.library)
    // 🎯 1. 只需要这一个发布插件就足够了，它会接管一切！
    id("com.vanniktech.maven.publish")
}

android {
    namespace = "com.zion.flexmqtt.core"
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

    // 🎯 2. 必须告诉 Gradle，发布时打包哪种变体（通常是 release 生产版）
    publishing {
        singleVariant("release") {
            withSourcesJar() // 顺便打包源码，别人引入时按 Ctrl 就能看到你的注释
        }
    }
}
// 🎯 2. 用这个现代的配置块替代你刚才发的全部旧代码！
mavenPublishing {
    // ⚠️ 注意：这里的第一个参数（GroupId）必须改成你刚才在 Sonatype 网站上成功验证通过的 Namespace！
    // 比如你验证的是 io.github.zionmqtt，这里就必须填 "io.github.zionmqtt"，绝对不能再写 com.github 了！
    coordinates("io.github.你的github用户名", "flex-mqtt-core", "1.0.0")

    // 中央仓库硬性要求的开源协议和项目描述（没有这些，Sonatype 审核会直接拦截）
    pom {
        name.set("FlexMQTT Core")
        description.set("A high-availability, responsive MQTT client SDK for Android 5.0+.")
        inceptionYear.set("2026")
        url.set("https://github.com/你的用户名/你的仓库名")
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("你的GitHub用户名")
                name.set("你的名字")
                email.set("你的邮箱")
            }
        }
        scm {
            connection.set("scm:git:github.com/你的用户名/你的仓库名.git")
            developerConnection.set("scm:git:ssh://github.com/你的用户名/你的仓库名.git")
            url.set("https://github.com/你的用户名/你的仓库名/tree/main")
        }
    }

    // 自动打包 Android 的 release 变体和源码
    configure(
        com.vanniktech.maven.publish.AndroidSingleVariantLibrary(
            variant = "release",      // 告诉插件只打包 release 变体
            sourcesJar = true,        // 全自动为你打包源码包
            publishJavadocJar = false // 禁用 Javadoc 生产（因为我们没有大面积写标准的 Javadoc）
        )
    )
}

dependencies {

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)

//    implementation(libs.androidx.appcompat)
//    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}