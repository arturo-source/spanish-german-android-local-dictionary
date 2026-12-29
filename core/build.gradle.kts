plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    api(libs.androidx.sqlite)
    testImplementation(libs.androidx.sqlite.bundled)
    testImplementation(libs.junit)
}

tasks.test {
    // The tests run against the very same database that ships in the APK.
    val asset = rootProject.layout.projectDirectory.file("app/src/main/assets/dictionary.bin")
    val vectors = rootProject.layout.projectDirectory.file("tools/dictionary/normalization_vectors.json")
    inputs.files(asset, vectors)
    systemProperty("dictionary.asset", asset.asFile.path)
    systemProperty("normalization.vectors", vectors.asFile.path)
    testLogging { showStandardStreams = true }
}
