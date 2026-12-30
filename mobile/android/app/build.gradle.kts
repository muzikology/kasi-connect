import java.util.Properties

plugins {
    id("com.android.application")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

val keystorePropertiesFile = rootProject.file("key.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

val codemagicSigningValues = listOf(
    System.getenv("CM_KEYSTORE_PATH"),
    System.getenv("CM_KEYSTORE_PASSWORD"),
    System.getenv("CM_KEY_ALIAS"),
    System.getenv("CM_KEY_PASSWORD"),
)
val hasCodemagicSigningValues = codemagicSigningValues.all { !it.isNullOrBlank() }
if (codemagicSigningValues.any { !it.isNullOrBlank() } && !hasCodemagicSigningValues) {
    throw GradleException("Android release signing is partially configured in Codemagic.")
}

val localSigningValues = listOf(
    keystoreProperties.getProperty("storeFile"),
    keystoreProperties.getProperty("storePassword"),
    keystoreProperties.getProperty("keyAlias"),
    keystoreProperties.getProperty("keyPassword"),
)
val hasLocalSigningValues = localSigningValues.all { !it.isNullOrBlank() }
if (localSigningValues.any { !it.isNullOrBlank() } && !hasLocalSigningValues) {
    throw GradleException("Android release signing is partially configured in key.properties.")
}

val releaseBuildRequested = gradle.startParameter.taskNames.any {
    it.contains("release", ignoreCase = true)
}
if (releaseBuildRequested && !hasCodemagicSigningValues && !hasLocalSigningValues) {
    throw GradleException(
        "Android release builds require an upload keystore. Configure Codemagic Android signing " +
            "or provide a local android/key.properties file."
    )
}

android {
    namespace = "za.co.kasiconnect"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "za.co.kasiconnect"
        // Android 7.0; pinned so a Flutter upgrade cannot silently drop older phones.
        minSdk = 24
        targetSdk = flutter.targetSdkVersion
        // Uses the version code from pubspec.yaml. When using split APKs, 1000 * ABI_VERSION
        // is added automatically by Flutter. (https://developer.android.com/studio/build/configure-apk-splits#configure-APK-versions)
        // You can force using the value of versionCode by specifying the `-P force-version-code-ignoring-abi=true`
        // flag during build.
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    signingConfigs {
        create("release") {
            if (hasCodemagicSigningValues) {
                storeFile = file(codemagicSigningValues[0]!!)
                storePassword = codemagicSigningValues[1]
                keyAlias = codemagicSigningValues[2]
                keyPassword = codemagicSigningValues[3]
            } else if (hasLocalSigningValues) {
                storeFile = rootProject.file(localSigningValues[0]!!)
                storePassword = localSigningValues[1]
                keyAlias = localSigningValues[2]
                keyPassword = localSigningValues[3]
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}
