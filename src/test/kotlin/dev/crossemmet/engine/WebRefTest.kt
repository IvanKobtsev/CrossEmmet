package dev.crossemmet.engine

import org.junit.Test
import kotlin.test.*

class WebRefTest {
    @Test fun shortcutSnapshot() {
        val expected = java.io.File("docs/abbreviations.md").readLines()
            .takeWhile { it != "## Common property aliases" }.filter { it.startsWith("| `") }
        assertEquals(expected, KeywordCatalog.shortcuts.map { "| `${it.abbreviation}` | `${it.property}: ${it.value};` |" })
    }

    private fun values(name: String, prefix: String) = ValueCompletionEngine.suggest(name, prefix).map { it.text }

    @Test fun vocabulary() {
        assertTrue(WebRef.properties().size > 800)
        val border = WebRef.property("border")!!
        assertContains(border.longhands, "border-width")
        assertContains(border.resetLonghands, "border-image")
        assertFails { WebRef.decode("""{"schemaVersion":2}""") }
        assertEquals("display: flex;", ExpansionEngine.expand("df").single().declaration)
    }

    @Test fun firstToken() {
        assertEquals(listOf("flex", "flow", "flow-root"), values("DISPLAY", "Fl"))
        assertContains(values("field-sizing", "co"), "content")
        assertFalse(PropertyCatalog.properties.any { it.name == "field-sizing" })
        assertEquals(listOf("fit-content", "fit-content()"), values("width", "fi"))
        assertContains(values("background-image", "lin"), "linear-gradient()")
        assertContains(values("width", "ca"), "calc()")
        assertContains(values("padding", "inh"), "inherit")
        assertTrue(values("padding", "au").isEmpty())
        assertTrue(values("unknown", "inh").isEmpty())
    }

    @Test fun units() {
        assertEquals(listOf("rem", "rlh"), values("width", "-12.3r"))
        assertContains(values("width", "1"), "%")
        assertFalse("%" in values("border-top-width", "1"))
        assertEquals(listOf("ms"), values("transition-duration", "2m"))
        assertTrue(values("opacity", ".5p").isEmpty())
        assertEquals(listOf("deg"), values("rotate", "45d"))
    }

    @Test fun fuzzyOnly() {
        assertTrue(ExpansionEngine.expand("fieldsizingco").isEmpty())
        assertContains(CompletionSuggestions.suggest("fieldsizingco").map { it.declaration }, "field-sizing: content;")
        assertContains(CompletionSuggestions.suggest("displayfl").map { it.declaration }, "display: flow-root;")
        val gradient = CompletionSuggestions.suggest("backgroundimagelin").single { "linear-gradient()" in it.declaration }
        assertEquals(");", gradient.declaration.substring(gradient.caretOffset))
    }

    @Test fun compareCuratedKeywords() {
        val missing = KeywordCatalog.shortcuts.filter { it.value !in WebRef.property(it.property)?.keywords.orEmpty() }
            .map { "${it.property}: ${it.value}" }.toSet()
        // Counter-style identifiers aren't enumerated by the formal syntax.
        assertEquals(setOf("list-style-type: circle", "list-style-type: disc", "list-style-type: square"), missing)
    }
}
