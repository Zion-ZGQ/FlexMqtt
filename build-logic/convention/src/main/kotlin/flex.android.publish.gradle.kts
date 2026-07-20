import com.vanniktech.maven.publish.MavenPublishBaseExtension
import com.vanniktech.maven.publish.AndroidSingleVariantLibrary
import org.gradle.plugins.signing.SigningExtension
import org.gradle.api.publish.PublishingExtension

// 1. 自动为引入此插件的子模块勾选底层官方插件
plugins {
    id("com.vanniktech.maven.publish")
    id("signing")
}
// 过去主项目的版本信息源
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

// 发布时的分组信息
group = "io.github.zion-zgq"

// ****获取版本信息中的版本号，可以直接填写对应的id，也可以通过下面的方式将项目的名称自动转换。****

// 获取子模块的横杠名（如 flex-mqtt-core）自动转为小驼峰（如 flexMqttCore）
val tomlVersionKey = project.name.split("-").mapIndexed { index, s ->
    if (index == 0) s else s.replaceFirstChar { it.uppercase() }
}.joinToString("")
// 在版本信息源中读取项目对应的版本号
val versionOpt = libs.findVersion(tomlVersionKey)
version = if (versionOpt.isPresent) versionOpt.get().requiredVersion else "1.0.0"

// 发布配置
extensions.configure<MavenPublishBaseExtension> {
    // 指明发布到manven
    publishToMavenCentral()
    // 通知 Vanniktech 插件，我们要启用签名流程
    // 它会自动把编译出的 aar, sources.jar, javadoc.jar 全部加入待签名队列
//    signAllPublications()
    // 指明Maven仓库的唯一id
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
            variant = "release"
        )
    )
}

// ==================== 🏠 追加：本地独立文件夹全量卸货通道 ====================
extensions.configure<PublishingExtension> {
    repositories {
        maven {
            name = "LocalBundle"
            // 定位到你当前主项目根目录的 build/repo 下
            // 彻底告别写死路径，放到项目的目录中
            url = uri("${rootProject.projectDir}/build/repo")
        }
    }
}

// 全局统一的数字钢印签名（自适应云端 GitHub Actions 或本地 Windows 环境）
extensions.configure<SigningExtension> {
    useGpgCmd() // 自动寻找你电脑里安装的 gpg.exe (Kleopatra)
    sign(extensions.getByType<PublishingExtension>().publications)
}
