plugins {
    id("amaranto.android.application")
    id("amaranto.android.compose")
    id("amaranto.android.hilt")
}

android {
    namespace = "com.amaranto.app"

    defaultConfig {
        applicationId = "com.amaranto.app"
        versionCode = 145
        versionName = "0.101.0"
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
            // El APK de lanzamiento se reduce y se optimiza con R8: pesa menos y arranca antes.
            // Las reglas propias están en proguard-rules.pro; el CI prueba este mismo APK en un emulador.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
