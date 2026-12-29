package com.apps.kinety_mobile.ui.components.markdown

/**
 * Lightweight, dependency-free Markdown block & inline AST parser tailored for
 * Carion AI chatbot responses in Jetpack Compose.
 *
 * Supported block constructs:
 * - ATX headings (# .. ######)
 * - Fenced code blocks (```lang ... ``` or ~~~lang ... ~~~)
 * - GFM pipe tables (with header row, separator row, and alignment)
 * - Blockquotes (> ...)
 * - Unordered lists (-, *, +) with indentation nesting
 * - Ordered lists (1., 2., ...) with indentation nesting
 * - Task checklists (- [ ] / - [x])
 * - Horizontal rules (---, ***, ___)
 * - Paragraphs (preserving soft line breaks)
 *
 * Supported inline constructs:
 * - ***bold italic*** / ___bold italic___
 * - **bold** / __bold__
 * - *italic* / _italic_ (snake_case safe)
 * - ~~strikethrough~~
 * - `inline code`
 * - [label](url) links
 * - Auto-linked https:// and http:// URLs
 * - Backslash escapes (\*, \_, \`, etc.)
 */
sealed interface MarkdownBlock {
    data class Heading(val level: Int, val inlines: List<MarkdownInline>) : MarkdownBlock
    data class Paragraph(val inlines: List<MarkdownInline>) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class BlockQuote(val blocks: List<MarkdownBlock>) : MarkdownBlock
    data class BulletList(val items: List<ListItem>) : MarkdownBlock
    data class OrderedList(val startNumber: Int, val items: List<ListItem>) : MarkdownBlock
    data class Table(
        val headers: List<List<MarkdownInline>>,
        val alignments: List<TableAlignment>,
        val rows: List<List<List<MarkdownInline>>>
    ) : MarkdownBlock
    data object HorizontalRule : MarkdownBlock
}

data class ListItem(
    val inlines: List<MarkdownInline>,
    val indentLevel: Int = 0,
    val checked: Boolean? = null // null = normal item, true/false = task checkbox
)

enum class TableAlignment { LEFT, CENTER, RIGHT }

sealed interface MarkdownInline {
    data class Text(val value: String) : MarkdownInline
    data class Bold(val children: List<MarkdownInline>) : MarkdownInline
    data class Italic(val children: List<MarkdownInline>) : MarkdownInline
    data class BoldItalic(val children: List<MarkdownInline>) : MarkdownInline
    data class Strikethrough(val children: List<MarkdownInline>) : MarkdownInline
    data class Code(val code: String) : MarkdownInline
    data class Link(val label: List<MarkdownInline>, val url: String) : MarkdownInline
}

object MarkdownParser {

    private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
    private val hrRegex = Regex("""^\s*([-*_])(?:\s*\1){2,}\s*$""")
    private val fenceOpenRegex = Regex("""^\s*(`{3,}|~{3,})\s*([^\s`~]*)\s*$""")
    private val unorderedItemRegex = Regex("""^(\s*)[-*+]\s+(.*)$""")
    private val orderedItemRegex = Regex("""^(\s*)(\d+)[.)]\s+(.*)$""")
    private val taskPrefixRegex = Regex("""^\[([ xX])]\s+(.*)$""")
    private val tableSeparatorCellRegex = Regex("""^:?-{3,}:?$""")
    private val bareUrlRegex = Regex("""^https?://[^\s<>()]+[^\s<>().,;:!?'"]""")

    fun parse(raw: String): List<MarkdownBlock> {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        if (normalized.isBlank()) return emptyList()
        return parseLines(normalized.split('\n'))
    }

    private fun parseLines(lines: List<String>): List<MarkdownBlock> {
        val blocks = mutableListOf<MarkdownBlock>()
        var i = 0

        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            // Skip blank lines
            if (trimmed.isEmpty()) {
                i++
                continue
            }

            // 1. Fenced code block
            val fenceMatch = fenceOpenRegex.matchEntire(line)
            if (fenceMatch != null) {
                val fenceChars = fenceMatch.groupValues[1]
                val fenceChar = fenceChars.first()
                val fenceLen = fenceChars.length
                val language = fenceMatch.groupValues[2].trim()
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size) {
                    val closingTrimmed = lines[i].trim()
                    if (closingTrimmed.length >= fenceLen &&
                        closingTrimmed.all { it == fenceChar }
                    ) {
                        i++
                        break
                    }
                    codeLines.add(lines[i])
                    i++
                }
                blocks.add(MarkdownBlock.CodeBlock(language = language, code = codeLines.joinToString("\n")))
                continue
            }

            // 2. ATX Heading
            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length
                val content = headingMatch.groupValues[2].trimEnd().trimEnd('#').trimEnd()
                blocks.add(MarkdownBlock.Heading(level = level, inlines = parseInlines(content)))
                i++
                continue
            }

            // 3. Horizontal rule
            if (hrRegex.matches(line)) {
                blocks.add(MarkdownBlock.HorizontalRule)
                i++
                continue
            }

            // 4. GFM Table (header row + separator row)
            if (i + 1 < lines.size && isTableStart(line, lines[i + 1])) {
                val headerCells = splitTableRow(line)
                val alignments = parseTableAlignments(lines[i + 1], headerCells.size)
                val rows = mutableListOf<List<List<MarkdownInline>>>()
                i += 2
                while (i < lines.size && lines[i].contains('|') && lines[i].isNotBlank()) {
                    val rowCells = splitTableRow(lines[i])
                    val padded = List(headerCells.size) { colIdx ->
                        parseInlines(rowCells.getOrElse(colIdx) { "" })
                    }
                    rows.add(padded)
                    i++
                }
                blocks.add(
                    MarkdownBlock.Table(
                        headers = headerCells.map { parseInlines(it) },
                        alignments = alignments,
                        rows = rows
                    )
                )
                continue
            }

            // 5. Blockquote
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    val stripped = lines[i].trim().removePrefix(">").removePrefix(" ")
                    quoteLines.add(stripped)
                    i++
                }
                blocks.add(MarkdownBlock.BlockQuote(parseLines(quoteLines)))
                continue
            }

            // 6. Unordered list (including task lists)
            if (unorderedItemRegex.matches(line)) {
                val items = mutableListOf<ListItem>()
                while (i < lines.size) {
                    val m = unorderedItemRegex.matchEntire(lines[i]) ?: break
                    val indent = m.groupValues[1].replace("\t", "  ").length / 2
                    val rawBody = m.groupValues[2]
                    val taskMatch = taskPrefixRegex.matchEntire(rawBody)
                    val checked = taskMatch?.let { it.groupValues[1].equals("x", ignoreCase = true) }
                    val itemText = taskMatch?.groupValues?.get(2) ?: rawBody
                    items.add(
                        ListItem(
                            inlines = parseInlines(itemText),
                            indentLevel = indent.coerceAtMost(3),
                            checked = checked
                        )
                    )
                    i++
                }
                blocks.add(MarkdownBlock.BulletList(items))
                continue
            }

            // 7. Ordered list
            val firstOrdered = orderedItemRegex.matchEntire(line)
            if (firstOrdered != null) {
                val startNum = firstOrdered.groupValues[2].toIntOrNull() ?: 1
                val items = mutableListOf<ListItem>()
                while (i < lines.size) {
                    val m = orderedItemRegex.matchEntire(lines[i]) ?: break
                    val indent = m.groupValues[1].replace("\t", "  ").length / 2
                    items.add(
                        ListItem(
                            inlines = parseInlines(m.groupValues[3]),
                            indentLevel = indent.coerceAtMost(3)
                        )
                    )
                    i++
                }
                blocks.add(MarkdownBlock.OrderedList(startNumber = startNum, items = items))
                continue
            }

            // 8. Paragraph — collect contiguous non-blank lines that don't start another block
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val cur = lines[i]
                val curTrim = cur.trim()
                if (curTrim.isEmpty()) break
                if (paraLines.isNotEmpty() && isBlockStarter(cur, lines.getOrNull(i + 1))) break
                paraLines.add(curTrim)
                i++
            }
            if (paraLines.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(parseInlines(paraLines.joinToString("\n"))))
            }
        }

        return blocks
    }

    private fun isBlockStarter(line: String, nextLine: String?): Boolean {
        val trimmed = line.trim()
        if (fenceOpenRegex.matches(line)) return true
        if (headingRegex.matches(trimmed)) return true
        if (hrRegex.matches(line)) return true
        if (trimmed.startsWith(">")) return true
        if (unorderedItemRegex.matches(line)) return true
        if (orderedItemRegex.matches(line)) return true
        if (nextLine != null && isTableStart(line, nextLine)) return true
        return false
    }

    private fun isTableStart(headerLine: String, separatorLine: String): Boolean {
        if (!headerLine.contains('|') || !separatorLine.contains('|')) return false
        val headers = splitTableRow(headerLine)
        val separators = splitTableRow(separatorLine)
        if (headers.isEmpty() || separators.size != headers.size) return false
        return separators.all { tableSeparatorCellRegex.matches(it) }
    }

    private fun splitTableRow(line: String): List<String> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|") && !s.endsWith("\\|")) s = s.dropLast(1)
        return s.split('|').map { it.trim().replace("\\|", "|") }
    }

    private fun parseTableAlignments(separatorLine: String, colCount: Int): List<TableAlignment> {
        val cells = splitTableRow(separatorLine)
        return List(colCount) { idx ->
            val cell = cells.getOrElse(idx) { "---" }
            val left = cell.startsWith(":")
            val right = cell.endsWith(":")
            when {
                left && right -> TableAlignment.CENTER
                right -> TableAlignment.RIGHT
                else -> TableAlignment.LEFT
            }
        }
    }

    fun parseInlines(text: String): List<MarkdownInline> {
        val result = mutableListOf<MarkdownInline>()
        val buffer = StringBuilder()

        fun flushBuffer() {
            if (buffer.isNotEmpty()) {
                result.add(MarkdownInline.Text(buffer.toString()))
                buffer.clear()
            }
        }

        var i = 0
        val n = text.length

        while (i < n) {
            val c = text[i]

            // Backslash escape
            if (c == '\\' && i + 1 < n && text[i + 1] in "\\`*_{}[]()#+-.!|~") {
                buffer.append(text[i + 1])
                i += 2
                continue
            }

            // Inline code: `...`
            if (c == '`') {
                val closeIdx = text.indexOf('`', i + 1)
                if (closeIdx > i + 1) {
                    flushBuffer()
                    result.add(MarkdownInline.Code(text.substring(i + 1, closeIdx)))
                    i = closeIdx + 1
                    continue
                }
            }

            // Link: [label](url)
            if (c == '[') {
                val closeBracket = findMatchingBracket(text, i)
                if (closeBracket != -1 && closeBracket + 1 < n && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', closeBracket + 2)
                    if (closeParen != -1) {
                        val labelRaw = text.substring(i + 1, closeBracket)
                        val urlRaw = text.substring(closeBracket + 2, closeParen).trim()
                        if (urlRaw.isNotEmpty()) {
                            flushBuffer()
                            result.add(MarkdownInline.Link(parseInlines(labelRaw), urlRaw))
                            i = closeParen + 1
                            continue
                        }
                    }
                }
            }

            // Bold + Italic: ***...*** or ___...___
            if ((text.startsWith("***", i) || text.startsWith("___", i))) {
                val delim = text.substring(i, i + 3)
                val closeIdx = text.indexOf(delim, i + 3)
                if (closeIdx > i + 3) {
                    flushBuffer()
                    result.add(MarkdownInline.BoldItalic(parseInlines(text.substring(i + 3, closeIdx))))
                    i = closeIdx + 3
                    continue
                }
            }

            // Bold: **...** or __...__
            if (text.startsWith("**", i) || (text.startsWith("__", i) && !isWordChar(text.getOrNull(i - 1)))) {
                val delim = text.substring(i, i + 2)
                val closeIdx = findClosingDelimiter(text, delim, i + 2, requireWordBoundary = delim == "__")
                if (closeIdx > i + 2) {
                    flushBuffer()
                    result.add(MarkdownInline.Bold(parseInlines(text.substring(i + 2, closeIdx))))
                    i = closeIdx + 2
                    continue
                }
            }

            // Strikethrough: ~~...~~
            if (text.startsWith("~~", i)) {
                val closeIdx = text.indexOf("~~", i + 2)
                if (closeIdx > i + 2) {
                    flushBuffer()
                    result.add(MarkdownInline.Strikethrough(parseInlines(text.substring(i + 2, closeIdx))))
                    i = closeIdx + 2
                    continue
                }
            }

            // Italic: *...* or _..._ (avoid matching snake_case)
            if (c == '*' || (c == '_' && !isWordChar(text.getOrNull(i - 1)))) {
                val nextChar = text.getOrNull(i + 1)
                if (nextChar != null && !nextChar.isWhitespace() && nextChar != c) {
                    val closeIdx = findSingleClosingDelimiter(text, c, i + 1)
                    if (closeIdx > i + 1) {
                        flushBuffer()
                        result.add(MarkdownInline.Italic(parseInlines(text.substring(i + 1, closeIdx))))
                        i = closeIdx + 1
                        continue
                    }
                }
            }

            // Auto-link bare http(s):// URL
            if (c == 'h' && (text.startsWith("https://", i) || text.startsWith("http://", i))) {
                val match = bareUrlRegex.find(text.substring(i))
                if (match != null) {
                    val url = match.value
                    flushBuffer()
                    result.add(MarkdownInline.Link(listOf(MarkdownInline.Text(url)), url))
                    i += url.length
                    continue
                }
            }

            buffer.append(c)
            i++
        }

        flushBuffer()
        return result
    }

    private fun findMatchingBracket(text: String, openIdx: Int): Int {
        var depth = 0
        for (idx in openIdx until text.length) {
            when (text[idx]) {
                '[' -> depth++
                ']' -> {
                    depth--
                    if (depth == 0) return idx
                }
            }
        }
        return -1
    }

    private fun findClosingDelimiter(
        text: String,
        delim: String,
        startIdx: Int,
        requireWordBoundary: Boolean
    ): Int {
        var searchFrom = startIdx
        while (searchFrom < text.length) {
            val idx = text.indexOf(delim, searchFrom)
            if (idx == -1) return -1
            val after = text.getOrNull(idx + delim.length)
            if (!requireWordBoundary || !isWordChar(after)) {
                return idx
            }
            searchFrom = idx + 1
        }
        return -1
    }

    private fun findSingleClosingDelimiter(text: String, delim: Char, startIdx: Int): Int {
        var idx = startIdx
        while (idx < text.length) {
            if (text[idx] == '\\') {
                idx += 2
                continue
            }
            if (text[idx] == delim && !text[idx - 1].isWhitespace()) {
                val after = text.getOrNull(idx + 1)
                if (delim == '_' && isWordChar(after)) {
                    idx++
                    continue
                }
                if (after != delim) {
                    return idx
                }
            }
            idx++
        }
        return -1
    }

    private fun isWordChar(ch: Char?): Boolean {
        return ch != null && (ch.isLetterOrDigit())
    }
}
