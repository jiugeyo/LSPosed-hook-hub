import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 构建时把根目录 CHANGELOG.md 同步到生成 assets，供「关于与设置」副页读取
val generatedAssetsDir = layout.buildDirectory.dir("generated/assets")

val syncChangelogAssets = tasks.register<Copy>("syncChangelogAssets") {
    from(rootProject.file("CHANGELOG.md"))
    into(generatedAssetsDir)
}

tasks.named("preBuild") {
    dependsOn(syncChangelogAssets)
}

android {
    namespace = "com.jiugeyo.hookhub"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.jiugeyo.hookhub"
        minSdk = 24
        targetSdk = 34
        versionCode = 3
        versionName = "1.2.0"
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(generatedAssetsDir)
        }
    }

    // 签名优先级：
    //   1) CI Secrets / 本地环境变量提供的私密 keystore（RELEASE_KEYSTORE_PATH 等）
    //   2) 仓库专用公开 CI 签名 keystore signing/hookhub-ci.p12（非机密，统一构建签名，更新可覆盖安装）
    //   3) debug 签名兜底
    val envKeystore: File? = System.getenv("RELEASE_KEYSTORE_PATH")
        ?.takeIf { it.isNotBlank() }
        ?.let { File(it) }
        ?.takeIf { it.exists() }
    val ciKeystore: File = rootProject.file("signing/hookhub-ci.p12")
    val fixedKeystore: File? = envKeystore ?: ciKeystore.takeIf { it.exists() }

    signingConfigs {
        if (fixedKeystore != null) {
            create("release") {
                storeFile = fixedKeystore
                storePassword = if (envKeystore != null) {
                    System.getenv("RELEASE_KEYSTORE_PASSWORD")
                } else {
                    "hookhub-ci-key-2026"
                }
                keyAlias = if (envKeystore != null) {
                    System.getenv("RELEASE_KEY_ALIAS")
                } else {
                    "hookhub"
                }
                keyPassword = if (envKeystore != null) {
                    System.getenv("RELEASE_KEY_PASSWORD")
                } else {
                    "hookhub-ci-key-2026"
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (fixedKeystore != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    // 仅编译期使用，禁止打包进 APK
    compileOnly(project(":xposed-stub"))
}
