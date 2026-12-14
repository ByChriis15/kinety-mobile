package com.apps.kinety_mobile.ui.components.markdown

import com.apps.kinety_mobile.ui.theme.KinetyMono
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.staticCompositionLocalOf
import com.apps.kinety_mobile.data.model.TicketText
import com.apps.kinety_mobile.ui.theme.StatusOnlineEmerald
import kotlinx.coroutines.delay

/** Abre el detalle de un ticket cuando el usuario toca un `tkt_…` en una respuesta; null = se muestra como código. */
val LocalOpenTicket = staticCompositionLocalOf<((String) -> Unit)?> { null }

/**
 * Renders Markdown content inside Carion AI chat bubbles with full Material 3 theme support.
 */
@Composable
fun CarionMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 13.5.sp,
    lineHeight: TextUnit = 19.5.sp
) {
    val blocks = remember(markdown) { MarkdownParser.parse(markdown) }
    if (blocks.isEmpty()) return

    SelectionContainer(modifier = modifier) {
        MarkdownBlocksColumn(
            blocks = blocks,
            textColor = textColor,
            fontSize = fontSize,
            lineHeight = lineHeight
        )
    }
}

@Composable
private fun MarkdownBlocksColumn(
    blocks: List<MarkdownBlock>,
    textColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> HeadingBlock(block, textColor)
                is MarkdownBlock.Paragraph -> ParagraphBlock(block, textColor, fontSize, lineHeight)
                is MarkdownBlock.CodeBlock -> CodeBlockCard(block)
                is MarkdownBlock.BlockQuote -> BlockQuoteCard(block, textColor, fontSize, lineHeight)
                is MarkdownBlock.BulletList -> BulletListBlock(block, textColor, fontSize, lineHeight)
                is MarkdownBlock.OrderedList -> OrderedListBlock(block, textColor, fontSize, lineHeight)
                is MarkdownBlock.Table -> TableBlockCard(block, textColor)
                MarkdownBlock.HorizontalRule -> HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun HeadingBlock(
    block: MarkdownBlock.Heading,
    textColor: Color
) {
    val (size, lineH) = when (block.level) {
        1 -> 17.5.sp to 23.sp
        2 -> 15.5.sp to 21.sp
        3 -> 14.5.sp to 20.sp
        else -> 13.5.sp to 19.sp
    }
    val annotated = buildInlineAnnotatedString(
        inlines = block.inlines,
        linkColor = MaterialTheme.colorScheme.primary,
        codeBackground = MaterialTheme.colorScheme.surfaceVariant,
        codeColor = MaterialTheme.colorScheme.primary
    )
    Text(
        text = annotated,
        style = TextStyle(
            color = textColor,
            fontSize = size,
            lineHeight = lineH,
            fontWeight = FontWeight.Bold
        ),
        modifier = Modifier.padding(top = if (block.level <= 2) 4.dp else 2.dp)
    )
}

@Composable
private fun ParagraphBlock(
    block: MarkdownBlock.Paragraph,
    textColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit
) {
    val annotated = buildInlineAnnotatedString(
        inlines = block.inlines,
        linkColor = MaterialTheme.colorScheme.primary,
        codeBackground = MaterialTheme.colorScheme.surfaceVariant,
        codeColor = MaterialTheme.colorScheme.primary
    )
    Text(
        text = annotated,
        style = TextStyle(
            color = textColor,
            fontSize = fontSize,
            lineHeight = lineHeight
        )
    )
}

@Composable
private fun CodeBlockCard(block: MarkdownBlock.CodeBlock) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(block.code) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
    ) {
        // Header bar with language tag + copy button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = block.language.ifBlank { "código" }.lowercase(),
                fontFamily = KinetyMono,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(block.code))
                        copied = true
                    }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = "Copiar código",
                    tint = if (copied) StatusOnlineEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (copied) "Copiado" else "Copiar",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (copied) StatusOnlineEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            Text(
                text = block.code,
                fontFamily = KinetyMono,
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 17.5.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun BlockQuoteCard(
    block: MarkdownBlock.BlockQuote,
    textColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit
) {
    val shape = RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp, topStart = 2.dp, bottomStart = 2.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            MarkdownBlocksColumn(
                blocks = block.blocks,
                textColor = textColor.copy(alpha = 0.85f),
                fontSize = fontSize,
                lineHeight = lineHeight
            )
        }
    }
}

@Composable
private fun BulletListBlock(
    block: MarkdownBlock.BulletList,
    textColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        block.items.forEach { item ->
            val indentDp = (item.indentLevel * 14).dp
            val annotated = buildInlineAnnotatedString(
                inlines = item.inlines,
                linkColor = MaterialTheme.colorScheme.primary,
                codeBackground = MaterialTheme.colorScheme.surfaceVariant,
                codeColor = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = indentDp),
                verticalAlignment = Alignment.Top
            ) {
                if (item.checked != null) {
                    Icon(
                        imageVector = if (item.checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = null,
                        tint = if (item.checked) StatusOnlineEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 2.dp, end = 6.dp)
                            .size(15.dp)
                    )
                } else {
                    val bullet = when (item.indentLevel) {
                        0 -> "•"
                        1 -> "◦"
                        else -> "▪"
                    }
                    Text(
                        text = bullet,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 7.dp)
                    )
                }
                Text(
                    text = annotated,
                    style = TextStyle(
                        color = if (item.checked == true) textColor.copy(alpha = 0.7f) else textColor,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        textDecoration = if (item.checked == true) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OrderedListBlock(
    block: MarkdownBlock.OrderedList,
    textColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        block.items.forEachIndexed { idx, item ->
            val number = block.startNumber + idx
            val indentDp = (item.indentLevel * 14).dp
            val annotated = buildInlineAnnotatedString(
                inlines = item.inlines,
                linkColor = MaterialTheme.colorScheme.primary,
                codeBackground = MaterialTheme.colorScheme.surfaceVariant,
                codeColor = MaterialTheme.colorScheme.primary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = indentDp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "$number.",
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = KinetyMono,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = lineHeight,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(
                    text = annotated,
                    style = TextStyle(
                        color = textColor,
                        fontSize = fontSize,
                        lineHeight = lineHeight
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TableBlockCard(
    block: MarkdownBlock.Table,
    textColor: Color
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .horizontalScroll(rememberScrollState())
    ) {
        Column(modifier = Modifier.width(IntrinsicSize.Max)) {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                block.headers.forEachIndexed { colIdx, cellInlines ->
                    val align = block.alignments.getOrElse(colIdx) { TableAlignment.LEFT }.toTextAlign()
                    val annotated = buildInlineAnnotatedString(
                        inlines = cellInlines,
                        linkColor = MaterialTheme.colorScheme.primary,
                        codeBackground = MaterialTheme.colorScheme.background,
                        codeColor = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = annotated,
                        style = TextStyle(
                            color = textColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = align
                        ),
                        modifier = Modifier
                            .widthIn(min = 84.dp, max = 200.dp)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            // Data rows
            block.rows.forEachIndexed { rowIdx, row ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                val rowBg = if (rowIdx % 2 == 1) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                } else {
                    Color.Transparent
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                ) {
                    row.forEachIndexed { colIdx, cellInlines ->
                        val align = block.alignments.getOrElse(colIdx) { TableAlignment.LEFT }.toTextAlign()
                        val annotated = buildInlineAnnotatedString(
                            inlines = cellInlines,
                            linkColor = MaterialTheme.colorScheme.primary,
                            codeBackground = MaterialTheme.colorScheme.surfaceVariant,
                            codeColor = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = annotated,
                            style = TextStyle(
                                color = textColor,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                textAlign = align
                            ),
                            modifier = Modifier
                                .widthIn(min = 84.dp, max = 200.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun TableAlignment.toTextAlign(): TextAlign = when (this) {
    TableAlignment.LEFT -> TextAlign.Start
    TableAlignment.CENTER -> TextAlign.Center
    TableAlignment.RIGHT -> TextAlign.End
}

@Composable
private fun buildInlineAnnotatedString(
    inlines: List<MarkdownInline>,
    linkColor: Color,
    codeBackground: Color,
    codeColor: Color
): AnnotatedString {
    val onOpenTicket = LocalOpenTicket.current
    return buildAnnotatedString {
        appendInlines(
            inlines = inlines,
            linkColor = linkColor,
            codeBackground = codeBackground,
            codeColor = codeColor,
            onOpenTicket = onOpenTicket,
            mono = KinetyMono
        )
    }
}

private fun AnnotatedString.Builder.appendInlines(
    inlines: List<MarkdownInline>,
    linkColor: Color,
    codeBackground: Color,
    codeColor: Color,
    onOpenTicket: ((String) -> Unit)? = null,
    mono: FontFamily = FontFamily.Monospace
) {
    inlines.forEach { node ->
        when (node) {
            is MarkdownInline.Text -> append(node.value)
            is MarkdownInline.Bold -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                appendInlines(node.children, linkColor, codeBackground, codeColor, onOpenTicket, mono)
                pop()
            }
            is MarkdownInline.Italic -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                appendInlines(node.children, linkColor, codeBackground, codeColor, onOpenTicket, mono)
                pop()
            }
            is MarkdownInline.BoldItalic -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                appendInlines(node.children, linkColor, codeBackground, codeColor, onOpenTicket, mono)
                pop()
            }
            is MarkdownInline.Strikethrough -> {
                pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                appendInlines(node.children, linkColor, codeBackground, codeColor, onOpenTicket, mono)
                pop()
            }
            is MarkdownInline.Code -> if (onOpenTicket != null && TicketText.publicIdPattern.matches(node.code.trim())) {
                // Id de ticket (tkt_…): chip tocable que abre el detalle.
                val ticketId = node.code.trim()
                pushLink(
                    LinkAnnotation.Clickable(
                        tag = ticketId,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                fontFamily = mono,
                                color = linkColor,
                                background = codeBackground,
                                fontWeight = FontWeight.Medium
                            )
                        ),
                        linkInteractionListener = { onOpenTicket(ticketId) }
                    )
                )
                append(" Ticket · ${TicketText.shortPublicId(ticketId)} ")
                pop()
            } else {
                pushStyle(
                    SpanStyle(
                        fontFamily = mono,
                        fontSize = 12.sp,
                        color = codeColor,
                        background = codeBackground
                    )
                )
                append(" ${node.code} ")
                pop()
            }
            is MarkdownInline.Link -> {
                val safeUrl = node.url.trim()
                val isClickableUrl = safeUrl.startsWith("http://", ignoreCase = true) ||
                    safeUrl.startsWith("https://", ignoreCase = true) ||
                    safeUrl.startsWith("mailto:", ignoreCase = true)
                if (isClickableUrl) {
                    pushLink(
                        LinkAnnotation.Url(
                            url = safeUrl,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        )
                    )
                    appendInlines(node.label, linkColor, codeBackground, codeColor, onOpenTicket, mono)
                    pop()
                } else {
                    pushStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium))
                    appendInlines(node.label, linkColor, codeBackground, codeColor, onOpenTicket, mono)
                    pop()
                }
            }
        }
    }
}
