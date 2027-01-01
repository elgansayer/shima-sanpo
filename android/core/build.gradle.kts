plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin { jvmToolchain(21) }

dependencies {
    api(libs.kotlinx.serialization.json)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kuromoji.ipadic)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

tasks.test {
    // Golden data lives beside the Android project in ../data.
    systemProperty("ri.dataDir", rootProject.file("../data").absolutePath)
    // The island pack spec and its conformance examples live in ../spec.
    systemProperty("ri.specDir", rootProject.file("../spec").absolutePath)
    // AndroidCallsTest compares the compiled classes with the SDK's table of API levels.
    systemProperty("ri.classesDir", layout.buildDirectory.dir("classes/kotlin/main").get().asFile.absolutePath)
    val platforms = providers.environmentVariable("ANDROID_HOME").orNull?.let { file(it).resolve("platforms") }
    platforms?.listFiles().orEmpty().map { it.resolve("data/api-versions.xml") }.filter { it.isFile }.maxOrNull()
        ?.let { systemProperty("ri.apiVersions", it.absolutePath) }
    maxHeapSize = "2g"
    testLogging { events("failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

// The documented check is `./gradlew clean testDebugUnitTest lintDebug assembleDebug`. This pure
// JVM module has no build variants, so `testDebugUnitTest` here simply runs its unit tests.
tasks.register("testDebugUnitTest") {
    group = "verification"
    description = "Runs the core unit tests (alias of test for the Android-style check command)."
    dependsOn(tasks.named("test"))
}
