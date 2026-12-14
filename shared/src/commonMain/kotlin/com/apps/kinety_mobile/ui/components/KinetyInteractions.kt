package com.apps.kinety_mobile.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.apps.kinety_mobile.ui.theme.KinetyMotion
import com.apps.kinety_mobile.ui.theme.KinetyRadius
import com.apps.kinety_mobile.ui.theme.KinetySpacing
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics

/**
 * Respuesta al toque: el elemento se hunde un poco (resorte) mientras se presiona.
 * Usar con el mismo [interactionSource] del clickable.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = KinetyMotion.spring(),
        label = "pressScale"
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Tarjeta o fila tocable: un solo punto de toque principal, hundimiento al presionar,
 * pulsación larga con háptica (menú contextual) y acciones accesibles.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.kinetyClickable(
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    pressedScale: Float = 0.98f,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberKinetyHaptics()
    this
        .pressScale(interaction, pressedScale)
        .combinedClickable(
            interactionSource = interaction,
            indication = androidx.compose.foundation.LocalIndication.current,
            enabled = enabled,
            onClickLabel = onClickLabel,
            onLongClickLabel = onLongClickLabel,
            onLongClick = onLongClick?.let { action -> { haptics.longPress(); action() } },
            onClick = onClick
        )
}

/**
 * Muestra un aviso con «Deshacer». [onUndo] se llama si el usuario lo toca;
 * [onCommit] si el aviso se cierra sin deshacer (para acciones que se confirman al final).
 */
suspend fun SnackbarHostState.showUndo(
    message: String,
    onUndo: () -> Unit,
    onCommit: () -> Unit = {}
) {
    currentSnackbarData?.dismiss()
    when (showSnackbar(message = message, actionLabel = "Deshacer", withDismissAction = false, duration = SnackbarDuration.Long)) {
        SnackbarResult.ActionPerformed -> onUndo()
        SnackbarResult.Dismissed -> onCommit()
    }
}

/**
 * Snackbar de Kinety: cápsula oscura flotante, por encima de la barra inferior,
 * con acción en el color principal. Se anuncia al lector de pantalla.
 */
@Composable
fun KinetySnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    bottomOffset: Dp = 0.dp
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = bottomOffset)
    ) { data ->
        Snackbar(
            modifier = Modifier.padding(horizontal = KinetySpacing.lg, vertical = KinetySpacing.sm),
            shape = KinetyRadius.card,
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            action = data.visuals.actionLabel?.let { label ->
                {
                    TextButton(onClick = { data.performAction() }) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.inversePrimary)
                    }
                }
            }
        ) {
            Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Acción de una fila deslizable: ícono, texto (para accesibilidad) y color de fondo. */
data class SwipeAction(
    val icon: ImageVector,
    val label: String,
    val background: Color,
    val onAction: () -> Unit
)

/**
 * Fila que se desliza para actuar: hacia la izquierda [endAction], hacia la derecha [startAction].
 * Cada acción también queda como acción accesible (VoiceOver/TalkBack) y debe existir
 * otra forma visible de hacerla (menú o botón). La fila vuelve a su lugar tras la acción,
 * que debe ofrecer «Deshacer».
 */
@Composable
fun SwipeableRow(
    modifier: Modifier = Modifier,
    startAction: SwipeAction? = null,
    endAction: SwipeAction? = null,
    content: @Composable () -> Unit
) {
    val haptics = rememberKinetyHaptics()
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state) {
        snapshotFlow { state.targetValue }.collect { target ->
            if (target != SwipeToDismissBoxValue.Settled) haptics.threshold()
        }
    }
    LaunchedEffect(state.currentValue) {
        when (state.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> { startAction?.onAction?.invoke(); state.snapTo(SwipeToDismissBoxValue.Settled) }
            SwipeToDismissBoxValue.EndToStart -> { endAction?.onAction?.invoke(); state.snapTo(SwipeToDismissBoxValue.Settled) }
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }
    val actions = listOfNotNull(startAction, endAction).map { action ->
        CustomAccessibilityAction(action.label) { action.onAction(); true }
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics { if (actions.isNotEmpty()) customActions = actions },
        enableDismissFromStartToEnd = startAction != null,
        enableDismissFromEndToStart = endAction != null,
        backgroundContent = {
            val direction = state.dismissDirection
            val action = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> startAction
                SwipeToDismissBoxValue.EndToStart -> endAction
                else -> null
            }
            if (action != null) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(KinetyRadius.card)
                        .background(action.background)
                        .padding(horizontal = KinetySpacing.xl),
                    contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(KinetySpacing.sm)) {
                        Icon(action.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Text(action.label, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }
    ) { content() }
}

/** Separador horizontal flexible para filas. */
@Composable
fun RowScopeSpacer(width: Dp = KinetySpacing.sm) = Spacer(Modifier.width(width))

/** Ocupa todo el ancho: atajo para filas. */
val FullWidth: Modifier get() = Modifier.fillMaxWidth()
