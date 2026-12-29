package com.apps.kinety_mobile.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.apps.kinety_mobile.MainActivity
import com.apps.kinety_mobile.R
import com.apps.kinety_mobile.data.model.Issue
import com.apps.kinety_mobile.di.KinetyGraph

/** Issue que muestra una fila del widget (ya sin dependencias de la base de datos). */
data class WidgetIssue(val id: String, val code: String, val title: String, val status: String)

/**
 * Widget «Mis issues»: las issues activas guardadas en el teléfono. Tocar una abre
 * `kinety://app/issue/{id}`; sin issues, invita a abrir Kinety. Se actualiza tras cada sincronización
 * (ver KinetyApplication) y cada 30 minutos como mínimo del sistema.
 */
class MyIssuesWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val issues = loadIssues()
        provideContent { WidgetContent(context, issues) }
    }

    private suspend fun loadIssues(): List<WidgetIssue> = runCatching {
        KinetyGraph.container.kinetyRepository.getActiveIssuesSnapshot(MAX_ROWS).map { it.toWidgetIssue() }
    }.getOrDefault(emptyList())

    private fun Issue.toWidgetIssue() = WidgetIssue(id, code, title, status.displayName)

    companion object {
        const val MAX_ROWS = 12
    }
}

class MyIssuesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MyIssuesWidget()
}

/** Abre la app; con [uri] (kinety://app/...) va directo a ese destino. */
private fun openIntent(context: Context, uri: String? = null): Intent {
    val intent = if (uri != null) Intent(Intent.ACTION_VIEW, Uri.parse(uri)) else Intent(Intent.ACTION_MAIN)
    return intent.apply {
        component = ComponentName(context, MainActivity::class.java)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}

@Composable
private fun WidgetContent(context: Context, issues: List<WidgetIssue>) {
    val text = ColorProvider(R.color.widget_text)
    val muted = ColorProvider(R.color.widget_text_muted)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(R.color.widget_background))
            .cornerRadius(20.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(openIntent(context))),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Mis issues",
                style = TextStyle(color = text, fontSize = 15.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight()
            )
            if (issues.isNotEmpty()) {
                Text(
                    text = if (issues.size >= MyIssuesWidget.MAX_ROWS) "${issues.size}+ activas" else "${issues.size} activas",
                    style = TextStyle(color = muted, fontSize = 12.sp)
                )
            }
        }
        Spacer(GlanceModifier.height(8.dp))

        if (issues.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity(openIntent(context))),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Sin issues activas",
                        style = TextStyle(color = text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    )
                    Text(
                        text = "Toca para abrir Kinety",
                        style = TextStyle(color = muted, fontSize = 12.sp)
                    )
                }
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(issues, itemId = { it.id.hashCode().toLong() }) { issue ->
                    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 6.dp)) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(ColorProvider(R.color.widget_row))
                                .cornerRadius(12.dp)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .clickable(actionStartActivity(openIntent(context, "kinety://app/issue/${Uri.encode(issue.id)}"))),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = issue.title,
                                    maxLines = 1,
                                    style = TextStyle(color = text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                )
                                Text(
                                    text = "${issue.code} · ${issue.status}",
                                    maxLines = 1,
                                    style = TextStyle(color = muted, fontSize = 11.sp)
                                )
                            }
                            Spacer(GlanceModifier.width(6.dp))
                        }
                    }
                }
            }
        }
    }
}
