// 🎯 【核心追补】：告诉 build-logic 在拉取第三方插件时，去哪里下载工具包
pluginManagement {
    repositories {
        google()            // 👈 补上它，Gradle 就能顺藤摸瓜找到你的 9.2.1 Android 插件了！
        mavenCentral()
        gradlePluginPortal()
    }
}
// 声明构建逻辑自身需要的仓库
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    // 🎯 【核心桥梁】：让 build-logic 共享主项目电脑盘符下的同一个 TOML 配置文件
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
include(":convention") // 引入具体的约定插件模块