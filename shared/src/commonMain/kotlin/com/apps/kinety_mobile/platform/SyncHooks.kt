package com.apps.kinety_mobile.platform

/**
 * Avisos que el repositorio da a cada plataforma. Android lo usa para refrescar el widget
 * «Mis issues» cuando termina una sincronización.
 */
object SyncHooks {
    /** Se llama al terminar una sincronización completa con datos nuevos ya guardados. */
    var onSynced: (() -> Unit)? = null

    internal fun notifySynced() {
        runCatching { onSynced?.invoke() }
    }
}
