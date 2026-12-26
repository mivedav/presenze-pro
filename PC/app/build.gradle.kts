import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}

group = "com.presenzepro"
version = "1.0.4"

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")

    testImplementation(kotlin("test-junit5"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

compose.desktop {
    application {
        mainClass = "com.presenzepro.pc.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "Presenze Pro"
            packageVersion = "1.0.4"
            description = "Presenze Pro - gestione presenze, abbonamenti, ingressi e corsi"
            vendor = "Presenze Pro"
            windows {
                iconFile.set(project.file("../presenze-pro.ico"))
                menuGroup = "Presenze Pro"
                shortcut = true
                dirChooser = true
                upgradeUuid = "7f6d5f0e-9d0d-4f0e-9d1a-5f4a3b2c1d0e"
            }
        }
    }
}
