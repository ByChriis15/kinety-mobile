package com.apps.kinety_mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.apps.kinety_mobile.data.model.User

private val MENTION_TOKEN_REGEX = Regex("@([a-zA-Z0-9._-]+)")
private val ACTIVE_MENTION_END_REGEX = Regex("(?:^|\\s)@([a-zA-Z0-9._-]*)$")

/**
 * Computes the @mention handle matching Kinety Web (IssueComments.tsx) and Go backend (issue_comments.go).
 */
fun memberMentionHandle(user: User): String {
    val emailPrefix = user.email.trim().substringBefore("@").lowercase()
    if (emailPrefix.isNotBlank()) return emailPrefix
    return user.name.trim().lowercase().replace(Regex("[^a-z0-9._-]"), "")
}

/**
 * If the text ends with an active `@query` mention token, returns the query (possibly empty `""`).
 * Otherwise returns null.
 */
fun detectActiveMentionQuery(text: String): String? {
    val match = ACTIVE_MENTION_END_REGEX.find(text) ?: return null
    return match.groupValues[1]
}

/**
 * Replaces the trailing `@query` in [text] with `@handle `.
 */
fun insertMentionAtEnd(text: String, handle: String): String {
    val match = ACTIVE_MENTION_END_REGEX.find(text) ?: return if (text.isEmpty() || text.last().isWhitespace()) {
        "$text@$handle "
    } else {
        "$text @$handle "
    }
    val atIndex = text.lastIndexOf('@')
    if (atIndex < 0) return "$text@$handle "
    return text.substring(0, atIndex) + "@$handle "
}

/**
 * Appends `@` (with a leading space if needed) so tapping the quick `@` button opens the mention strip.
 */
fun appendMentionTrigger(text: String): String {
    if (detectActiveMentionQuery(text) != null) return text
    return if (text.isEmpty() || text.last().isWhitespace()) "$text@" else "$text @"
}

/**
 * Horizontal autocomplete strip for @mentions shown above comment and issue description inputs.
 */
@Composable
fun MentionSuggestionsStrip(
    members: List<User>,
    query: String?,
    onSelect: (User) -> Unit,
    modifier: Modifier = Modifier
) {
    if (query == null || members.isEmpty()) return

    val q = query.trim().lowercase()
    val filtered = remember(members, q) {
        members.filter { member ->
            val handle = memberMentionHandle(member)
            q.isEmpty() ||
                handle.contains(q) ||
                member.name.lowercase().contains(q) ||
                member.email.lowercase().contains(q)
        }.take(8)
    }

    if (filtered.isEmpty()) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Mencionar miembro",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filtered.forEach { member ->
                val handle = memberMentionHandle(member)
                val avatarColor = parseHexColorOrDefault(member.color, MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(50))
                        .clickable { onSelect(member) }
                        .padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(avatarColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = member.initials.ifBlank { member.name.take(1).uppercase() },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = member.name,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 13.sp
                        )
                        Text(
                            text = "@$handle",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            lineHeight = 12.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Renders text with `@username` mentions visually highlighted in the theme primary color.
 */
@Composable
fun MentionHighlightedText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    val primary = MaterialTheme.colorScheme.primary
    val annotated = remember(text, primary) {
        buildAnnotatedString {
            var lastIndex = 0
            MENTION_TOKEN_REGEX.findAll(text).forEach { match ->
                if (match.range.first > lastIndex) {
                    append(text.substring(lastIndex, match.range.first))
                }
                withStyle(
                    SpanStyle(
                        color = primary,
                        fontWeight = FontWeight.SemiBold,
                        background = primary.copy(alpha = 0.12f)
                    )
                ) {
                    append(match.value)
                }
                lastIndex = match.range.last + 1
            }
            if (lastIndex < text.length) {
                append(text.substring(lastIndex))
            }
        }
    }

    Text(
        text = annotated,
        modifier = modifier,
        style = style,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight
    )
}
