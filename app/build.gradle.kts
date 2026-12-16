plugins {
    id("amaranto.android.application")
    id("amaranto.android.compose")
    id("amaranto.android.hilt")
}

android {
    namespace = "com.amaranto.app"

    defaultConfig {
        applicationId = "com.amaranto.app"
        versionCode = 100
        versionName = "0.66.0"
    }

    buildFeatures {
        // La versión se muestra en "Acerca de".
        buildConfig = true
    }

    // La clave de firma no está en el repositorio: GitHub Actions la deja en un archivo temporal
    // y avisa dónde con estas dos variables. Sin ellas, el APK de publicación sale sin firmar.
    val llave = providers.environmentVariable("AMARANTO_LLAVE").orNull
    val clave = providers.environmentVariable("AMARANTO_CLAVE").orNull
    if (llave != null && clave != null) {
        signingConfigs {
            create("amaranto") {
                storeFile = file(llave)
                storeType = "pkcs12"
                storePassword = clave
                keyAlias = "amaranto"
                keyPassword = clave
            }
        }
    }

    buildTypes {
        release {
            // La optimización se configura en la fase de lanzamiento (Parte 5).
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("amaranto")
        }
    }
}

dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":data"))
    implementation(project(":feature:home"))
    implementation(project(":feature:library"))
    implementation(project(":feature:templates"))
    implementation(project(":feature:settings"))
    implementation(project(":core:docx"))
    implementation(project(":feature:editor"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
}
