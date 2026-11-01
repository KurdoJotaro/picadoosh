plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.kurdojotaro.picadoosh.core.storage"
    compileSdk = 35
    enableKotlin = false

    defaultConfig {
        minSdk = 35
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:contracts"))
}
