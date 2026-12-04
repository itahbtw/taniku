import java.util.Properties

plugins {
    id("com.android.application")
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
        ?: "10205"
    ).toInt()
val appVersionName = System.getenv("TANIKU_VERSION_NAME")
    ?: findProperty("tanikuVersionName")?.toString()
    ?: "1.2.5"

android {
    namespace = "com.taniku.app"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.taniku.app"
        minSdk = 24
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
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
    implementation("androidx.webkit:webkit:1.14.0")
    implementation("androidx.activity:activity:1.10.1")
}

val syncWebAssets = tasks.register<Copy>("syncWebAssets") {
    from(rootProject.file("index.html"))
    from(rootProject.file("styles.css"))
    from(rootProject.file("app.js"))
    from(rootProject.file("chart.umd.min.js"))
    into(layout.projectDirectory.dir("src/main/assets"))
}

tasks.named("preBuild") {
    dependsOn(syncWebAssets)
}
