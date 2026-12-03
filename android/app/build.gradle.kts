import java.util.Properties

plugins {
    id("com.android.application")
}

// Signing values come from android/key.properties (local builds) or from
// environment variables (CI). No key.properties = no release signing config,
// and the release build falls back to unsigned.
val keyProps = Properties().apply {
    val f = rootProject.file("key.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun secret(key: String, env: String): String? =
    keyProps.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: System.getenv(env)?.takeIf { it.isNotBlank() }

val versionCodeArg = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
val versionNameArg = project.findProperty("versionName") as String? ?: "1.0.0"

android {
    namespace = "io.github.abinashgogoi124421cpu.myapp"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.abinashgogoi124421cpu.myapp"
        minSdk = 24
        targetSdk = 35
        versionCode = versionCodeArg
        versionName = versionNameArg
    }

    val storePath = secret("storeFile", "ANDROID_KEYSTORE_PATH")
    if (storePath != null) {
        signingConfigs {
            create("release") {
                storeFile = file(storePath)
                storePassword = secret("storePassword", "ANDROID_KEYSTORE_PASSWORD")
                keyAlias = secret("keyAlias", "ANDROID_KEY_ALIAS")
                keyPassword = secret("keyPassword", "ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

// Copies web/ into the APK's assets. Runs before every build, and removes
// stale files so deleted pages do not linger inside the APK.
val copyWebAssets = tasks.register<Sync>("copyWebAssets") {
    from(rootProject.file("../web"))
    into(layout.projectDirectory.dir("src/main/assets"))
}

tasks.named("preBuild") {
    dependsOn(copyWebAssets)
}
