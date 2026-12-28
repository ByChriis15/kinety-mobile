package com.apps.kinety_mobile.platform

import com.apps.kinety_mobile.di.KinetyGraph
import com.apps.kinety_mobile.platform.json.JSONArray
import com.apps.kinety_mobile.platform.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import platform.Foundation.NSUserDefaults

/**
 * Sincroniza el resumen de issues activas con el App Group compartido para que
 * la extensión WidgetKit (`MyIssuesWidget`) pueda leerlo y recargar su línea de tiempo.
 */
object IosWidgetSync {
    const val APP_GROUP_ID = "group.com.seally.kinety"
    const val KEY_ISSUES_JSON = "kinety_widget_issues_json"
    const val MAX_ROWS = 12

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Swift registra aquí `{ WidgetCenter.shared.reloadAllTimelines() }`. */
    var onReloadTimelines: (() -> Unit)? = null

    fun syncNow() {
        scope.launch {
            runCatching {
                val issues = KinetyGraph.container.kinetyRepository.getActiveIssuesSnapshot(MAX_ROWS)
                val arr = JSONArray()
                issues.forEach { issue ->
                    val obj = JSONObject().apply {
                        put("id", issue.id)
                        put("code", issue.code)
                        put("title", issue.title)
                        put("status", issue.status.displayName)
                        put("statusRaw", issue.status.rawValue)
                        put("priority", issue.priority.rawValue)
                    }
                    arr.put(obj)
                }
                val defaults = NSUserDefaults(suiteName = APP_GROUP_ID)
                defaults.setObject(arr.toString(), forKey = KEY_ISSUES_JSON)
                defaults.synchronize()
                onReloadTimelines?.invoke()
            }
        }
    }
}
