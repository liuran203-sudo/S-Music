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
        versionCode = 10
        versionName = "3.4-beta"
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

    // ── 真实 UI 组件库 ──────────────────────────────────────
    // Miuix（HyperOS / 小米澎湃 OS 风格）：https://compose-miuix-ui.github.io/miuix/zh_CN/
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.5-rc06")
    implementation("top.yukonga.miuix.kmp:miuix-icons-symbol-android:0.9.5-rc06")
    // 注：不引入 miuix-glass（其依赖的 miuix-blur minSdk=33）；液态玻璃使用自研三档降级实现，兼容 minSdk 26
    // COUI（ColorOS 17 风格）：https://suqi8.github.io/coui/zh_CN/
    implementation("io.github.suqi8.coui.kmp:coui-ui-android:2.3.0")
    implementation("io.github.suqi8.coui.kmp:coui-preference-android:2.3.0")
    implementation("io.github.suqi8.coui.kmp:coui-icons-android:2.3.0")
    // 注：不引入 coui-blur-android（其 minSdk=33）；液态玻璃使用自研三档降级实现，兼容 minSdk 26

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}