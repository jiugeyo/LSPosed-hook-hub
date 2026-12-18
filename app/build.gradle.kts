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
        versionCode = 2
        versionName = "1.1.0"
    }

    sourceSets {
        getByName("main") {
            assets.srcDir(generatedAssetsDir)
        }
    }

    val releaseKeystore: File? = System.getenv("RELEASE_KEYSTORE_PATH")
        ?.takeIf { it.isNotBlank() }
        ?.let { File(it) }
        ?.takeIf { it.exists() }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // 有 CI Secrets 时使用固定 release keystore；否则回退 debug 签名
            signingConfig = if (releaseKeystore != null) {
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
