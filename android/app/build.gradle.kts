import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}

// -Pabi=arm64-v8a (HP) atau -Pabi=x86_64 (emulator CI). Default: arm64-v8a.
val targetAbi = (findProperty("abi") as String?) ?: "arm64-v8a"
val appVersion = (findProperty("appVersion") as String?) ?: "1.0.0"
val appVersionCode = ((findProperty("appVersionCode") as String?) ?: "1").toInt()
val repoRoot = rootProject.projectDir.parentFile

android {
    namespace = "id.clipperstudio.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.clipperstudio.app"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersion
        ndk { abiFilters += listOf(targetAbi) }
    }

    signingConfigs {
        create("release") {
            // Keystore khusus app ini (repo privat). Pindahkan ke GitHub Secrets kalau repo dibuka publik.
            storeFile = file("clipperstudio-release.jks")
            storePassword = System.getenv("CLIPPERSTUDIO_KEYSTORE_PASSWORD") ?: "clipperstudio"
            keyAlias = "clipperstudio"
            keyPassword = System.getenv("CLIPPERSTUDIO_KEYSTORE_PASSWORD") ?: "clipperstudio"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    // ffmpeg/ffprobe/qjs dikemas sebagai lib*.so supaya diekstrak ke nativeLibraryDir (boleh dieksekusi).
    packaging { jniLibs { useLegacyPackaging = true } }

    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/clipperAssets"))

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

chaquopy {
    defaultConfig {
        version = "3.13"
        pip {
            // Wheel Android (pydantic-core, opencv, numpy, dll) dari index Flet; sisanya dari PyPI.
            options("--extra-index-url", "https://pypi.flet.dev")
            install("-r", "requirements-android.txt")
            // Metadata opencv 4.12 minta numpy<2.3, tapi wheel numpy Android cp313 cuma ada 2.4+ (ABI NumPy 2 kompatibel).
            install("--no-deps", "opencv-python==4.12.0.88")
        }
    }
}

// Salin backend + UI + mesin (font, model YuNet) dari repo ke assets/app.
val prepareClipperAssets by tasks.registering(Sync::class) {
    val out = layout.buildDirectory.dir("generated/clipperAssets/app")
    into(out)
    from(File(repoRoot, "backend")) {
        into("backend")
        exclude("**/__pycache__/**", "test_*.py", "requirements.txt")
    }
    from(File(repoRoot, "ui")) { into("ui") }
    from(File(repoRoot, "ui/fonts")) { into("engine/fonts") }
    from(File(repoRoot, "android/engine/models")) { into("engine/models") }
    doLast {
        File(out.get().asFile, "VERSION").writeText("$appVersion-$appVersionCode-${System.currentTimeMillis()}")
    }
}
tasks.named("preBuild") { dependsOn(prepareClipperAssets) }

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
