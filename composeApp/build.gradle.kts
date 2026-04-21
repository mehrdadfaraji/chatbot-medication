import java.util.Properties
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqldelight)
}

// -----------------------------------------------------------------------------
// Secrets: Groq API key lives in `local.properties` (gitignored).
// Read once at configuration time; exposed to:
//   - Android via BuildConfig.GROQ_API_KEY
//   - iOS via a generated Kotlin file (Secrets.kt) in the iosMain source set
// If the key is missing, both sides see an empty string and the runtime
// falls back to FakeAiRepository — so a fresh clone still builds.
// -----------------------------------------------------------------------------
val groqApiKey: String = run {
    val props = Properties()
    val localPropsFile = rootProject.file("local.properties")
    if (localPropsFile.exists()) {
        localPropsFile.inputStream().use { props.load(it) }
    }
    props.getProperty("groq.api.key", "")
}

// -----------------------------------------------------------------------------
// On-device model selection:
// Whatever single `.bin` sits in rootProject's /model/ directory is the model
// the app ships with. Swapping between `gemma-2b-it-gpu-int4.bin` (real
// device) and `gemma-2b-it-cpu-int4.bin` (emulator / simulator) is a pure
// file swap — no code changes. Gradle reads the filename at configuration
// time and bakes it into BuildConfig.GEMMA_MODEL_ASSET_NAME so the runtime
// `assets.open(...)` call resolves correctly.
//
// If /model/ is empty (fresh clone without a model download) we fall back to
// the GPU filename; the APK will still build (sans model) and the on-device
// repo will surface a ModelLoadState.Failed telling the user to drop a .bin
// in place.
// -----------------------------------------------------------------------------
val gemmaModelAssetName: String = run {
    val modelDir = rootProject.file("model")
    val candidate = modelDir.takeIf { it.isDirectory }
        ?.listFiles { f -> f.isFile && f.name.endsWith(".bin") }
        ?.minByOrNull { it.name }
    candidate?.name ?: "gemma-2b-it-cpu-int4.bin"
}

val generatedIosSecretsDir = layout.buildDirectory.dir("generated/iosSecrets/kotlin")

val generateIosSecrets by tasks.registering {
    val keyProvider = provider { groqApiKey }
    val outputDir = generatedIosSecretsDir
    inputs.property("groqApiKey", keyProvider)
    outputs.dir(outputDir)
    doLast {
        val pkgDir = outputDir.get().asFile.resolve("com/example/chatbot")
        pkgDir.mkdirs()
        pkgDir.resolve("Secrets.kt").writeText(
            """
            // GENERATED — DO NOT EDIT.
            // Sourced from `groq.api.key` in local.properties by
            // the :composeApp:generateIosSecrets Gradle task.
            package com.example.chatbot

            internal object Secrets {
                const val GROQ_API_KEY: String = "${keyProvider.get()}"
            }
            """.trimIndent() + "\n",
        )
    }
}

kotlin {
    // Silence the "expect/actual classes are in Beta" warning — we rely
    // on expect classes intentionally (OnDeviceRepository) and accept
    // the Beta status. Can be removed when KT-61573 is stabilised.
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            // Dynamic (not static) so the framework ships in its own
            // MachO image with a two-level namespace. This keeps
            // Compose's bundled Skia isolated from MediaPipe's bundled
            // Skia inside Pods_iosApp — otherwise both static archives
            // merge into Chatbot.debug.dylib, the linker picks one
            // arbitrary copy of every SkCanvas/SkTypeface symbol, and
            // the first Compose text draw crashes with SIGBUS because
            // the object layouts don't match across the two Skia
            // versions. See crash trace in lesson notes for Gemma 2B.
            isStatic = false
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.okhttp)
            // On-device LLM inference (Gemma 2B via MediaPipe).
            // AndroidMain-only because MediaPipe's GenAI tasks ship
            // separate SDKs per platform — iOS uses CocoaPods.
            implementation(libs.mediapipe.tasks.genai)
            // SQLDelight's JVM/Android driver — wraps AOSP SQLite so
            // the generated queries talk to the app's private
            // `medialarm.db` file under `/data/data/.../databases/`.
            implementation(libs.sqldelight.android.driver)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.kotlinxJson)
            // SQLDelight runtime + its Flow adapter. The adapter is
            // what lets `selectAll().asFlow().mapToList(...)` emit a
            // fresh list on every database mutation — the glue that
            // keeps the Home / Schedule screens reactive after the
            // in-memory repos go away.
            implementation(libs.sqldelight.runtime)
            implementation(libs.sqldelight.coroutines)
        }
        iosMain {
            // Wire the generated Secrets.kt into the iOS source set.
            // Passing the task (not just the directory) makes Gradle
            // treat it as a task dependency automatically.
            kotlin.srcDir(generateIosSecrets)
            dependencies {
                implementation(libs.ktor.client.darwin)
                // SQLDelight's native driver uses the Objective-C
                // SQLite.framework that ships with iOS — no extra
                // Pod needed.
                implementation(libs.sqldelight.native.driver)
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}

// -----------------------------------------------------------------------------
// Compose resources (fonts/drawables). Pin the generated `Res` class to a
// predictable package so commonMain composables don't import a wobbly
// plugin-default path. Every font under composeResources/font is available
// via `Res.font.<filename>` at `com.example.chatbot.generated.resources`.
// -----------------------------------------------------------------------------
compose.resources {
    publicResClass = true
    packageOfResClass = "com.example.chatbot.generated.resources"
    generateResClass = auto
}

// -----------------------------------------------------------------------------
// SQLDelight: generates a type-safe Kotlin query API from the .sq files under
// `composeApp/src/commonMain/sqldelight/com/example/chatbot/medication/db/`.
// The generated class `MediAlarmDatabase` lives in [packageName] below and is
// the single handle every repository opens queries through.
//
// Why this package? It mirrors the rest of the feature — domain models live in
// `medication.domain`, repositories in `medication.data`, so the DB goes in
// `medication.db`. Keeping the schema co-located with the feature means a
// future "spin the medication feature out into its own module" refactor is a
// folder move, not a cross-module rename.
// -----------------------------------------------------------------------------
sqldelight {
    databases {
        create("MediAlarmDatabase") {
            packageName.set("com.example.chatbot.medication.db")
        }
    }
}

android {
    namespace = "com.example.chatbot"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.example.chatbot"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "GROQ_API_KEY", "\"$groqApiKey\"")
        buildConfigField("String", "GEMMA_MODEL_ASSET_NAME", "\"$gemmaModelAssetName\"")
    }
    buildFeatures {
        buildConfig = true
    }
    // Pull the 1.3 GB Gemma .bin from the gitignored /model/ directory
    // at the project root into Android's assets during packaging.
    // Keeping the file outside src/ lets us avoid committing it without
    // sacrificing the standard `assets.open(...)` load path at runtime.
    sourceSets.getByName("main").assets.srcDirs(rootProject.file("model"))
    // AAPT compresses all assets by default, which corrupts the memory-
    // mapped .bin that MediaPipe expects to slurp directly off disk.
    // `noCompress` tells AAPT to leave *.bin alone.
    androidResources {
        noCompress += "bin"
    }
    // Gemma's native libs sit in jniLibs inside the tasks-genai AAR and
    // are already uncompressed; leave the default useLegacyPackaging.
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    debugImplementation(libs.compose.uiTooling)
}
