package dev.crossemmet.engine

import org.junit.Test
import kotlin.test.*

class ExpansionEngineTest {
    @Test fun commonPropertyAliases() {
        PropertyAliasCatalog.aliases.forEach { (alias, property) ->
            val candidates = ExpansionEngine.expand(alias)
            val candidate = candidates.first()
            assertEquals(property, candidate.property.name, alias)
            assertEquals("$property: ;", candidate.declaration, alias)
            assertEquals(candidate.declaration.indexOf(';'), candidate.caretOffset, alias)
            assertTrue(candidate.isCommonAlias, alias)
            assertEquals(candidates.size, candidates.map { it.property.name }.distinct().size, alias)
        }
        mapOf("bd" to "border", "bgc" to "background-color", "bdrs" to "border-radius",
            "bdrst" to "border-right-style", "bdtlrs" to "border-top-left-radius",
            "miw" to "min-width", "fz" to "font-size", "fxsh" to "flex-shrink"
        ).forEach { (alias, property) -> assertEquals(property, ExpansionEngine.expand(alias).first().property.name) }
    }
    @Test fun commonAliasNumericValues() {
        mapOf("bdrs8" to "border-radius: 8px;", "bdw0" to "border-width: 0;",
            "fz1.5rem" to "font-size: 1.5rem;", "op.5" to "opacity: .5;", "ord2" to "order: 2;",
            "miw-8" to "min-width: -8px;", "bdrs50%" to "border-radius: 50%;"
        ).forEach { (alias, expected) ->
            val candidate = ExpansionEngine.expand(alias).first()
            assertEquals(expected, candidate.declaration, alias)
            assertEquals(expected.length, candidate.caretOffset, alias)
        }
        listOf("bgc123", "bgc#fff", "bd1", "bdrs1s", "fz1deg", "op1px", "ord1.5", "BGC").forEach {
            assertTrue(ExpansionEngine.expand(it).isEmpty(), it)
        }
    }
    @Test fun aliasCollisionsAndLegacyInitials() {
        val candidates = ExpansionEngine.expand("op")
        assertEquals(listOf("opacity", "object-position"), candidates.map { it.property.name })
        assertTrue(candidates.first().isCommonAlias)
        assertFalse(candidates.last().isCommonAlias)
        PropertyCatalog.properties.forEach { property ->
            if (property.abbreviation !in KeywordCatalog.byAbbreviation) {
                assertTrue(ExpansionEngine.expand(property.abbreviation).any { it.property == property }, property.name)
            }
        }
        assertEquals("overflow: visible;", ExpansionEngine.expand("ov").single().declaration)
        assertEquals("align-items: center;", ExpansionEngine.expand("aic").single().declaration)
    }
    @Test fun keywordShortcuts() {
        mapOf("df" to "display: flex;", "jcc" to "justify-content: center;", "aic" to "align-items: center;", "fdc" to "flex-direction: column;", "posst" to "position: sticky;").forEach { (alias, expected) ->
            assertEquals(expected, ExpansionEngine.expand(alias).single().declaration)
        }
        KeywordCatalog.shortcuts.forEach {
            val result = ExpansionEngine.expand(it.abbreviation).single()
            assertEquals("${it.property}: ${it.value};", result.declaration)
            assertEquals(result.declaration.length, result.caretOffset)
            assertTrue(ExpansionEngine.expand(it.abbreviation + ":").isEmpty())
        }
        assertEquals("animation-iteration-count: 2;", ExpansionEngine.expand("aic2").single().declaration)
    }
    @Test fun textAlignCenter() {
        assertEquals("text-align: center;", ExpansionEngine.expand("tac").single().declaration)
        assertEquals("width: 12px;", ExpansionEngine.expand("w12").single { it.property.name == "width" }.declaration)
    }
    private fun declaration(input: String, property: String) = ExpansionEngine.expand(input).single { it.property.name == property }.declaration
    @Test fun logicalLengths() {
        assertEquals("margin-inline: 16px;", declaration("mi16", "margin-inline"))
        assertEquals("margin-inline-start: -8px;", declaration("mis-8", "margin-inline-start"))
        assertEquals("margin-inline: 1.5rem;", declaration("mi1.5rem", "margin-inline"))
        assertEquals("margin-inline: .5%;", declaration("mi.5%", "margin-inline"))
        assertEquals("margin-inline: 0;", declaration("mi0", "margin-inline"))
    }
    @Test fun numericCategories() {
        assertEquals("opacity: .5;", declaration("o.5", "opacity"))
        assertEquals("animation-duration: 100ms;", declaration("ad100", "animation-duration"))
        assertEquals("rotate: 90deg;", declaration("r90", "rotate"))
        assertEquals("animation-duration: 0ms;", declaration("ad0", "animation-duration"))
        assertEquals("rotate: 0deg;", declaration("r0", "rotate"))
        assertTrue(ExpansionEngine.expand("zi1.5").isEmpty())
        assertTrue(ExpansionEngine.expand("o1px").isEmpty())
        assertTrue(ExpansionEngine.expand("d1").isEmpty())
    }
    @Test fun percentageUnitAlias() {
        mapOf("w100p" to "width: 100%;", "mi-1.5p" to "margin-inline: -1.5%;",
            "bdrs.5p" to "border-radius: .5%;", "w0p" to "width: 0%;"
        ).forEach { (input, expected) ->
            val candidates = ExpansionEngine.expand(input)
            assertTrue(candidates.any { it.declaration == expected }, input)
            assertEquals(ExpansionEngine.expand(input.dropLast(1) + "%"), candidates, input)
        }
        listOf("o50p", "zi1p", "ad100p", "d1p").forEach {
            assertTrue(ExpansionEngine.expand(it).isEmpty(), it)
        }
        assertFalse(ExpansionEngine.expand("r90p").any { it.property.name == "rotate" })
        assertEquals("width: 100px;", declaration("w100px", "width"))
        assertEquals("width: 100pt;", declaration("w100pt", "width"))
    }
    @Test fun collisionsAndCaret() {
        assertTrue(ExpansionEngine.expand("mi").size > 1)
        val candidate = ExpansionEngine.expand("mis").single { it.property.name == "margin-inline-start" }
        assertEquals("margin-inline-start: ;", candidate.declaration)
        assertEquals(candidate.declaration.indexOf(';'), candidate.caretOffset)
        assertEquals(ExpansionEngine.expand("mi"), ExpansionEngine.expand("mi"))
    }
    @Test fun widthCaret() {
        mapOf("w" to "width: ;", "w100p" to "width: 100%;", "w0" to "width: 0;").forEach { (input, expected) ->
            val candidate = ExpansionEngine.expand(input).single { it.property.name == "width" }
            assertEquals(expected, candidate.declaration, input)
            assertEquals(if (input == "w") expected.lastIndex else expected.length, candidate.caretOffset, input)
        }
    }
    @Test fun invalidInputs() {
        listOf("", "MI16", "mi1..2", "mi16wat", "mi16+p8", "c#fff", "mi(1)", "unknown", "mi--2").forEach {
            assertTrue(ExpansionEngine.expand(it).isEmpty(), it)
        }
    }
    @Test fun catalogIntegrity() {
        val definitions = PropertyCatalog.properties
        assertEquals(definitions.size, definitions.map { it.name }.toSet().size)
        assertEquals(definitions.sortedBy { it.name }, definitions)
        assertTrue(definitions.size > 200)
    }
}
