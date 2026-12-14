package com.apps.kinety_mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apps.kinety_mobile.platform.formatRelativeTime
import com.apps.kinety_mobile.platform.nowMillis
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------
// Carga: skeleton con la forma real del contenido. Nunca una ruedita sola en pantalla vacía.
// ---------------------------------------------------------------------------------------------

/** Brillo que recorre los skeletons. Estático si el sistema pide reducir movimiento. */
@Composable
fun rememberShimmerBrush(): Brush {
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f)
    if (LocalReduceMotion.current) return Brush.linearGradient(listOf(base, base))
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX"
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(x, 0f),
        end = Offset(x + 400f, 0f)
    )
}

/** Bloque de skeleton. Pasar el mismo brush a todos los bloques de una pantalla para que brillen juntos. */
@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush(),
    shape: Shape = KinetyRadius.small
) {
    Box(modifier.clip(shape).background(brush))
}

/** Tarjeta de skeleton genérica: título, dos líneas y un pie, como las tarjetas de la app. */
@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    brush: Brush = rememberShimmerBrush(),
    lines: Int = 2
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(KinetySpacing.lg)
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(KinetySpacing.sm)
    ) {
        SkeletonBlock(Modifier.fillMaxWidth(0.55f).height(16.dp), brush)
        repeat(lines) { i ->
            SkeletonBlock(Modifier.fillMaxWidth(if (i == lines - 1) 0.7f else 0.92f).height(11.dp), brush)
        }
    }
}

/** Lista de skeletons mientras carga una pantalla; anuncia «Cargando» al lector de pantalla. */
@Composable
fun SkeletonList(
    modifier: Modifier = Modifier,
    count: Int = 5,
    lines: Int = 2
) {
    val brush = rememberShimmerBrush()
    Column(
        modifier.semantics { contentDescription = "Cargando" },
        verticalArrangement = Arrangement.spacedBy(KinetySpacing.md)
    ) {
        repeat(count) { SkeletonCard(brush = brush, lines = lines) }
    }
}

// ---------------------------------------------------------------------------------------------
// Vacíos y errores
// ---------------------------------------------------------------------------------------------

/**
 * Estado vacío que explica qué va aquí y propone la primera acción.
 * Para vacíos por búsqueda o filtros, usar [KinetyIllustration.NoResults] y una acción «Quitar filtros».
 */
@Composable
fun KinetyEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    illustration: KinetyIllustration = KinetyIllustration.EmptyList,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = KinetySpacing.xxl, vertical = KinetySpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        KinetyIllustrationArt(illustration)
        Spacer(Modifier.height(KinetySpacing.lg))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(KinetySpacing.xs))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(KinetySpacing.xl))
            Button(
                onClick = onAction,
                shape = KinetyRadius.pill,
                modifier = Modifier.heightIn(min = KinetySpacing.touchTarget)
            ) { Text(actionLabel, style = MaterialTheme.typography.labelLarge) }
        }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(KinetySpacing.sm))
            OutlinedButton(
                onClick = onSecondary,
                shape = KinetyRadius.pill,
                modifier = Modifier.heightIn(min = KinetySpacing.touchTarget)
            ) { Text(secondaryLabel, style = MaterialTheme.typography.labelLarge) }
        }
    }
}

/** Tipo de error, para dar a cada caso su mensaje y su salida. */
enum class KinetyErrorKind { Offline, Timeout, Unauthorized, Forbidden, NotFound, TooMany, Maintenance, Server, Unknown }

/** Clasifica un mensaje de error del repositorio o una excepción. */
fun classifyError(message: String?): KinetyErrorKind {
    val m = message.orEmpty().lowercase()
    return when {
        m.contains("unable to resolve") || m.contains("network") || m.contains("conexi") ||
            m.contains("offline") || m.contains("internet") || m.contains("socket") -> KinetyErrorKind.Offline
        m.contains("timeout") || m.contains("timed out") || m.contains("tiempo") -> KinetyErrorKind.Timeout
        m.contains("401") || m.contains("unauthorized") || m.contains("sesión") -> KinetyErrorKind.Unauthorized
        m.contains("403") || m.contains("forbidden") || m.contains("permiso") -> KinetyErrorKind.Forbidden
        m.contains("404") || m.contains("not found") || m.contains("no encontr") -> KinetyErrorKind.NotFound
        m.contains("429") || m.contains("too many") -> KinetyErrorKind.TooMany
        m.contains("503") || m.contains("mantenimiento") || m.contains("maintenance") -> KinetyErrorKind.Maintenance
        m.contains("500") || m.contains("502") || m.contains("504") || m.contains("server") -> KinetyErrorKind.Server
        else -> KinetyErrorKind.Unknown
    }
}

private fun errorCopy(kind: KinetyErrorKind): Pair<String, String> = when (kind) {
    KinetyErrorKind.Offline -> "Sin conexión" to "Revisa tu internet. Te mostramos lo último guardado cuando lo hay."
    KinetyErrorKind.Timeout -> "Está tardando demasiado" to "El servidor no respondió a tiempo. Prueba otra vez en unos segundos."
    KinetyErrorKind.Unauthorized -> "Tu sesión venció" to "Vuelve a iniciar sesión para seguir donde estabas."
    KinetyErrorKind.Forbidden -> "No tienes acceso" to "Pídele a un administrador del espacio que te dé permiso."
    KinetyErrorKind.NotFound -> "No lo encontramos" to "Puede que se haya eliminado o movido a otro espacio."
    KinetyErrorKind.TooMany -> "Demasiados intentos" to "Espera un minuto y vuelve a intentarlo."
    KinetyErrorKind.Maintenance -> "Kinety está en mantenimiento" to "Volvemos en unos minutos. Tus datos están a salvo."
    KinetyErrorKind.Server -> "Algo falló de nuestro lado" to "No es tu culpa. Prueba otra vez; si sigue pasando, avísanos."
    KinetyErrorKind.Unknown -> "No se pudo cargar" to "Ocurrió un problema inesperado. Prueba otra vez."
}

/** Pantalla o sección con error: qué pasó, qué hacer y el botón «Reintentar». */
@Composable
fun KinetyErrorState(
    modifier: Modifier = Modifier,
    message: String? = null,
    kind: KinetyErrorKind = classifyError(message),
    onRetry: (() -> Unit)? = null
) {
    val (title, body) = errorCopy(kind)
    KinetyEmptyState(
        title = title,
        message = body,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        illustration = if (kind == KinetyErrorKind.Offline) KinetyIllustration.Offline else KinetyIllustration.Error,
        actionLabel = onRetry?.let { "Reintentar" },
        onAction = onRetry
    )
}

/** Error de una sola sección, sin ocupar la pantalla: se reintenta ahí mismo. */
@Composable
fun KinetyInlineError(
    message: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(KinetyRadius.card)
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
            .padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.sm)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (onRetry != null) {
            androidx.compose.material3.TextButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = KinetySpacing.touchTarget)
            ) { Text("Reintentar", style = MaterialTheme.typography.labelLarge) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Banners de sistema y frescura de los datos
// ---------------------------------------------------------------------------------------------

/** Banner persistente sin conexión. Se muestra arriba de la pantalla mientras no hay red. */
@Composable
fun KinetyOfflineBanner(
    isOffline: Boolean,
    modifier: Modifier = Modifier,
    lastUpdatedMillis: Long? = null
) {
    AnimatedVisibility(
        visible = isOffline,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = KinetySpacing.screen, vertical = KinetySpacing.xs)
                .clip(KinetyRadius.pill)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                .padding(horizontal = KinetySpacing.md, vertical = KinetySpacing.sm)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(KinetySpacing.sm))
            val suffix = lastUpdatedMillis?.let { " · actualizado ${formatRelativeTime(it)}" }.orEmpty()
            Text(
                "Sin conexión. Ves lo último guardado$suffix",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** «Actualizado hace 3 min», refrescado cada minuto. */
@Composable
fun UpdatedAgoLabel(
    updatedAtMillis: Long?,
    modifier: Modifier = Modifier
) {
    if (updatedAtMillis == null || updatedAtMillis <= 0L) return
    var now by remember { mutableLongStateOf(nowMillis()) }
    LaunchedEffect(updatedAtMillis) {
        while (true) {
            now = nowMillis()
            delay(60_000)
        }
    }
    val text = formatRelativeTime(updatedAtMillis, now)
    Text(
        if (text == "ahora") "Actualizado ahora" else "Actualizado $text",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

/** Espacio vertical con el tamaño de una zona táctil; útil para alinear filas sin botón. */
@Composable
fun TouchTargetSpacer(size: Dp = KinetySpacing.touchTarget) = Spacer(Modifier.size(size))

/** Botón «Reintentar» con ícono, para pies de lista («Error al cargar más»). */
@Composable
fun RetryButton(onRetry: () -> Unit, modifier: Modifier = Modifier, label: String = "Reintentar") {
    OutlinedButton(
        onClick = onRetry,
        shape = KinetyRadius.pill,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = modifier.heightIn(min = KinetySpacing.touchTarget)
    ) {
        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(KinetySpacing.sm))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
