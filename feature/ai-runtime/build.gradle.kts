plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.kurdojotaro.picadoosh.feature.ai.runtime"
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
    implementation(project(":feature:ai"))
    implementation(libs.litertlm.android)
}
