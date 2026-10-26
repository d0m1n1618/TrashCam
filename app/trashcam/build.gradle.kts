plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "io.github.d0m1n1618.trashcam"
    compileSdk = 34

    defaultConfig {
        applicationId = "io.github.d0m1n1618.trashcam"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    // Pliki modelu (waste_classifier.tflite, labels.txt, bin_mapping.json, model_info.json)
    // są brane prosto z folderu model/ w repozytorium, więc nie trzeba ich kopiować do aplikacji.
    sourceSets {
        getByName("main") {
            assets.srcDirs("src/main/assets", "../../model")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")

    val cameraxVersion = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // LiteRT (dawniej TensorFlow Lite): klasa org.tensorflow.lite.Interpreter
    implementation("com.google.ai.edge.litert:litert:1.4.2")
}
