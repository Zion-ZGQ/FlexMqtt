plugins {
    alias(libs.plugins.android.library)
    id("flex.android.publish")
    // 🎯 1. 只需要这一个发布插件就足够了，它会接管一切！
//    id("com.vanniktech.maven.publish")
//    id("signing")
}
// 🎯 【终极降维打击】：直接在模块最顶部，把整个 build 目录强行掰正为纯正斜杠的 File 对象！
// 这样插件在底层怎么拿、怎么拼 URI，都绝对是标准的 file:///E:/...
//project.buildDir = file(project.buildDir.absolutePath.replace("\\", "/"))
// 🎯 【给本地打包加装GPS定位】：强行指定 Gradle 本地发布时的全网唯一坐标！
//group = "io.github.zion-zgq"
//version = "1.0.0"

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
}
// 🎯 2. 用这个现代的配置块替代你刚才发的全部旧代码！
//mavenPublishing {
//
////    publishToMavenCentral(com.vanniktech.maven.publish.SonatypeHost.CENTRAL_PORTAL)
//    // ⚠️ 注意：这里的第一个参数（GroupId）必须改成你刚才在 Sonatype 网站上成功验证通过的 Namespace！
//    // 比如你验证的是 io.github.zionmqtt，这里就必须填 "io.github.zionmqtt"，绝对不能再写 com.github 了！
//    coordinates("io.github.zion-zgq", "flex-mqtt-core", "1.0.0")
//
//    // 中央仓库硬性要求的开源协议和项目描述（没有这些，Sonatype 审核会直接拦截）
//    pom {
//        name.set("FlexMQTT Core")
//        description.set("A high-availability, responsive MQTT client SDK for Android 5.0+, built upon Eclipse Paho and HiveMQ MQTT Client.")
//        inceptionYear.set("2026")
//        url.set("https://github.com/Zion-ZGQ/FlexMqtt")
//        licenses {
//            license {
//                name.set("The Apache License, Version 2.0")
//                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
//            }
//        }
//        // 开发者信息
//        developers {
//            developer {
//                id.set("Zion-ZGQ")
//                name.set("ZGQ")
//                email.set("1102564948@qq.com")
//            }
//        }
//        scm {
//            // 只读网络通道
//            connection.set("scm:git:github.com/Zion-ZGQ/FlexMqtt.git")
//            // 核心开发者写入通道
//            developerConnection.set("scm:git:ssh://github.com/Zion-ZGQ/FlexMqtt.git")
//            // 网页浏览地址
//            url.set("https://github.com/Zion-ZGQ/FlexMqtt/tree/main")
//        }
//    }
//
//    // 自动打包 Android 的 release 变体和源码
//    configure(
//        com.vanniktech.maven.publish.AndroidSingleVariantLibrary(
//            variant = "release",      // 告诉插件只打包 release 变体
//            sourcesJar = true,        // 全自动为你打包源码包
//            publishJavadocJar = false // 禁用 Javadoc 生产（因为我们没有大面积写标准的 Javadoc）
//        )
//    )
//}
//
//// 🚀 【Windows 玩家的终极救星】：直接调用 Gradle 官方原生的网络发布闭包！
//// 这样打包产物会直接通过 HTTPS 网络流发送给中央仓库，彻底消灭本地 file:// 路径报错！
//publishing {
//    repositories {
//        maven {
//            name = "LocalBundle"
//            // 🎯 直接定位到你 E 盘项目编译目录下的一个干净的 repo 文件夹
//            url = uri("E:/workspace2/FlexMqttDemo/build/repo")
//        }
//    }
//}
//// 🎯 强行命令：不管发到哪，必须调用 Windows 本地的 GPG 命令行进行全量签名！
//signing {
//    useGpgCmd() // 自动寻找你电脑里安装的 gpg.exe (Kleopatra)
//    sign(publishing.publications)
//}

dependencies {

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)

//    implementation(libs.androidx.appcompat)
//    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}