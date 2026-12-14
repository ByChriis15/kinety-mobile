package com.apps.kinety_mobile.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.navigation.NavBackStackEntry
import com.apps.kinety_mobile.ui.theme.KinetyMotion

/**
 * Transiciones entre pantallas, por tipo de destino:
 * - Pestañas principales (Inbox, Mi trabajo, Proyectos, Más): fundido corto, sin desplazamiento.
 * - Detalles (issue, proyecto, ticket, sesión): entran desde la derecha y la pantalla anterior
 *   se corre un poco (profundidad); al volver, al revés. Coincide con el gesto de atrás.
 * - Crear/editar issue: sube desde abajo, como una hoja, para leerse como tarea aparte.
 * Con «reducir movimiento» todo es un fundido corto.
 */
object KinetyNavTransitions {

    private val TopLevel = setOf(
        Screen.Inbox.route, Screen.Feed.route, Screen.Projects.route,
        Screen.Tickets.route, Screen.Settings.route, Screen.RemoteReview.route
    )

    private fun isSheet(route: String?) = route?.startsWith("upsert_issue") == true
    private fun isTopLevel(route: String?) = route in TopLevel
    private fun isEntry(route: String?) = route == Screen.Splash.route || route == Screen.Auth.route

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.from() = initialState.destination.route
    private fun AnimatedContentTransitionScope<NavBackStackEntry>.to() = targetState.destination.route

    private fun fadeInShort() = fadeIn(tween(KinetyMotion.MICRO, easing = KinetyMotion.Standard))
    private fun fadeOutShort() = fadeOut(tween(KinetyMotion.TAP, easing = KinetyMotion.Standard))

    fun enter(reduceMotion: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        val target = to()
        when {
            reduceMotion || isEntry(from()) -> fadeInShort()
            isSheet(target) -> slideInVertically(
                tween(KinetyMotion.SHEET, easing = KinetyMotion.EmphasizedDecelerate)
            ) { it / 3 } + fadeIn(tween(KinetyMotion.STATE))
            isTopLevel(target) && isTopLevel(from()) ->
                fadeIn(tween(KinetyMotion.STATE, delayMillis = 40, easing = KinetyMotion.Standard)) +
                    scaleIn(tween(KinetyMotion.STATE, easing = KinetyMotion.EmphasizedDecelerate), initialScale = 0.985f)
            else -> slideInHorizontally(
                tween(KinetyMotion.SCREEN, easing = KinetyMotion.EmphasizedDecelerate)
            ) { it / 4 } + fadeIn(tween(KinetyMotion.STATE, easing = KinetyMotion.Standard))
        }
    }

    fun exit(reduceMotion: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        val target = to()
        when {
            reduceMotion -> fadeOutShort()
            isSheet(target) -> fadeOut(tween(KinetyMotion.SHEET))
            isTopLevel(target) && isTopLevel(from()) -> fadeOutShort()
            else -> slideOutHorizontally(
                tween(KinetyMotion.SCREEN, easing = KinetyMotion.EmphasizedDecelerate)
            ) { -it / 10 } + fadeOut(tween(KinetyMotion.SCREEN))
        }
    }

    fun popEnter(reduceMotion: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when {
            reduceMotion -> fadeInShort()
            isSheet(from()) -> fadeIn(tween(KinetyMotion.STATE))
            else -> slideInHorizontally(
                tween(KinetyMotion.SCREEN, easing = KinetyMotion.EmphasizedDecelerate)
            ) { -it / 10 } + fadeIn(tween(KinetyMotion.STATE))
        }
    }

    fun popExit(reduceMotion: Boolean): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when {
            reduceMotion -> fadeOutShort()
            isSheet(from()) -> slideOutVertically(
                tween(KinetyMotion.STATE, easing = KinetyMotion.EmphasizedAccelerate)
            ) { it / 3 } + fadeOut(tween(KinetyMotion.STATE))
            else -> slideOutHorizontally(
                tween(KinetyMotion.STATE, easing = KinetyMotion.EmphasizedAccelerate)
            ) { it / 4 } + fadeOut(tween(KinetyMotion.STATE))
        }
    }
}
