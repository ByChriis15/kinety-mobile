package com.apps.kinety_mobile.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pantallas con la barra flotante: el Scaffold solo respeta el área segura de arriba y los lados.
 * Abajo el contenido sigue hasta el borde (pasa bajo la barra y la línea de inicio del iPhone)
 * en vez de cortarse dejando una franja vacía.
 */
val FloatingBarScreenInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

/** Espacio al final de cada lista para que la barra flotante no tape el último elemento. */
@Composable
fun floatingBarBottomPadding(extra: Dp = 104.dp): Dp =
    extra + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
