import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "io.github.kurdojotaro.picadoosh"
    compileSdk = 35
    // Opt-in isolated fixture instrumentation; normal Android tests still target debug.
    testBuildType = if (providers.gradleProperty("picadoosh.st01AndroidTest").orNull == "true") {
        "st01"
    } else {
        "debug"
    }

    defaultConfig {
        applicationId = "io.github.kurdojotaro.picadoosh"
        minSdk = 35
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.0-rc1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        create("st01") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".st01"
            versionNameSuffix = "-st01"
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("debug")
        }
    }

    sourceSets.getByName("st01") {
        manifest.srcFile("src/st01/AndroidManifest.xml")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents {
    onVariants(selector().withBuildType("st01")) { variant ->
        variant.sources.kotlin?.addStaticSourceDirectory("src/debug/java")
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(project(":core:contracts"))
    implementation(project(":core:storage"))
    implementation(project(":feature:ai"))
    implementation(project(":feature:ai-runtime"))

    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}
