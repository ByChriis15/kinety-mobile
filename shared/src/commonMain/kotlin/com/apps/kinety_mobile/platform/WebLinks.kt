package com.apps.kinety_mobile.platform

import io.ktor.http.encodeURLPath

/** Dirección pública de Kinety en la web; las rutas salen del router de la web. */
const val WEB_BASE_URL = "https://kinety.app"
const val TERMS_URL = "$WEB_BASE_URL/terms"
const val PRIVACY_URL = "$WEB_BASE_URL/privacy"

/**
 * Enlace web de una issue, para compartir. La web abre las issues en una ventana dentro de
 * `/{espacio}/issues`; el parámetro `issue` queda listo para que la web lo abra. Sin [workspaceSlug]
 * apunta a la entrada de la app.
 */
fun issueWebUrl(issueId: String, workspaceSlug: String? = null): String {
    val base = if (workspaceSlug.isNullOrBlank()) "$WEB_BASE_URL/app" else "$WEB_BASE_URL/${workspaceSlug.encodeURLPath()}/issues"
    return "$base?issue=${issueId.encodeURLPath()}"
}

/** Enlace web de un proyecto: `/{espacio}/project/{clave}`. [projectKey] es la clave corta (KIN). */
fun projectWebUrl(projectKey: String, workspaceSlug: String? = null): String {
    val key = projectKey.encodeURLPath()
    return if (workspaceSlug.isNullOrBlank()) "$WEB_BASE_URL/app" else "$WEB_BASE_URL/${workspaceSlug.encodeURLPath()}/project/$key"
}
