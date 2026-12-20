// 稳定组合：AGP 8.5.2 + Kotlin 1.9.24 + KSP 1.9.24-1.0.20 + Gradle 8.7
// 升级时请成对升级 AGP / Kotlin / KSP / Compose Compiler，不要混搭。
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    id("com.google.devtools.ksp") version "1.9.24-1.0.20" apply false
    id("com.google.dagger.hilt.android") version "2.51.1" apply false
}
