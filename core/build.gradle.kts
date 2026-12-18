import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Plain Kotlin: questions, generators and game rules, testable without Android.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(libs.junit)
}

tasks.test {
    useJUnit()
    systemProperty("repo.root", rootDir.absolutePath)
    // The tests read the question file, so a change to it must re-run them.
    inputs.dir(rootProject.file("app/src/main/assets"))
}
