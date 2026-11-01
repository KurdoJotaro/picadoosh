plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.kurdojotaro.picadoosh.feature.ai"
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
    implementation(project(":core:contracts"))
}
