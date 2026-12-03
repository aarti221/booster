plugins {
    kotlin("multiplatform") version "1.9.23"
}

repositories {
    google()
    mavenCentral()
}

kotlin {
    jvm()
    android()
    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation("com.google.guava:guava:32.1.3-jre")
            }
        }
        val androidMain by getting {
            dependencies {
                // Android-specific entitlement APIs
            }
        }
        val desktopMain by getting {
            dependencies {
                // Desktop-specific entitlement APIs
            }
        }
    }
}