plugins {
    `kotlin-dsl` // 激活预编译脚本黑科技
    alias(libs.plugins.android.library) apply false //仅引入 Android 编译期 API
    alias(libs.plugins.vanniktech.publish) apply false //仅引入 发布插件 编译期 API
}

repositories {
    maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
    maven { url = uri("https://maven.aliyun.com/repository/google") }
    maven { url = uri("https://maven.aliyun.com/repository/public") }
    google() // 说明去哪里下载依赖
    mavenCentral() // 当下面的 dependencies 声明了需要哪些 Jar 包时，去这两个仓库下载。
}

dependencies { //为“编写插件的代码”提供编译期依赖
    // 提示：确保你的主项目 libs.versions.toml 的 [libraries] 节点下有对应的别名配置
    implementation(libs.android.gradlePlugin)
    implementation(libs.vanniktech.publish.gradlePlugin)
}