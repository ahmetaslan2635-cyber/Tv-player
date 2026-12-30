plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.ahmet.canlitv.data"
    compileSdk = 37

    defaultConfig {
        minSdk = 23
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core-model"))
    testImplementation(libs.junit)
}
