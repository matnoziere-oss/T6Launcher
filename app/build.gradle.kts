plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "fr.noziere.t6launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.noziere.t6launcher"
        minSdk = 26
        // L'autoradio tourne sous Android 11 (API 30).
        targetSdk = 30
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signée avec la clé de debug : suffisant pour une installation manuelle.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

// Aucune dépendance externe : uniquement le framework Android + Kotlin,
// pour une appli légère et rapide sur le processeur PX30.
