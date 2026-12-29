plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.ahmet.canlitv.player"
    compileSdk = 37

    defaultConfig {
        minSdk = 23
    }

    lint {
        disable += "UnsafeOptInUsageError"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core-model"))
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.hls)
    implementation(libs.media3.dash)
    implementation(libs.media3.ui)
}
