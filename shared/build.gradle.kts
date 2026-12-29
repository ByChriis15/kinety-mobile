plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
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
