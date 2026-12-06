import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

// Nilai ini bisa dioverride saat CI: -PtanikuVersionCode=2 -PtanikuVersionName=1.1.0
// atau lewat environment TANIKU_VERSION_CODE / TANIKU_VERSION_NAME.
val appVersionCode = (
    System.getenv("TANIKU_VERSION_CODE")
        ?: findProperty("tanikuVersionCode")?.toString()
        ?: "20000"
    ).toInt()
val appVersionName = System.getenv("TANIKU_VERSION_NAME")
    ?: findProperty("tanikuVersionName")?.toString()
    ?: "2.0.0"

android {
    namespace = "com.taniku.app"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    buildFeatures {
        buildConfig = true
        compose = true
    }

    defaultConfig {
        applicationId = "com.taniku.app"
        minSdk = 24
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName

        // Alamat API Taniku. Bisa dioverride saat build:
        // -PtanikuApiBase=https://domain-lain/api
        val apiBase = (findProperty("tanikuApiBase") ?: "https://taniku.infinityfree.me/api").toString()
        buildConfigField("String", "API_BASE_URL", "\"$apiBase\"")
        buildConfigField("String", "SITE_URL", "\"https://taniku.infinityfree.me/\"")
        buildConfigField(
            "String",
            "APK_URL",
            "\"https://github.com/itahbtw/taniku/releases/latest/download/taniku.apk\"",
        )
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // BOM 2026.09.00 = Compose 1.12.1, kompatibel dengan compileSdk 37.0
    // (BOM 2026.11+ membutuhkan platform 37.1).
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
}
