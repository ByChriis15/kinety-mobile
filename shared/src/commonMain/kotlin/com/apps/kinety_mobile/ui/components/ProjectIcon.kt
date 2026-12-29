package com.apps.kinety_mobile.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ASCII_ICON_ID_REGEX = Regex("^[a-zA-Z0-9_\\- ]+$")

/**
 * Renderiza el icono configurado de un proyecto:
 * - Si es un emoji (o símbolo no ASCII), lo muestra como texto.
 * - Si es un identificador de icono (Lucide / Kinety), lo mapea a su Material Icon equivalente.
 * - Si está vacío o no se reconoce, usa [Icons.Outlined.Folder] como respaldo.
 */
@Composable
fun ProjectIcon(
    icon: String?,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 21.dp,
    contentDescription: String? = null
) {
    val raw = icon?.trim().orEmpty()
    if (raw.isNotEmpty() && !ASCII_ICON_ID_REGEX.matches(raw)) {
        Text(
            text = raw,
            fontSize = (size.value * 0.95f).sp,
            modifier = modifier
        )
    } else {
        Icon(
            imageVector = resolveProjectIconVector(raw),
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(size)
        )
    }
}

fun resolveProjectIconVector(icon: String?): ImageVector {
    val normalized = icon
        ?.trim()
        ?.lowercase()
        ?.replace('_', '-')
        ?.replace(' ', '-')
        .orEmpty()

    return when (normalized) {
        "", "folder", "folder-open", "folder-kanban" -> Icons.Outlined.Folder
        "layers", "stack" -> Icons.Outlined.Layers
        "smartphone", "phone", "mobile" -> Icons.Outlined.Smartphone
        "sparkles", "wand", "wand-2", "magic", "ai" -> Icons.Outlined.AutoAwesome
        "rocket", "launch" -> Icons.Outlined.RocketLaunch
        "code", "code-2", "code-xml", "brackets" -> Icons.Outlined.Code
        "terminal", "square-terminal", "cli" -> Icons.Outlined.Terminal
        "bug", "bug-off" -> Icons.Outlined.BugReport
        "globe", "globe-2", "web", "earth" -> Icons.Outlined.Public
        "database", "db" -> Icons.Outlined.Storage
        "server", "hard-drive", "cpu-server" -> Icons.Outlined.Dns
        "cloud", "cloud-cog" -> Icons.Outlined.Cloud
        "shield", "shield-check", "security" -> Icons.Outlined.Shield
        "lock", "lock-keyhole" -> Icons.Outlined.Lock
        "key", "key-round" -> Icons.Outlined.Key
        "star" -> Icons.Outlined.StarOutline
        "zap", "bolt", "flash" -> Icons.Outlined.Bolt
        "flame", "fire" -> Icons.Outlined.LocalFireDepartment
        "briefcase", "work", "business" -> Icons.Outlined.WorkOutline
        "building", "building-2", "office" -> Icons.Outlined.Business
        "scale", "balance" -> Icons.Outlined.Balance
        "gavel", "legal", "law" -> Icons.Outlined.Gavel
        "users", "users-2", "team", "group", "people" -> Icons.Outlined.Group
        "user", "person" -> Icons.Outlined.Person
        "cpu", "chip" -> Icons.Outlined.Memory
        "laptop", "monitor", "desktop" -> Icons.Outlined.Laptop
        "layout", "layout-grid", "grid", "dashboard" -> Icons.Outlined.GridView
        "box", "package", "cube", "boxes" -> Icons.Outlined.Inventory2
        "wrench", "tool", "tools", "hammer" -> Icons.Outlined.Build
        "settings", "cog", "gear" -> Icons.Outlined.Settings
        "book", "book-open", "docs", "library" -> Icons.Outlined.MenuBook
        "file", "file-text", "file-code", "document" -> Icons.Outlined.Description
        "calendar", "calendar-days" -> Icons.Outlined.CalendarToday
        "chart", "bar-chart", "bar-chart-2", "bar-chart-3", "trending-up", "analytics" -> Icons.Outlined.BarChart
        "shopping-cart", "cart", "store", "shop", "shopping-bag" -> Icons.Outlined.ShoppingCart
        "credit-card", "wallet", "dollar-sign", "payments" -> Icons.Outlined.CreditCard
        "mail", "email", "inbox" -> Icons.Outlined.Email
        "message-square", "message-circle", "chat" -> Icons.Outlined.ChatBubbleOutline
        "bell", "notifications" -> Icons.Outlined.Notifications
        "camera", "image", "photo" -> Icons.Outlined.PhotoCamera
        "video", "film", "clapperboard" -> Icons.Outlined.Videocam
        "music", "headphones" -> Icons.Outlined.MusicNote
        "compass", "explore" -> Icons.Outlined.Explore
        "map", "map-pin", "location" -> Icons.Outlined.Place
        "flag", "milestone" -> Icons.Outlined.Flag
        "target", "crosshair", "goal" -> Icons.Outlined.TrackChanges
        "award", "trophy", "medal" -> Icons.Outlined.EmojiEvents
        "heart", "health" -> Icons.Outlined.FavoriteBorder
        "lightbulb", "idea" -> Icons.Outlined.Lightbulb
        "palette", "design", "brush", "paintbrush" -> Icons.Outlined.Palette
        "pen-tool", "edit", "pencil", "pen" -> Icons.Outlined.Edit
        "home", "house" -> Icons.Outlined.Home
        "truck", "delivery" -> Icons.Outlined.LocalShipping
        "plane", "flight" -> Icons.Outlined.Flight
        "leaf", "eco", "sprout" -> Icons.Outlined.Eco
        "sun" -> Icons.Outlined.WbSunny
        "moon" -> Icons.Outlined.DarkMode
        "check-circle", "check-square", "tasks", "list-checks" -> Icons.Outlined.TaskAlt
        "git-branch", "git-commit", "git-pull-request", "workflow" -> Icons.Outlined.AccountTree
        "link", "link-2", "webhook", "plug" -> Icons.Outlined.Link
        "search" -> Icons.Outlined.Search
        "tag", "tags" -> Icons.Outlined.Label
        "ticket" -> Icons.Outlined.ConfirmationNumber
        else -> Icons.Outlined.Folder
    }
}
