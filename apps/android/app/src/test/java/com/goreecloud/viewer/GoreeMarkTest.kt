// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer
import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class GoreeMarkTest {
    private val fixtures = File(System.getProperty("viewer.fixtures")!!)
    private val source = File(fixtures, "goreemark.gmd").readBytes()
    private val model = File(fixtures, "goreemark.json").readBytes()
    private fun wrap(blocks: String, forms: Int = 0, profile: String = "GoreeMark01") =
        """{"version":1,"trust":"t","document":{"blocks":[$blocks],"form_count":$forms,"profile":"$profile"}}""".toByteArray()
    private fun refused(bytes: ByteArray) = assertThrows(IllegalArgumentException::class.java) { GoreeMarkDocument.decode(bytes) }

    @Test fun engineMatchesDesktopModel() {
        assumeTrue(File(System.getProperty("viewer.engine")!!).isFile)
        assertArrayEquals(model, GoreeMarkEngine.preview(source))
        for (bad in listOf(byteArrayOf(), "# Markdown".toByteArray(), "<!-- goreemark:9.9 -->\n".toByteArray(), source + 0xff.toByte(),
            source + ByteArray(GoreeMarkProtocol.MAX_SOURCE) { 65 })) assertNull(GoreeMarkEngine.preview(bad))
        assertArrayEquals(model, GoreeMarkEngine.preview(source))
    }
    @Test fun decodesEveryBlockInOrder() {
        val d = GoreeMarkDocument.decode(model)
        assertEquals("Local source (not authenticated)", d.trust)
        assertEquals("Family learning", (d.blocks.first() as GoreeMarkDocument.Text).text)
        assertEquals("The end.", (d.blocks.last() as GoreeMarkDocument.Text).text)
        val kinds = d.blocks.map { if (it is GoreeMarkDocument.Text) it.kind else it::class.simpleName }.toSet()
        assertEquals(setOf("heading", "text", "code", "warning", "details", "Rule", "Calculation", "Table", "Chart", "Progress", "Quiz", "Layout", "Picture", "Form"), kinds)
        val quiz = d.blocks.filterIsInstance<GoreeMarkDocument.Quiz>().single()
        assertEquals("Second", quiz.choices[quiz.answer])
        assertEquals(listOf("Science", "20"), d.blocks.filterIsInstance<GoreeMarkDocument.Table>().single().rows[0])
        assertEquals(listOf("42"), d.blocks.filterIsInstance<GoreeMarkDocument.Calculation>().single().values)
        assertFalse(String(model).contains("example.invalid"))
        assertFalse(String(model).contains("0f8fad5b"))
        val text = d.blocks[1] as GoreeMarkDocument.Text
        assertTrue(text.text.contains("<img src=x>"))
        val styled = styled(text.runs)
        assertEquals(text.text, styled.text)
        assertTrue(styled.linksEmpty())
        assertEquals(setOf("bold", "italic", "strike", "code"), text.runs.filter { it.bold || it.italic || it.strike || it.code }.map { it.text }.toSet())
    }
    private fun androidx.compose.ui.text.AnnotatedString.linksEmpty() = getLinkAnnotations(0, length).isEmpty()

    @Test fun refusesUnknownOrMalformedReplies() {
        assertTrue(GoreeMarkDocument.decode(wrap("""{"kind":"rule"}""")).blocks.single() is GoreeMarkDocument.Rule)
        for (block in listOf(
            """{"kind":"script"}""", """{"kind":1}""", """{}""", """{"kind":"text","text":"a"}""", """{"kind":"text","text":"a","runs":[]}""",
            """{"kind":"text","text":"a","runs":[{"text":"a","bold":"true","italic":false,"strike":false,"code":false}]}""",
            """{"kind":"table","headers":["a"],"rows":[["b","c"]]}""", """{"kind":"table","headers":[],"rows":[]}""",
            """{"kind":"chart","title":"x","bars":[{"label":"a","value":-1}]}""", """{"kind":"chart","title":"x","bars":[{"label":"a","value":1.5}]}""",
            """{"kind":"progress","title":"x","value":3,"max":2}""", """{"kind":"progress","title":"x","value":0,"max":0}""",
            """{"kind":"quiz","title":"x","choices":["a"],"answer":1}""", """{"kind":"image","alt":"a","data":"AAAA"}""",
            """{"kind":"calculation","title":"x","values":[1]}""")) refused(wrap(block))
        refused(wrap("""{"kind":"rule"}""", forms = 1))
        refused(wrap("", profile = "Markdown"))
        refused(wrap(List(2049) { """{"kind":"rule"}""" }.joinToString(",")))
        refused("[".repeat(100_000).toByteArray())
        refused(model.copyOf(model.size - 2)); refused(byteArrayOf()); refused(byteArrayOf(0xff.toByte())); refused("null".toByteArray())
        refused(ByteArray(GoreeMarkProtocol.MAX_MODEL + 1) { 32 })
    }
    @Test fun boundsInputAndFrames() {
        assertEquals(GoreeMarkProtocol.MAX_SOURCE, GoreeMarkDocument.read(ByteArray(GoreeMarkProtocol.MAX_SOURCE).inputStream()).size)
        for (bad in listOf(ByteArray(0), ByteArray(GoreeMarkProtocol.MAX_SOURCE + 1)))
            assertThrows(IllegalArgumentException::class.java) { GoreeMarkDocument.read(bad.inputStream()) }
        val good = intArrayOf(GoreeMarkProtocol.MAGIC, 10, 5, 6, PdfProtocol.REQUIRED_FLAGS)
        assertEquals(10, GoreeMarkProtocol.validate(good, 1, 2).length)
        for ((index, value) in listOf(0 to 1, 1 to -1, 1 to GoreeMarkProtocol.MAX_MODEL + 1, 2 to 1, 2 to 0, 3 to 2, 3 to -1, 4 to 0))
            assertThrows(IllegalArgumentException::class.java) { GoreeMarkProtocol.validate(good.copyOf().also { it[index] = value }, 1, 2) }
        assertThrows(IllegalArgumentException::class.java) { GoreeMarkProtocol.validate(good.copyOf(4), 1, 2) }
    }
}
