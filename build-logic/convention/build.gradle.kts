plugins {
    `kotlin-dsl` // 🎯 开启 Gradle 钦定的 Precompiled Script Plugins 核心黑科技
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.vanniktech.publish) apply false
}

repositories {
    google()
    mavenCentral()
}

// 两种方法，二选一
// 🎯 【核心破局】：因为 build-logic 是独立复合构建，必须用官方基类去后台安全提货！
//val catalog = extensions.getByType<VersionCatalogsExtension>().named("libs")
//
//dependencies {
//    // 🔒 顺着网线直接精准组装物理坐标依赖！对应你 TOML 里的最新别名
//    // 这样，插件里的所有类（包括 SonatypeHost）才会真正 100% 曝光给你的自定义发布脚本！
//    implementation(catalog.findLibrary("android-gradlePlugin").get())
//    implementation(catalog.findLibrary("vanniktech-publish-gradlePlugin").get())
//}

dependencies {
    // 🎯 用 libs 里的定义，彻底消灭硬编码字符串！
    // 提示：确保你的主项目 libs.versions.toml 的 [libraries] 节点下有对应的别名配置
    implementation(libs.android.gradlePlugin)
    implementation(libs.vanniktech.publish.gradlePlugin)
}