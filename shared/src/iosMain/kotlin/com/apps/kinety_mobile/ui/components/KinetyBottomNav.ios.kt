package com.apps.kinety_mobile.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.apps.kinety_mobile.ui.navigation.Screen
import com.apps.kinety_mobile.ui.theme.InboxBadgeBlue
import com.apps.kinety_mobile.ui.theme.LocalKinetyColors
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGPoint
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGRectNull
import platform.CoreGraphics.CGRectUnion
import platform.CoreGraphics.CGRectZero
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIColor
import platform.UIKit.UIControl
import platform.UIKit.UIEdgeInsets
import platform.UIKit.UIEdgeInsetsZero
import platform.UIKit.UIEvent
import platform.UIKit.UIGestureRecognizer
import platform.UIKit.UIGestureRecognizerDelegateProtocol
import platform.UIKit.UIGestureRecognizerStateBegan
import platform.UIKit.UIGestureRecognizerStateCancelled
import platform.UIKit.UIGestureRecognizerStateChanged
import platform.UIKit.UIGestureRecognizerStateEnded
import platform.UIKit.UIGestureRecognizerStateFailed
import platform.UIKit.UIImage
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UIPanGestureRecognizer
import platform.UIKit.UISelectionFeedbackGenerator
import platform.UIKit.UITabBar
import platform.UIKit.UITabBarDelegateProtocol
import platform.UIKit.UITabBarItem
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIView
import platform.darwin.NSObject
import kotlin.math.abs

private const val TAG_INBOX = 0L
private const val TAG_FEED = 1L
private const val TAG_PROJECTS = 2L
private const val TAG_MORE = 3L

private fun Color.toUIColor(): UIColor = UIColor(
    red = red.toDouble(),
    green = green.toDouble(),
    blue = blue.toDouble(),
    alpha = alpha.toDouble()
)

private fun Int.toBadgeString(): String? = when {
    this <= 0 -> null
    this > 99 -> "99+"
    else -> toString()
}

@OptIn(ExperimentalForeignApi::class)
private fun isIos26OrNewer(): Boolean =
    NSProcessInfo.processInfo.operatingSystemVersion.useContents { majorVersion >= 26L }

private class KinetyTabBarDelegate(
    private val onSelectTag: (Long) -> Unit
) : NSObject(), UITabBarDelegateProtocol {
    private val selectionFeedback = UISelectionFeedbackGenerator()

    override fun tabBar(tabBar: UITabBar, didSelectItem: UITabBarItem) {
        selectionFeedback.selectionChanged()
        selectionFeedback.prepare()
        onSelectTag(didSelectItem.tag)
    }
}

private class SimultaneousGestureDelegate : NSObject(), UIGestureRecognizerDelegateProtocol {
    override fun gestureRecognizer(
        gestureRecognizer: UIGestureRecognizer,
        shouldRecognizeSimultaneouslyWithGestureRecognizer: UIGestureRecognizer
    ): Boolean = true
}

/**
 * Contenedor transparente para el [UITabBar] nativo con Liquid Glass en iOS 26+.
 * Replica el patrón de `LiquidGlassNavBar.swift`:
 * - Anula `safeAreaInsets` y desactiva `opaque` para evitar recortes o fondos negros.
 * - Centra el `UITabBar` y calcula el rectángulo visual real de la cápsula Liquid Glass
 *   para alinear verticalmente [CarionFloatingBubble] con el centro exacto de la píldora.
 * - Deja pasar toques fuera de la cápsula (zona de solapamiento de 14 pt con Carion).
 */
@OptIn(ExperimentalForeignApi::class)
private class LiquidGlassTabBarContainerView(
    val tabBar: UITabBar,
    private val onPillMetrics: (offsetY: Float, pillHeight: Float) -> Unit
) : UIView(frame = CGRectZero.readValue()) {

    private val gestureDelegate = SimultaneousGestureDelegate()
    private val impactFeedback = UIImpactFeedbackGenerator(style = UIImpactFeedbackStyle.UIImpactFeedbackStyleLight)
    private var dragHoverIndex: Int? = null
    private var lastOffsetY: Float = Float.NaN
    private var lastPillHeight: Float = Float.NaN

    init {
        backgroundColor = UIColor.clearColor
        opaque = false
        clipsToBounds = false
        insetsLayoutMarginsFromSafeArea = false
        addSubview(tabBar)

        val pan = UIPanGestureRecognizer(
            target = this,
            action = NSSelectorFromString("handleTabBarPan:")
        ).apply {
            cancelsTouchesInView = false
            delaysTouchesBegan = false
            delaysTouchesEnded = false
            delegate = gestureDelegate
        }
        tabBar.addGestureRecognizer(pan)
    }

    override fun safeAreaInsets(): CValue<UIEdgeInsets> = UIEdgeInsetsZero.readValue()

    override fun layoutSubviews() {
        super.layoutSubviews()
        val width = bounds.useContents { size.width }
        val height = bounds.useContents { size.height }
        if (width <= 0.0 || height <= 0.0) return

        val fittedHeight = tabBar.sizeThatFits(CGSizeMake(width, height))
            .useContents { this.height }
            .coerceIn(49.0, height)
        val y = ((height - fittedHeight) / 2.0).coerceAtLeast(0.0)
        tabBar.setFrame(CGRectMake(0.0, y, width, fittedHeight))
        tabBar.layoutIfNeeded()

        syncPillMetrics()
    }

    override fun hitTest(point: CValue<CGPoint>, withEvent: UIEvent?): UIView? {
        val pill = visualPillRectInContainer()
        if (pill != null) {
            val px = point.useContents { x }
            val maxX = pill.useContents { origin.x + size.width }
            if (px > maxX + 4.0) return null
        }
        return super.hitTest(point, withEvent)
    }

    @ObjCAction
    fun handleTabBarPan(gesture: UIPanGestureRecognizer) {
        when (gesture.state) {
            UIGestureRecognizerStateBegan -> {
                impactFeedback.prepare()
                dragHoverIndex = tabIndexAt(gesture.locationInView(this))
                impactFeedback.impactOccurred()
                impactFeedback.prepare()
            }
            UIGestureRecognizerStateChanged -> {
                val idx = tabIndexAt(gesture.locationInView(this)) ?: return
                if (idx != dragHoverIndex) {
                    dragHoverIndex = idx
                    impactFeedback.impactOccurred()
                    impactFeedback.prepare()
                }
            }
            UIGestureRecognizerStateEnded,
            UIGestureRecognizerStateCancelled,
            UIGestureRecognizerStateFailed -> {
                dragHoverIndex = null
            }
        }
    }

    private fun tabIndexAt(pointInContainer: CValue<CGPoint>): Int? {
        val count = tabBar.items?.size ?: 0
        if (count <= 0) return null
        val rect = visualPillRectInContainer() ?: tabBar.frame
        val (minX, width) = rect.useContents { origin.x to size.width }
        if (width <= 0.0) return null
        val px = pointInContainer.useContents { x }
        val ratio = (px - minX) / width
        return (ratio * count).toInt().coerceIn(0, count - 1)
    }

    private fun syncPillMetrics() {
        val pill = visualPillRectInContainer() ?: return
        val containerMidY = bounds.useContents { origin.y + size.height / 2.0 }
        val (pillMidY, pillHeight) = pill.useContents { (origin.y + size.height / 2.0) to size.height }

        val targetOffset = (pillMidY - containerMidY).toFloat()
        val targetSize = pillHeight.coerceIn(52.0, 62.0).toFloat()

        if (lastOffsetY.isNaN() || abs(lastOffsetY - targetOffset) > 0.5f ||
            lastPillHeight.isNaN() || abs(lastPillHeight - targetSize) > 0.5f
        ) {
            lastOffsetY = targetOffset
            lastPillHeight = targetSize
            onPillMetrics(targetOffset, targetSize)
        }
    }

    private fun visualPillRectInContainer(): CValue<CGRect>? {
        val tabBarWidth = tabBar.bounds.useContents { size.width }
        val candidates = mutableListOf<UIView>()
        @Suppress("UNCHECKED_CAST")
        val directSubs = tabBar.subviews as? List<UIView> ?: emptyList()
        for (sub in directSubs) {
            candidates.add(sub)
            @Suppress("UNCHECKED_CAST")
            val nested = sub.subviews as? List<UIView> ?: emptyList()
            candidates.addAll(nested)
        }

        var bestPlatter: CValue<CGRect>? = null
        var bestPlatterWidth = 0.0
        for (view in candidates) {
            if (view.hidden || view.alpha <= 0.01) continue
            val rect = view.convertRect(view.bounds, toView = this)
            val (w, h) = rect.useContents { size.width to size.height }
            val isFloatingPill = w > 120.0 && w < tabBarWidth - 8.0
            if (isFloatingPill && h in 44.0..74.0 && w > bestPlatterWidth) {
                bestPlatter = rect
                bestPlatterWidth = w
            }
        }
        if (bestPlatter != null) return bestPlatter

        var controlsUnion: CValue<CGRect> = CGRectNull.readValue()
        var hasControls = false
        for (view in candidates) {
            if (view !is UIControl || view.hidden || view.alpha <= 0.01) continue
            val rect = view.convertRect(view.bounds, toView = this)
            val (w, h) = rect.useContents { size.width to size.height }
            if (w > 20.0 && h > 20.0) {
                controlsUnion = if (hasControls) CGRectUnion(controlsUnion, rect) else rect
                hasControls = true
            }
        }
        return if (hasControls) controlsUnion else null
    }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalComposeUiApi::class)
@Composable
actual fun KinetyBottomNav(
    currentRoute: String,
    unreadCount: Int,
    myIssuesCount: Int,
    isSectionsOpen: Boolean,
    agentBusy: Boolean,
    hasPendingAgentAction: Boolean,
    onNavigate: (String) -> Unit,
    onToggleSections: () -> Unit,
    onCarionClick: () -> Unit,
    modifier: Modifier
) {
    val isLiquidGlass = remember { isIos26OrNewer() }
    if (!isLiquidGlass) {
        KinetyDefaultBottomNav(
            currentRoute = currentRoute,
            unreadCount = unreadCount,
            myIssuesCount = myIssuesCount,
            isSectionsOpen = isSectionsOpen,
            agentBusy = agentBusy,
            hasPendingAgentAction = hasPendingAgentAction,
            onNavigate = onNavigate,
            onToggleSections = onToggleSections,
            onCarionClick = onCarionClick,
            modifier = modifier
        )
        return
    }

    val haptics = rememberKinetyHaptics()
    val latestOnNavigate by rememberUpdatedState(onNavigate)
    val latestOnToggleSections by rememberUpdatedState(onToggleSections)

    val primaryColor = MaterialTheme.colorScheme.primary
    val isDark = LocalKinetyColors.current.isDark

    val selectedTag = when {
        isSectionsOpen || currentRoute in MoreRoutes -> TAG_MORE
        currentRoute == Screen.Inbox.route -> TAG_INBOX
        currentRoute == Screen.Projects.route -> TAG_PROJECTS
        else -> TAG_FEED
    }

    // Referencia fuerte al delegado para que UIKit pueda invocar los clics sin perderlo en GC.
    val delegate = remember {
        KinetyTabBarDelegate { tag ->
            when (tag) {
                TAG_INBOX -> latestOnNavigate(Screen.Inbox.route)
                TAG_FEED -> latestOnNavigate(Screen.Feed.route)
                TAG_PROJECTS -> latestOnNavigate(Screen.Projects.route)
                TAG_MORE -> latestOnToggleSections()
            }
        }
    }

    val tabItems = remember {
        listOf(
            UITabBarItem(
                title = "Inbox",
                image = UIImage.systemImageNamed("bell"),
                selectedImage = UIImage.systemImageNamed("bell.fill")
            ).apply { tag = TAG_INBOX },
            UITabBarItem(
                title = "Mi trabajo",
                image = UIImage.systemImageNamed("person.crop.circle"),
                selectedImage = UIImage.systemImageNamed("person.crop.circle.fill")
            ).apply { tag = TAG_FEED },
            UITabBarItem(
                title = "Proyectos",
                image = UIImage.systemImageNamed("folder"),
                selectedImage = UIImage.systemImageNamed("folder.fill")
            ).apply { tag = TAG_PROJECTS },
            UITabBarItem(
                title = "Más",
                image = UIImage.systemImageNamed("square.grid.2x2"),
                selectedImage = UIImage.systemImageNamed("square.grid.2x2.fill")
            ).apply { tag = TAG_MORE }
        )
    }

    var carionOffsetY by remember { mutableFloatStateOf(0f) }
    var carionSize by remember { mutableFloatStateOf(56f) }

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val effectiveBottomPadding = (bottomInset - 8.dp).coerceAtLeast(4.dp)

    // UITabBar en iOS 26+ ya incluye ~20 pt de margen horizontal interno alrededor
    // de su cápsula Liquid Glass. Dejamos leading = 0 para aprovechar su margen izquierdo
    // nativo y extendemos trailing +14 hacia el botón de Carion para absorber el margen
    // derecho vacío sin que la cápsula se aplaste ni toque visualmente al botón.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = effectiveBottomPadding),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .height(76.dp)
        ) {
            UIKitView(
                factory = {
                    val tabBar = UITabBar(frame = CGRectZero.readValue()).apply {
                        this.delegate = delegate
                        this.items = tabItems
                        this.translucent = true
                        this.insetsLayoutMarginsFromSafeArea = false
                    }
                    LiquidGlassTabBarContainerView(
                        tabBar = tabBar,
                        onPillMetrics = { offsetY, pillHeight ->
                            carionOffsetY = offsetY
                            carionSize = pillHeight
                        }
                    )
                },
                update = { container ->
                    container.overrideUserInterfaceStyle = if (isDark) {
                        UIUserInterfaceStyle.UIUserInterfaceStyleDark
                    } else {
                        UIUserInterfaceStyle.UIUserInterfaceStyleLight
                    }

                    val tabBar = container.tabBar
                    tabBar.tintColor = primaryColor.toUIColor()

                    tabItems[0].badgeValue = unreadCount.toBadgeString()
                    tabItems[0].badgeColor = InboxBadgeBlue.toUIColor()
                    tabItems[1].badgeValue = myIssuesCount.toBadgeString()
                    tabItems[1].badgeColor = primaryColor.toUIColor()

                    val targetItem = tabItems.firstOrNull { it.tag == selectedTag }
                    if (tabBar.selectedItem != targetItem) {
                        tabBar.selectedItem = targetItem
                    }
                },
                properties = UIKitInteropProperties(
                    placedAsOverlay = true
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = (16f + carionSize - 14f).dp)
            )

            CarionFloatingBubble(
                agentBusy = agentBusy,
                hasPendingAction = hasPendingAgentAction,
                onClick = { haptics.tap(); onCarionClick() },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 16.dp)
                    .offset(y = carionOffsetY.dp)
            )
        }
    }
}
