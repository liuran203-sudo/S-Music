plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.smusic.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.smusic.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "3.10-beta"
        ndk {
            // 手机常用架构 + x86_64（用于模拟器验证）
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("../keystore/smusic-release.jks")
            storePassword = "smusic2026"
            keyAlias = "smusic"
            keyPassword = "smusic2026"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-process:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.media3:media3-exoplayer:1.6.1")
    implementation("androidx.media3:media3-session:1.6.1")
    implementation("androidx.media3:media3-common:1.6.1")
    implementation("wang.harlon.quickjs:wrapper-android:2.4.0")

    // ── 液态玻璃 / 形状 / 动态取色（按 legado-with-MD3 的依赖与写法） ──
    // AndroidLiquidGlass（Kyant0/AndroidLiquidGlass）：vibrancy / blur / lens / Highlight / Shadow
    implementation("io.github.kyant0:backdrop:2.0.1")
    // Shapes（Kyant0/Shapes）：ContinuousCapsule 连续胶囊
    implementation("io.github.kyant0:capsule:2.1.3")
    // MaterialKolor：Material 3 动态取色（Monet 调色板生成）
    implementation("com.materialkolor:material-kolor-material3:6.1.0")

    // ── 真实 UI 组件库 ──────────────────────────────────────
    // Miuix（HyperOS / 小米澎湃 OS 风格）：https://compose-miuix-ui.github.io/miuix/zh_CN/
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc06")
    // Miuix 原生模糊/玻璃：LayerBackdrop + progressiveTextureBlur + CapsuleLensShader（运行时按 API 33 降级）
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-glass-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-material-android:0.9.5-rc06")
    // COUI（ColorOS 17 风格）：https://suqi8.github.io/coui/zh_CN/
    implementation("io.github.suqi8.coui.kmp:coui-ui-android:2.3.0")
    implementation("io.github.suqi8.coui.kmp:coui-preference-android:2.3.0")
    implementation("io.github.suqi8.coui.kmp:coui-icons-android:2.3.0")
    // COUI 原生模糊（Backdrop 采样 + 材质模糊，运行时按 API 34 降级）
    implementation("io.github.suqi8.coui.kmp:coui-blur-android:2.3.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}