import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

fun loadDotEnv(file: java.io.File): Map<String, String> {
    if (!file.exists()) return emptyMap()
    val result = mutableMapOf<String, String>()
    file.readLines().forEach { rawLine ->
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#")) return@forEach
        val idx = line.indexOf('=')
        if (idx <= 0) return@forEach
        val key = line.substring(0, idx).trim()
        val value = line.substring(idx + 1).trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
        result[key] = value
    }
    return result
}

val dotEnv = loadDotEnv(rootProject.file(".env"))
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val versionProps = Properties().apply {
    val file = rootProject.file("version.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val appVersionName: String = (
    providers.gradleProperty("versionName").orNull
        ?: System.getenv("VERSION_NAME")
        ?: versionProps.getProperty("VERSION_NAME")
        ?: "1.0.0"
).trim()

val appVersionCode: Int = (
    providers.gradleProperty("versionCode").orNull
        ?: System.getenv("VERSION_CODE")
        ?: versionProps.getProperty("VERSION_CODE")
        ?: "1"
).trim().toInt()

fun resolveSigningProp(propKey: String, envKey: String): String {
    return (keystoreProps.getProperty(propKey)
        ?: System.getenv(envKey)
        ?: "").trim()
}

fun resolveEnv(key: String): String {
    return (dotEnv[key]
        ?: localProps.getProperty(key)
        ?: System.getenv(key)
        ?: "").trim().removeSuffix("/")
}

val kinetyApiUrl: String = resolveEnv("KINETY_API_URL")
val clerkPublishableKey: String = resolveEnv("CLERK_PUBLISHABLE_KEY")

android {
    namespace = "com.apps.kinety_mobile"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.seally.kinety"
        minSdk = 31
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "KINETY_API_URL", "\"$kinetyApiUrl\"")
        buildConfigField("String", "CLERK_PUBLISHABLE_KEY", "\"$clerkPublishableKey\"")
    }

    signingConfigs {
        create("release") {
            val storeFilePath = resolveSigningProp("storeFile", "KEYSTORE_FILE")
            if (storeFilePath.isNotEmpty()) {
                storeFile = rootProject.file(storeFilePath)
            }
            storePassword = resolveSigningProp("storePassword", "KEYSTORE_PASSWORD")
            keyAlias = resolveSigningProp("keyAlias", "KEY_ALIAS")
            keyPassword = resolveSigningProp("keyPassword", "KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile?.exists() == true) {
                signingConfig = releaseSigning
            }
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    
    // Kinety Mobile Stack
    implementation("androidx.navigation:navigation-compose:2.8.7")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.2")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("io.getstream:stream-webrtc-android:1.3.10")

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}