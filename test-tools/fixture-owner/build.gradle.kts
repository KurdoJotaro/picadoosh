import org.gradle.api.tasks.testing.Test
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.kurdojotaro.picadoosh.fixtureowner"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.kurdojotaro.picadoosh.fixtureowner"
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-m0-02d1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

tasks.withType<Test>().configureEach {
    systemProperty(
        "picadoosh.fixture.assetsDirectory",
        layout.projectDirectory.dir("src/main/assets").asFile.absolutePath,
    )
}

dependencies {
    implementation(project(":core:contracts"))
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
