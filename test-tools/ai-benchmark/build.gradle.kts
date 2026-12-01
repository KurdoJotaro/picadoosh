import org.gradle.api.tasks.Sync

val m004BenchmarkAssets = layout.buildDirectory.dir("generated/m0-04-benchmark-assets")
val prepareM004BenchmarkAssets = tasks.register<Sync>("prepareM004BenchmarkAssets") {
    from(rootProject.file("docs/M0-04_BENCHMARK_SCENES.tsv"))
    from(rootProject.file("docs/M0-04_BENCHMARK_QUERIES.tsv"))
    from(rootProject.file("docs/AI_SEARCH_QUALITY_PROBES.tsv"))
    from(rootProject.file("docs/AI_EVALUATION_DATASET_v1.tsv"))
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
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    // Pinned official runtime used only by this isolated testOnly target APK.
    // JNI must live in the instrumented target's nativeLibraryDir, not only in the test APK.
    implementation(libs.litertlm.android)
}

tasks.matching { task ->
    (task.name.startsWith("merge") && task.name.endsWith("Assets")) ||
        task.name.contains("lint", ignoreCase = true)
}.configureEach {
    dependsOn(prepareM004BenchmarkAssets)
}
