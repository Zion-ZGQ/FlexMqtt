pluginManagement {
    repositories {
        // 🎯 1. 优先从阿里云镜像下载 Gradle 插件与核心依赖
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }

        // 🎯 2. 腾讯云镜像作为高可用备用节点（防止阿里云单点闪断）
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }

        // 3. 官方源作为最底层的兜底（去掉严格的 content 限制，交由镜像优先拦截）
        google()
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    // Toolchain 自动下载 JDK 的插件
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    // 强制所有子模块统一使用此处的仓库配置，严禁子模块私自配置 mavenCentral()
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // 🎯 1. 阿里云公共聚合源 (Central + JCenter)
        maven { url = uri("https://maven.aliyun.com/repository/public") }

        // 🎯 2. 阿里云 Google 镜像 (Android SDK / Jetpack)
        maven { url = uri("https://maven.aliyun.com/repository/google") }

        // 🎯 3. 腾讯云备用源
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }

        // 4. 官方源兜底
        google()
        mavenCentral()
    }
}

// 包含复合构建
includeBuild("build-logic")

// 项目架构拓扑定义
rootProject.name = "FlexMqttDemo"
include(":app")
include(":flex-mqtt-core")
include(":flex-mqtt-engine-paho")
include(":flex-mqtt-engine-hivemq")