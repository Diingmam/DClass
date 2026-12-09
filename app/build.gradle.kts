import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) {
        keystorePropsFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.diing.helper"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.diing.helper"
        minSdk = 26
        targetSdk = 35
        versionCode = 141
        versionName = "1.41"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // 更新检查地址：换托管/CDN 只改这一行，不用动 Kotlin 代码
        buildConfigField(
            "String",
            "UPDATE_MANIFEST_URL",
            "\"https://raw.giteeusercontent.com/diingmam/kechengbiao/raw/master/version.json?signature=zEhkT8tGghG1oJm0ObPxjPl4TRmEoei2haEyzyRRAWnup-sWRM_6IEQqs9Cns0j48CCdFYP2x0vgeIV5gRDHD-YeIvfhzVpD2DafOTP6WPjdLMEXUMXz4y4AOqJxevROSlRPZKkrPdHnwF9ZGsXQslMhXjdbUqhV01TBRVT4TNUNu7VUc-DQF6jMELiKPMpLNFN9WGkxYO_Cwyb1Bd5i71uRTuxakIH8Vwba0STX8-EDnKR9UjYB1wXCCoa9eb1HqvpkxpkGse56yuB9XOyZKZMSjCL-8mWQyHIp-vbC6oB4mEQiVl6WIh3t5Q%3D%3D\""
        )
    }

    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (keystorePropsFile.exists()) {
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    // 真实背景模糊/玻璃材质：优先 Android 12+ RenderEffect，旧版本自动使用半透明降级
    implementation("dev.chrisbanes.haze:haze:1.0.0")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.webkit:webkit:1.12.1")

    // 课表 HTML 解析（跟 WakeUp 一样用 jsoup 走 DOM，而不是在 JS 里硬解）
    implementation(files("libs/jsoup-1.17.2.jar"))

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.room:room-testing:2.6.1")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}


