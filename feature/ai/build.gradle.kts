import org.gradle.api.tasks.Sync
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val m004BenchmarkAssets = layout.buildDirectory.dir("generated/m0-04-benchmark-assets")
val prepareM004BenchmarkAssets = tasks.register<Sync>("prepareM004BenchmarkAssets") {
    from(rootProject.file("docs/M0-04_BENCHMARK_SCENES.tsv"))
    from(rootProject.file("docs/M0-04_BENCHMARK_QUERIES.tsv"))
    into(m004BenchmarkAssets)
}

plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.kurdojotaro.picadoosh.feature.ai"
    compileSdk = 35

    defaultConfig {
        minSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets.getByName("androidTest").assets.srcDir(m004BenchmarkAssets.get().asFile)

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

dependencies {
    implementation(project(":core:contracts"))
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

tasks.matching { task -> task.name.contains("DebugAndroidTest") }.configureEach {
    dependsOn(prepareM004BenchmarkAssets)
}
