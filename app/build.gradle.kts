plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// İsteğe bağlı sabit imza anahtarı (GitHub Secrets'tan gelir).
val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_PATH")

android {
    namespace = "com.ahmet.canlitv"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ahmet.canlitv"
        minSdk = 23
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0) + 1
        versionName = "0.5.1"

        val channelListUrl = providers.gradleProperty("channelListUrl").get()
        buildConfigField("String", "CHANNEL_LIST_URL", "\"$channelListUrl\"")
    }

    signingConfigs {
        if (keystorePath != null) {
            create("personal") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SIGNING_PASSWORD")
                keyAlias = "canlitv"
                keyPassword = System.getenv("SIGNING_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (keystorePath != null) signingConfig = signingConfigs.getByName("personal")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Depodaki liste, APK'ya yedek olarak derleme sırasında kopyalanır.
    sourceSets {
        getByName("main") { assets.srcDir(rootProject.file("channels")) }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core-data"))
    implementation(project(":core-player"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.activity.compose)
    implementation(libs.tv.material)

    testImplementation(libs.junit)
    testImplementation(libs.media3.exoplayer)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

// Test hatası CI kaydında ayrıntısıyla görünsün (rapor dosyası indirmeden).
tasks.withType<Test>().configureEach {
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}
