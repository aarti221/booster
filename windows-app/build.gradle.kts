plugins {
    kotlin("jvm") version "1.9.25"
    application
}

dependencies {
    implementation(project(":core-common"))
    testImplementation(kotlin("test"))
}

application { mainClass.set("peakride.windows.MainKt") }

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach { kotlinOptions { jvmTarget = "17" } }
tasks.withType<JavaCompile>().configureEach { sourceCompatibility = "17"; targetCompatibility = "17" }
