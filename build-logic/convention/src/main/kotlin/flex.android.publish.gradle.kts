import com.vanniktech.maven.publish.MavenPublishBaseExtension
import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import org.gradle.plugins.signing.SigningExtension
import org.gradle.api.publish.PublishingExtension

// 1. 自动为引入此插件的子模块勾选底层官方插件
plugins {
    id("com.vanniktech.maven.publish")
    id("signing")
}
// 🎯 【高阶魔法】：安全地在自定义插件中掏出共享的 Version Catalog 大盘
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

// 2. 灌注全局共享的坐标与版本号（以后升级版本，全工程只需改这里一行！）
group = "io.github.zion-zgq"
// 🎯 比如：你的版本号都不用写死 1.0.0 了，可以直接从 toml 里的某个 version 节点读取！
//version = libs.findVersion("flexMqttVersion").get().requiredVersion
// 🎯【安全修正】：因为你的 TOML 里目前没有 flexMqttVersion，这里咱们先稳妥地直接写死 "1.0.0"
// (以后你想用 TOML 管理，只需去主项目的 toml 里加上 flexMqttVersion = "1.0.0"，再把这行改回去即可)
//version = "1.0.0"

// 🎯 【高阶魔法】：把子模块的横杠名（如 flex-mqtt-core）自动转为小驼峰（如 flexMqttCore）
val tomlVersionKey = project.name.split("-").mapIndexed { index, s ->
    if (index == 0) s else s.replaceFirstChar { it.uppercase() }
}.joinToString("")
// 🎯 【2. 终极安全提取】：利用 isPresent 彻底消除 Java Optional 在 Kotlin 中的一切编译红线
val versionOpt = libs.findVersion(tomlVersionKey)
version = if (versionOpt.isPresent) versionOpt.get().requiredVersion else "1.0.0"

// 3. 跨模块全自动中心化发布配置
extensions.configure<MavenPublishBaseExtension> {
    // 🎯 2. 【核心破局】：直接使用全限定绝对路径！强行拍在编译器脸上，它绝对无法拒绝！
    publishToMavenCentral()

    // 🎯【全自动定位核心】：ArtifactId 直接动态读取当前子模块的文件夹名字！
    // 这样 flex-mqtt-core 文件夹就会自动产出 flex-mqtt-core 库，完全零手工维护！
    coordinates(group.toString(), project.name, version.toString())
    // 中央仓库硬性要求的开源协议和项目描述（没有这些，Sonatype 审核会直接拦截）
    pom {
        name.set("FlexMQTT - ${project.name}")
        description.set("A high-availability, responsive MQTT client SDK sub-module for Android: ${project.name}")
        inceptionYear.set("2026")
        url.set("https://github.com/Zion-ZGQ/FlexMqtt")

        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("Zion-ZGQ")
                name.set("ZGQ")
                email.set("1102564948@qq.com")
            }
        }
        scm {
            // 只读网络通道
            connection.set("scm:git:github.com/Zion-ZGQ/FlexMqtt.git")
            // 核心开发者写入通道
            developerConnection.set("scm:git:ssh://github.com/Zion-ZGQ/FlexMqtt.git")
            // 网页浏览地址
            url.set("https://github.com/Zion-ZGQ/FlexMqtt/tree/main")
        }
    }

    // 统一配置 Android 的发布变体和源码包生成
    configure(
        AndroidSingleVariantLibrary(
            variant = "release",
            sourcesJar = true,
            publishJavadocJar = false
        )
    )
}

// ==================== 🏠 追加：本地独立文件夹全量卸货通道 ====================
extensions.configure<PublishingExtension> {
    repositories {
        maven {
            name = "LocalBundle"
            // 🎯 【高级动态路径】：自动定位到你当前主项目根目录的 build/repo 下
            // 彻底告别写死 E 盘盘符，换到任何人的电脑上都能完美运行！
            url = uri("${rootProject.projectDir}/build/repo")
        }
    }
}

// 4. 全局统一的数字钢印签名（自适应云端 GitHub Actions 或本地 Windows 环境）
extensions.configure<SigningExtension> {
    useGpgCmd() // 自动寻找你电脑里安装的 gpg.exe (Kleopatra)
    sign(extensions.getByType<PublishingExtension>().publications)
}

configurations.all {
    resolutionStrategy {
        // 强行把全项目所有的 kotlinx-coroutines 统一锁死在 1.7.3，防止版本割裂导致 Android 5.0 闪退
        eachDependency {
            if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-coroutines")) {
                useVersion("1.7.3")
                because("为了完美兼容 Android 5.0 设备，由架构层强制对齐协程版本")
            }
        }
    }
}
