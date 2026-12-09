plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Número de versión: en GitHub Actions usa el número de ejecución,
// así cada APK nuevo se instala encima del anterior.
val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.f7nagix7.isladinamica"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.f7nagix7.isladinamica"
        minSdk = 26
        targetSdk = 35
        versionCode = runNumber
        versionName = "0.1.$runNumber"
    }

    // Firma fija guardada en el repositorio para que las actualizaciones
    // se instalen sin desinstalar la versión anterior.
    signingConfigs {
        create("fija") {
            storeFile = rootProject.file("keystore/isla.jks")
            storePassword = "isladinamica"
            keyAlias = "isla"
            keyPassword = "isladinamica"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("fija")
        }
        debug {
            signingConfig = signingConfigs.getByName("fija")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}
