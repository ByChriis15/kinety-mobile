package com.apps.kinety_mobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import com.apps.kinety_mobile.ui.navigation.Screen
import com.apps.kinety_mobile.ui.theme.InboxBadgeBlue
import com.apps.kinety_mobile.ui.theme.rememberKinetyHaptics
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UITabBar
import platform.UIKit.UITabBarAppearance
import platform.UIKit.UITabBarDelegateProtocol
import platform.UIKit.UITabBarItem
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

private class KinetyTabBarDelegate(
    private val onSelectTag: (Long) -> Unit
) : NSObject(), UITabBarDelegateProtocol {
    override fun tabBar(tabBar: UITabBar, didSelectItem: UITabBarItem) {
        onSelectTag(didSelectItem.tag)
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // UITabBar nativo de iOS: en iOS 26+ adopta Liquid Glass automáticamente;
        // en versiones anteriores renderiza el material translúcido nativo de UIKit.
        UIKitView(
            factory = {
                UITabBar().apply {
                    this.delegate = delegate
                    this.items = tabItems
                    this.translucent = true
                    val appearance = UITabBarAppearance().apply {
                        configureWithDefaultBackground()
                    }
                    this.standardAppearance = appearance
                    this.scrollEdgeAppearance = appearance
                    this.clipsToBounds = true
                    this.layer.cornerRadius = 31.0
                }
            },
            update = { tabBar ->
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
                .height(62.dp)
                .clip(CircleShape)
        )

        Spacer(modifier = Modifier.width(12.dp))

        CarionFloatingBubble(
            agentBusy = agentBusy,
            hasPendingAction = hasPendingAgentAction,
            onClick = { haptics.tap(); onCarionClick() }
        )
    }
}
