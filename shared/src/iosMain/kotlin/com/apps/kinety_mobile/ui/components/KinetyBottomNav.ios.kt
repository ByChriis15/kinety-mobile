package com.apps.kinety_mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import com.apps.kinety_mobile.ui.navigation.Screen
import com.apps.kinety_mobile.ui.theme.InboxBadgeBlue
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGRectZero
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UITabBar
import platform.UIKit.UITabBarAppearance
import platform.UIKit.UITabBarDelegateProtocol
import platform.UIKit.UITabBarItem
import platform.UIKit.UITabBarItemPositioning
import platform.UIKit.UIView
import platform.darwin.NSObject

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
    override fun tabBar(tabBar: UITabBar, didSelectItem: UITabBarItem) {
        onSelectTag(didSelectItem.tag)
    }
}

/**
 * Contenedor transparente que centra verticalmente el [UITabBar] para que quede alineado
 * con [CarionFloatingBubble] y evita que UIKit aplique recortes o márgenes de safe-area
 * que compriman la cápsula Liquid Glass en iOS 26+.
 */
@OptIn(ExperimentalForeignApi::class)
private class TabBarContainerView(
    val tabBar: UITabBar,
    private val isLiquidGlass: Boolean
) : UIView(frame = CGRectZero.readValue()) {
    init {
        backgroundColor = UIColor.clearColor
        clipsToBounds = false
        insetsLayoutMarginsFromSafeArea = false
        addSubview(tabBar)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        val width = bounds.useContents { size.width }
        val height = bounds.useContents { size.height }
        if (width <= 0.0 || height <= 0.0) return

        val targetHeight = if (isLiquidGlass) {
            tabBar.sizeThatFits(CGSizeMake(width, height))
                .useContents { this.height }
                .coerceIn(64.0, height)
        } else {
            62.0.coerceAtMost(height)
        }
        val y = ((height - targetHeight) / 2.0).coerceAtLeast(0.0)
        tabBar.setFrame(CGRectMake(0.0, y, width, targetHeight))
        if (!isLiquidGlass) {
            tabBar.layer.cornerRadius = targetHeight / 2.0
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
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
    val haptics = rememberKinetyHaptics()
    val latestOnNavigate by rememberUpdatedState(onNavigate)
    val latestOnToggleSections by rememberUpdatedState(onToggleSections)

    val primaryColor = MaterialTheme.colorScheme.primary
    val unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant

    val selectedTag = when {
        isSectionsOpen || currentRoute in MoreRoutes -> TAG_MORE
        currentRoute == Screen.Inbox.route -> TAG_INBOX
        currentRoute == Screen.Projects.route -> TAG_PROJECTS
        else -> TAG_FEED
    }

    // Referencia fuerte al delegado para que UIKit pueda invocar los clics sin perderlo en GC.
    val delegate = remember {
        KinetyTabBarDelegate { tag ->
            haptics.tap()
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

    val isLiquidGlass = remember { isIos26OrNewer() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // UITabBar nativo de iOS: en iOS 26+ adopta Liquid Glass automáticamente sin fondo
        // ni recorte extra; en versiones anteriores renderiza la cápsula translúcida nativa.
        UIKitView(
            factory = {
                val tabBar = UITabBar().apply {
                    this.delegate = delegate
                    this.items = tabItems
                    this.translucent = true
                    this.insetsLayoutMarginsFromSafeArea = false
                    this.preservesSuperviewLayoutMargins = false
                    this.itemPositioning = UITabBarItemPositioning.UITabBarItemPositioningFill

                    val appearance = UITabBarAppearance().apply {
                        if (isLiquidGlass) {
                            configureWithTransparentBackground()
                        } else {
                            configureWithDefaultBackground()
                        }
                    }
                    this.standardAppearance = appearance
                    this.scrollEdgeAppearance = appearance

                    if (isLiquidGlass) {
                        this.clipsToBounds = false
                    } else {
                        this.clipsToBounds = true
                        this.layer.cornerRadius = 31.0
                    }
                }
                TabBarContainerView(tabBar = tabBar, isLiquidGlass = isLiquidGlass)
            },
            update = { container ->
                val tabBar = container.tabBar
                tabBar.tintColor = primaryColor.toUIColor()
                tabBar.unselectedItemTintColor = unselectedColor.toUIColor()

                tabItems[0].badgeValue = unreadCount.toBadgeString()
                tabItems[0].badgeColor = InboxBadgeBlue.toUIColor()
                tabItems[1].badgeValue = myIssuesCount.toBadgeString()
                tabItems[1].badgeColor = primaryColor.toUIColor()

                val targetItem = tabItems.firstOrNull { it.tag == selectedTag }
                if (tabBar.selectedItem != targetItem) {
                    tabBar.selectedItem = targetItem
                }
            },
            modifier = Modifier
                .weight(1f)
                .height(68.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        CarionFloatingBubble(
            agentBusy = agentBusy,
            hasPendingAction = hasPendingAgentAction,
            onClick = { haptics.tap(); onCarionClick() }
        )
    }
}
