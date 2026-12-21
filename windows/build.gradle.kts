import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.12.0"
}

val version = "0.1.0"

kotlin { jvmToolchain(17) }

// El modelo, el motor de edición, la maquetación y el formato .docx son los mismos de Android.
sourceSets.main {
    kotlin.srcDirs(
        "../core/model/src/main/kotlin",
        "../core/engine/src/main/kotlin",
        "../core/layout/src/main/kotlin",
        "../core/docx/src/main/kotlin",
    )
}

// Las mismas letras que en el teléfono (Carlito y Arimo).
val letras by tasks.registering(Copy::class) {
    from("../core/designsystem/src/main/res/font") { include("carlito_*.ttf", "arimo_*.ttf") }
    into(layout.buildDirectory.dir("letras/font"))
}
sourceSets.main { resources.srcDir(files(layout.buildDirectory.dir("letras")).builtBy(letras)) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    systemProperty("demo", rootDir.resolve("../docs/demo/Informe-de-demostracion.docx").path)
    systemProperty("captura", layout.buildDirectory.file("captura.png").get().asFile.path)
}

compose.desktop {
    application {
        mainClass = "com.amaranto.windows.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe)
            packageName = "Amaranto"
            packageVersion = version
            description = "Editor de documentos Amaranto"
            vendor = "Solais22"
            windows {
                iconFile.set(project.file("icono/amaranto.ico"))
                menu = true
                shortcut = true
                perUserInstall = true
                dirChooser = true
                upgradeUuid = "b6a0a7b2-5f0e-4f43-9a57-3b2a1d0c9e11"
            }
        }
    }
}
