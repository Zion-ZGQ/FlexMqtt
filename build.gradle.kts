// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.android.library) apply false
//    alias(libs.plugins.vanniktech.publish) apply false
//    id("signing")
}
// ==================== 架构师全局依赖锁死策略 ====================
//subprojects {
//    configurations.all {
//        resolutionStrategy {
//            // 强行把全项目所有的 kotlinx-coroutines 统一锁死在 1.7.3，防止版本割裂导致 Android 5.0 闪退
//            eachDependency {
//                if (requested.group == "org.jetbrains.kotlinx" && requested.name.startsWith("kotlinx-coroutines")) {
//                    useVersion("1.7.3")
//                    because("为了完美兼容 Android 5.0 设备，由架构层强制对齐协程版本")
//                }
//            }
//        }
//    }
//}