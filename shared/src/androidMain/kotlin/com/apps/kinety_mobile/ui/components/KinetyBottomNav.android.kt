package com.apps.kinety_mobile.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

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
}
