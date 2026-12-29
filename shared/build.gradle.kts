import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

fun parseDotEnv(content: String?): Map<String, String> {
    if (content.isNullOrBlank()) return emptyMap()
    val result = mutableMapOf<String, String>()
    content.lineSequence().forEach { rawLine ->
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

val dotEnv = parseDotEnv(
    providers.fileContents(rootProject.layout.projectDirectory.file(".env")).asText.orNull
)
val localProps = Properties().apply {
    val content = providers.fileContents(rootProject.layout.projectDirectory.file("local.properties")).asText.orNull
    if (!content.isNullOrBlank()) content.reader().use { load(it) }
}

fun resolveEnv(key: String): String =
    (dotEnv[key] ?: localProps.getProperty(key) ?: System.getenv(key) ?: "")
        .trim()
        .removeSuffix("/")

abstract class GenerateBuildEnvDefaultsTask : org.gradle.api.DefaultTask() {
    @get:org.gradle.api.tasks.Input
    abstract val apiUrl: org.gradle.api.provider.Property<String>

    @get:org.gradle.api.tasks.Input
    abstract val clerkKey: org.gradle.api.provider.Property<String>

    @get:org.gradle.api.tasks.OutputDirectory
    abstract val outDir: org.gradle.api.file.DirectoryProperty

    private fun escapeKotlin(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")

    @org.gradle.api.tasks.TaskAction
    fun generate() {
        val pkgDir = outDir.get().dir("com/apps/kinety_mobile/platform").asFile
        pkgDir.mkdirs()
        pkgDir.resolve("BuildEnvDefaults.kt").writeText(
            """
            package com.apps.kinety_mobile.platform

            internal object BuildEnvDefaults {
                const val KINETY_API_URL: String = "${escapeKotlin(apiUrl.get())}"
                const val CLERK_PUBLISHABLE_KEY: String = "${escapeKotlin(clerkKey.get())}"
            }
            """.trimIndent() + "\n"
        )
    }
}

val generateBuildEnvDefaults by tasks.registering(GenerateBuildEnvDefaultsTask::class) {
    apiUrl.set(resolveEnv("KINETY_API_URL"))
    clerkKey.set(resolveEnv("CLERK_PUBLISHABLE_KEY"))
    outDir.set(layout.buildDirectory.dir("generated/kinetyEnv/commonMain/kotlin"))
}

kotlin {
    android {
        namespace = "com.apps.kinety_mobile.shared"
        compileSdk = 37
        minSdk = 31
        withHostTest {}
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
            // SQLite incluido en la app (BundledSQLiteDriver), red de Apple (NWPathMonitor) y notificaciones locales.
            linkerOpts("-framework", "Network", "-framework", "UserNotifications")
            // Nombres de funciones en las trazas de error de las versiones de prueba.
            freeCompilerArgs += "-Xadd-light-debug=enable"
            // Si dos librerías quedan con versiones incompatibles, falla el build en vez de cerrarse la app.
            freeCompilerArgs += "-Xpartial-linkage-loglevel=ERROR"
        }
    }

    compilerOptions {
        optIn.addAll(
            "kotlin.time.ExperimentalTime",
            "kotlin.uuid.ExperimentalUuidApi",
            "kotlin.io.encoding.ExperimentalEncodingApi",
            "androidx.compose.material3.ExperimentalMaterial3Api",
        )
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateBuildEnvDefaults)
        }
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(libs.jb.compose.ui.backhandler)
            implementation(compose.materialIconsExtended)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(libs.jb.lifecycle.viewmodel.compose)
            implementation(libs.jb.lifecycle.runtime.compose)
            implementation(libs.jb.navigation.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.ktor.client.core)
            implementation(libs.androidx.sqlite)
            implementation(libs.androidx.datastore.preferences.core)
            implementation(libs.atomicfu)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.sqlite.framework)
            implementation(libs.stream.webrtc.android)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.filekit.dialogs.compose)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            // org.json real, para comprobar que la capa JSON común se comporta igual.
            implementation("org.json:json:20260814")
        }
    }
}

compose.resources {
    packageOfResClass = "com.apps.kinety_mobile.resources"
    publicResClass = false
    generateResClass = always
}
