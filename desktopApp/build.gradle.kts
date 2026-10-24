import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)
}

compose.desktop {
    application {
        mainClass = "org.example.project.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            packageName = "Biblioteka"
            description = "Prywatna biblioteka książek"
            packageVersion = "1.0.0"
            // Keep a compact bundled Java runtime (no separate Java install needed).
            modules("java.sql", "java.naming", "java.net.http", "jdk.crypto.ec")
            windows {
                iconFile.set(project.file("src/main/resources/biblioteka.ico"))
                menuGroup = "Biblioteka"
                menu = true
                shortcut = true
                dirChooser = true
                perUserInstall = true
                // Stable UpgradeCode so newer installers can replace an older one.
                upgradeUuid = "4ca8ab5a-3ac6-448d-bb42-fb5bc2d1849d"
            }
        }
    }
}