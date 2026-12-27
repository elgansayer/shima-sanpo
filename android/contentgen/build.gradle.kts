plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":core"))
    implementation(libs.sqlite.jdbc)
    testImplementation(libs.junit)
}

application { mainClass.set("com.elgansayer.shimasanpo.contentgen.MainKt") }

tasks.register<JavaExec>("speechLines") {
    group = "content"
    description = "Lists every Japanese line the app speaks, per level, for tools/voice-packs/build.py."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("com.elgansayer.shimasanpo.contentgen.SpeechLinesKt")
    args(rootProject.file("../data").path, layout.buildDirectory.dir("speech-lines").get().asFile.path)
}
