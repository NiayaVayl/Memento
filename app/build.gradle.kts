import org.gradle.api.tasks.Sync
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.memento.app"
    compileSdk = 36
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "com.memento.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            // Phase 7 optimized release build. For local install/demo it is signed with the
            // Android debug key; replace this signingConfig with a private release keystore
            // before any production distribution.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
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
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    sourceSets {
        getByName("main") {
            // The model is fetched into .tools/models (git-ignored) and copied here at build
            // time; a missing model simply leaves the asset absent so builds/tests still work
            // and the engine reports MODEL_UNAVAILABLE at runtime.
            assets.srcDir(layout.buildDirectory.dir("generated/asrAssets"))
        }
    }
}

/**
 * Copies the Phase 1-validated SenseVoice model files into generated assets. The 257 MB model is
 * intentionally not committed; run `python scripts/fetch_models.py` before building to bundle it.
 * If the files are absent this task is a no-op and the APK is built without ASR assets.
 */
val syncAsrAssets = tasks.register<Sync>("syncAsrAssets") {
    from(rootProject.layout.projectDirectory.dir(".tools/models/sensevoice-small")) {
        include("sensevoice_small_q8.tflite", "tokens.txt", "cmvn.json")
        into("asr")
    }
    from(rootProject.layout.projectDirectory.dir(".tools/models/silero-vad")) {
        include("silero_vad_16k_op15.onnx")
        into("asr")
    }
    from(rootProject.layout.projectDirectory.dir(".tools/models/bge-small-zh")) {
        include("model_quantized.onnx", "vocab.txt")
        into("title")
    }
    into(layout.buildDirectory.dir("generated/asrAssets"))
    // Re-run when the fetched files appear/disappear or change.
    inputs.files(
        rootProject.layout.projectDirectory
            .dir(".tools/models/sensevoice-small")
            .file("sensevoice_small_q8.tflite"),
        rootProject.layout.projectDirectory
            .dir(".tools/models/sensevoice-small")
            .file("tokens.txt"),
        rootProject.layout.projectDirectory
            .dir(".tools/models/sensevoice-small")
            .file("cmvn.json"),
    )
}

tasks.named("preBuild") {
    dependsOn(syncAsrAssets)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Export Room schemas so future migrations can be written and reviewed as JSON diffs.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)

    // Local ASR runtime (LiteRT Android). 2.1.6 is the newest release compatible with the
    // project's Kotlin 2.2.21 compiler; see docs/MODEL_REPORT.md §5.5.
    implementation(libs.litert)

    // Allow the same pinned AAR to be provisioned offline alongside the title model.
    val ort = rootProject.file(".tools/onnxruntime-android-1.22.0.aar")
    if (ort.exists()) implementation(files(ort))
    else implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")

    // Phase 4 local note persistence (Room/SQLite).
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
