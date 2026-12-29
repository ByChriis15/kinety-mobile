package com.apps.kinety_mobile.platform.ui

import androidx.compose.runtime.Composable

/** Ajusta el color de los íconos de las barras del sistema según el tema. */
@Composable
expect fun SystemBarsEffect(isDark: Boolean)

/** Abre la página de inicio de sesión de Google o GitHub y espera la vuelta a `kinety://oauth-callback`. */
@Composable
expect fun rememberExternalAuthLauncher(): (url: String) -> Unit

/** Archivo elegido por el usuario. */
class PickedFile(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray
)

/**
 * Selector de archivos del sistema. [imagesOnly] limita a imágenes.
 * Devuelve la función que abre el selector; [onPicked] recibe null si se canceló o falló la lectura.
 */
@Composable
expect fun rememberFilePicker(imagesOnly: Boolean, onPicked: (PickedFile?) -> Unit): () -> Unit

/** true si el usuario pidió «reducir movimiento» en el sistema (iOS) o quitó las animaciones (Android). */
@Composable
expect fun rememberReduceMotion(): Boolean


/**
 * Hoja para compartir del sistema con un título y un enlace.
 * Devuelve la función que la abre: `share(titulo, url)`.
 */
@Composable
expect fun rememberShareLauncher(): (title: String, url: String) -> Unit

/** true en plataformas donde ya están conectadas las alertas locales del dispositivo (Android). */
expect val supportsDeviceNotifications: Boolean

/**
 * Devuelve `(tienePermiso, solicitarPermiso)` para alertas del sistema (POST_NOTIFICATIONS en Android 13+).
 */
@Composable
expect fun rememberNotificationPermissionState(onResult: (Boolean) -> Unit = {}): Pair<Boolean, () -> Unit>
