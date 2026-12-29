package com.apps.kinety_mobile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.experimental.ExperimentalNativeApi
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIPasteboard

/**
 * Pruebas en TestFlight: si la app se cierra por un error de Kotlin, lo guarda
 * y lo muestra al abrirla otra vez para poder copiarlo y enviarlo.
 */
internal object CrashReport {
    private const val KEY = "kinety_last_crash"

    @OptIn(ExperimentalNativeApi::class)
    fun install() {
        val previous = getUnhandledExceptionHook()
        setUnhandledExceptionHook { error ->
            val defaults = NSUserDefaults.standardUserDefaults
            defaults.setObject(error.stackTraceToString(), forKey = KEY)
            defaults.synchronize()
            previous?.invoke(error)
        }
    }

    fun read(): String? = NSUserDefaults.standardUserDefaults.stringForKey(KEY)

    fun clear() = NSUserDefaults.standardUserDefaults.removeObjectForKey(KEY)
}

@Composable
internal fun CrashReportDialog() {
    var report by remember { mutableStateOf(CrashReport.read()) }
    val text = report ?: return
    AlertDialog(
        onDismissRequest = {},
        title = { Text("La app se cerró la última vez") },
        text = {
            Box(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                SelectionContainer {
                    Text(text, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { UIPasteboard.generalPasteboard.string = text }) { Text("Copiar error") }
        },
        dismissButton = {
            TextButton(onClick = { CrashReport.clear(); report = null }) { Text("Cerrar") }
        }
    )
}
