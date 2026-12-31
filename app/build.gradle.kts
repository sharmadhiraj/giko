import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

fun properties(path: String) = Properties().apply { rootProject.file(path).takeIf { it.exists() }?.inputStream()?.use(::load) }

val defaultAiKey: String = properties("local.properties").getProperty("ai.key", "").trim()

/** The release tag is v followed by this. */
val appVersion = "1.0.1"
val versionParts = appVersion.split(".").map(String::toInt)

/** Not in the repo. Without it, release builds stay unsigned. */
val signingKey = properties("keystore/keystore.properties")

android {
    namespace = "com.sharmadhiraj.giko"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.sharmadhiraj.giko"
        minSdk = 33
        targetSdk = 36
        versionCode = versionParts[0] * 10_000 + versionParts[1] * 100 + versionParts[2]
        versionName = appVersion
        ndk { abiFilters += "arm64-v8a" }
    }
    signingConfigs {
        if (!signingKey.isEmpty) create("release") {
            storeFile = rootProject.file(signingKey.getProperty("storeFile"))
            storePassword = signingKey.getProperty("storePassword")
            keyAlias = signingKey.getProperty("keyAlias")
            keyPassword = signingKey.getProperty("storePassword")
        }
    }
    buildTypes {
        debug {
            buildConfigField("String", "AI_KEY", "\"$defaultAiKey\"")
        }
        release {
            buildConfigField("String", "AI_KEY", "\"\"")
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        jniLibs.useLegacyPackaging = true
        resources.excludes += "org/bouncycastle/pqc/**"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.libadb)
    implementation(libs.conscrypt)
    implementation(libs.sherpa.onnx) { artifact { type = "aar" } }
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
