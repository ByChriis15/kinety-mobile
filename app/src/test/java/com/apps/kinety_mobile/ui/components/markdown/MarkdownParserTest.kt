package com.apps.kinety_mobile.ui.components.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun parsesHeadingsAndParagraphs() {
        val md = """
            # Resumen del Sprint
            
            Todo va **muy bien** en `kinety-mobile`.
            ## Detalles
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(3, blocks.size)

        val h1 = blocks[0] as MarkdownBlock.Heading
        assertEquals(1, h1.level)
        assertEquals(listOf(MarkdownInline.Text("Resumen del Sprint")), h1.inlines)

        val p = blocks[1] as MarkdownBlock.Paragraph
        assertEquals(
            listOf(
                MarkdownInline.Text("Todo va "),
                MarkdownInline.Bold(listOf(MarkdownInline.Text("muy bien"))),
                MarkdownInline.Text(" en "),
                MarkdownInline.Code("kinety-mobile"),
                MarkdownInline.Text(".")
            ),
            p.inlines
        )

        val h2 = blocks[2] as MarkdownBlock.Heading
        assertEquals(2, h2.level)
    }

    @Test
    fun parsesFencedCodeBlocksWithLanguage() {
        val md = """
            ```kotlin
            val x = 42
            println(x)
            ```
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(1, blocks.size)
        val code = blocks[0] as MarkdownBlock.CodeBlock
        assertEquals("kotlin", code.language)
        assertEquals("val x = 42\nprintln(x)", code.code)
    }

    @Test
    fun parsesUnorderedOrderedAndTaskLists() {
        val md = """
            - Primero
              - Anidado
            - [x] Completada
            - [ ] Pendiente
            
            1. Paso uno
            2. Paso dos
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(2, blocks.size)

        val bullet = blocks[0] as MarkdownBlock.BulletList
        assertEquals(4, bullet.items.size)
        assertEquals(0, bullet.items[0].indentLevel)
        assertEquals(1, bullet.items[1].indentLevel)
        assertEquals(true, bullet.items[2].checked)
        assertEquals(false, bullet.items[3].checked)

        val ordered = blocks[1] as MarkdownBlock.OrderedList
        assertEquals(1, ordered.startNumber)
        assertEquals(2, ordered.items.size)
    }

    @Test
    fun parsesGfmTableWithAlignments() {
        val md = """
            | Issue | Estado | Prioridad |
            | :--- | :---: | ---: |
            | **KIN-12** | Done | Alta |
            | KIN-15 | `In Progress` | Media |
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(1, blocks.size)
        val table = blocks[0] as MarkdownBlock.Table
        assertEquals(3, table.headers.size)
        assertEquals(
            listOf(TableAlignment.LEFT, TableAlignment.CENTER, TableAlignment.RIGHT),
            table.alignments
        )
        assertEquals(2, table.rows.size)
        assertEquals(
            listOf(MarkdownInline.Bold(listOf(MarkdownInline.Text("KIN-12")))),
            table.rows[0][0]
        )
        assertEquals(
            listOf(MarkdownInline.Code("In Progress")),
            table.rows[1][1]
        )
    }

    @Test
    fun parsesBlockQuoteAndHorizontalRule() {
        val md = """
            > Nota importante para **Carion**
            
            ---
        """.trimIndent()

        val blocks = MarkdownParser.parse(md)
        assertEquals(2, blocks.size)
        val quote = blocks[0] as MarkdownBlock.BlockQuote
        assertEquals(1, quote.blocks.size)
        assertTrue(blocks[1] is MarkdownBlock.HorizontalRule)
    }

    @Test
    fun preservesSnakeCaseAndParsesInlineLinksAndFormatting() {
        val inlines = MarkdownParser.parseInlines(
            "Usa `my_var` o snake_case_name con *cursiva*, ~~tachado~~, ***ambos*** y [Kinety](https://kinety.app)."
        )
        assertEquals(
            listOf(
                MarkdownInline.Text("Usa "),
                MarkdownInline.Code("my_var"),
                MarkdownInline.Text(" o snake_case_name con "),
                MarkdownInline.Italic(listOf(MarkdownInline.Text("cursiva"))),
                MarkdownInline.Text(", "),
                MarkdownInline.Strikethrough(listOf(MarkdownInline.Text("tachado"))),
                MarkdownInline.Text(", "),
                MarkdownInline.BoldItalic(listOf(MarkdownInline.Text("ambos"))),
                MarkdownInline.Text(" y "),
                MarkdownInline.Link(listOf(MarkdownInline.Text("Kinety")), "https://kinety.app"),
                MarkdownInline.Text(".")
            ),
            inlines
        )
    }

    @Test
    fun autoLinksBareUrls() {
        val inlines = MarkdownParser.parseInlines("Visita https://kinety.app/docs para más info.")
        assertEquals(
            listOf(
                MarkdownInline.Text("Visita "),
                MarkdownInline.Link(
                    listOf(MarkdownInline.Text("https://kinety.app/docs")),
                    "https://kinety.app/docs"
                ),
                MarkdownInline.Text(" para más info.")
            ),
            inlines
        )
    }
}
