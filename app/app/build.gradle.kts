plugins {
    alias(libs.plugins.android.application)
}

// --- Pliki modelu ---------------------------------------------------------------------
// Notebook (sekcja 11) zapisuje waste_classifier.onnx, labels.txt, bin_mapping.json
// i model_info.json do folderu model/ w repozytorium (obok folderu app/).
// Jeżeli tam są, trafiają do APK automatycznie. Można też skopiować je ręcznie
// do app/src/main/assets/ (wtedy ta kopia ma pierwszeństwo).
val modelFile = "waste_classifier.onnx"
val repoModelDir: File = rootProject.file("../model")
val modelInAssets = file("src/main/assets/$modelFile").exists()
val modelInRepo = File(repoModelDir, modelFile).exists()
if (!modelInAssets && !modelInRepo) {
    logger.warn(
        "TrashCam: brak pliku $modelFile ani w ${repoModelDir.absolutePath}, ani w app/src/main/assets. " +
            "Aplikacja się zbuduje, ale pokaże tylko komunikat o braku modelu. " +
            "Skopiuj pliki z sekcji 11 notebooka do folderu model/ i zbuduj ponownie.",
    )
}

android {
    namespace = "pl.trashcam"
    compileSdk = 37

    defaultConfig {
        applicationId = "pl.trashcam"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }
}

androidComponents {
    onVariants { variant ->
        if (!modelInAssets && modelInRepo) {
            variant.sources.assets?.addStaticSourceDirectory(repoModelDir.absolutePath)
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity)

    // kamera
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)

    // model z notebooka (ONNX)
    implementation(libs.onnxruntime.android)

    testImplementation(libs.junit)
}
