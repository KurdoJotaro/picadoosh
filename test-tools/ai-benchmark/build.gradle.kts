import org.gradle.api.tasks.Sync

val m004BenchmarkAssets = layout.buildDirectory.dir("generated/m0-04-benchmark-assets")
val prepareM004BenchmarkAssets = tasks.register<Sync>("prepareM004BenchmarkAssets") {
    from(rootProject.file("docs/M0-04_BENCHMARK_SCENES.tsv"))
    from(rootProject.file("docs/M0-04_BENCHMARK_QUERIES.tsv"))
    into(m004BenchmarkAssets)
}

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.kurdojotaro.picadoosh.testtools.aibenchmark"
    compileSdk = 35
    enableKotlin = false

    defaultConfig {
        applicationId = "io.github.kurdojotaro.picadoosh.testtools.aibenchmark"
        minSdk = 35
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-m0-04"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    @Suppress("DEPRECATION")
    sourceSets.getByName("main").assets.srcDir(m004BenchmarkAssets.get().asFile)

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":feature:ai"))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
}

tasks.matching { task -> task.name.contains("Debug") }.configureEach {
    dependsOn(prepareM004BenchmarkAssets)
}
