package dev.crossemmet.engine

import org.junit.Test
import kotlin.test.*

class ExpansionEngineTest {
    @Test fun sizingKeywords() {
        mapOf(
            "hf" to "height: fit-content;", "hfc" to "height: fit-content;",
            "wf" to "width: fit-content;", "wfc" to "width: fit-content;",
            "wa" to "width: auto;", "wmic" to "width: min-content;", "wmac" to "width: max-content;",
            "miwfc" to "min-width: fit-content;", "mawfc" to "max-width: fit-content;",
            "miha" to "min-height: auto;", "mahn" to "max-height: none;",
            "iszfc" to "inline-size: fit-content;", "bszf" to "block-size: fit-content;",
            "miiszmic" to "min-inline-size: min-content;", "maiszmac" to "max-inline-size: max-content;",
            "mibsza" to "min-block-size: auto;", "mabszn" to "max-block-size: none;",
            "fbfc" to "flex-basis: fit-content;", "fxbc" to "flex-basis: content;"
        ).forEach { (input, expected) ->
            val candidate = ExpansionEngine.expand(input).single()
            assertEquals(expected, candidate.declaration, input)
            assertEquals(expected.length, candidate.caretOffset, input)
        }
        assertEquals("writing-mode: ;", ExpansionEngine.expand("wm").single().declaration)
        assertEquals("hyphens: manual;", ExpansionEngine.expand("hm").single().declaration)
        listOf("mwfc", "misfc", "hf10", "hfc10", "wfc10px").forEach {
            assertTrue(ExpansionEngine.expand(it).isEmpty(), it)
        }
    }
    @Test fun broaderKeywordGroups() {
        mapOf(
            "ma" to "margin: auto;", "mia" to "margin-inline: auto;",
            "iiea" to "inset-inline-end: auto;", "la" to "left: auto;",
            "spla" to "scroll-padding-left: auto;", "gn" to "gap: normal;",
            "rgnm" to "row-gap: normal;", "zia" to "z-index: auto;",
            "cwa" to "column-width: auto;", "cca" to "column-count: auto;", "ara" to "aspect-ratio: auto;",
            "fzxxs" to "font-size: xx-small;", "fzxxxl" to "font-size: xxx-large;",
            "fzsm" to "font-size: smaller;", "fzlg" to "font-size: larger;",
            "lhn" to "line-height: normal;", "ltsnm" to "letter-spacing: normal;",
            "wsnm" to "word-spacing: normal;", "vatt" to "vertical-align: text-top;",
            "hn" to "hyphens: none;", "wmvr" to "writing-mode: vertical-rl;",
            "twmnw" to "text-wrap-mode: nowrap;", "twsp" to "text-wrap-style: pretty;",
            "bdtsdt" to "border-top-style: dotted;", "biswtk" to "border-inline-start-width: thick;",
            "olsdb" to "outline-style: double;", "olwm" to "outline-width: medium;",
            "oia" to "overflow-inline: auto;", "obh" to "overflow-block: hidden;",
            "psbl" to "place-self: baseline;", "obic" to "overscroll-behavior-inline: contain;",
            "ssac" to "scroll-snap-align: center;", "adar" to "animation-direction: alternate-reverse;",
            "afmbt" to "animation-fill-mode: both;", "apsp" to "animation-play-state: paused;",
            "atfeio" to "animation-timing-function: ease-in-out;",
            "ttfss" to "transition-timing-function: step-start;", "aici" to "animation-iteration-count: infinite;"
        ).forEach { (input, expected) ->
            val candidate = assertNotNull(ExpansionEngine.expand(input).singleOrNull(), input)
            assertEquals(expected, candidate.declaration, input)
        }
    }
    @Test fun generatedKeywordsRespectCompatibilityAndValidity() {
        mapOf(
            "bdsd" to "border-style: dashed;", "bdsdt" to "border-style: dotted;",
            "fwnm" to "font-weight: normal;", "isa" to "isolation: auto;",
            "aic" to "align-items: center;", "wsn" to "white-space: normal;",
            "sbs" to "scroll-behavior: smooth;"
        ).forEach { (input, expected) -> assertEquals(expected, ExpansionEngine.expand(input).single().declaration, input) }
        val entries = KeywordCatalog.shortcuts
        assertEquals(entries.sortedBy { it.abbreviation }, entries)
        assertEquals(entries.size, entries.map { it.abbreviation }.distinct().size)
        assertFalse(entries.any { it.property == "width" && it.value == "none" })
        assertFalse(entries.any { it.property.startsWith("max-") && it.value == "auto" })
        assertFalse(entries.any { (it.property == "padding" || it.property.startsWith("padding-")) && it.value == "auto" })
        assertFalse(entries.any { it.property == "outline-style" && it.value == "hidden" })
        assertTrue(ExpansionEngine.expand("ha").isEmpty(), "height auto and hyphens auto are ambiguous")
        assertEquals("inline-size: 12px;", declaration("isz12", "inline-size"))
        assertEquals("max-block-size: 50%;", declaration("mabsz50p", "max-block-size"))
    }
    @Test fun generatedCollisionsAreResolvedAsABatch() {
        val existing = listOf(KeywordShortcut("hf", "height", "fit-content"))
        val generated = listOf(
            KeywordShortcut("hf", "height", "auto"),
            KeywordShortcut("new", "width", "auto"), KeywordShortcut("new", "height", "auto"),
            KeywordShortcut("h", "height", "auto"), KeywordShortcut("bd", "border", "none"),
            KeywordShortcut("hfc", "height", "fit-content"), KeywordShortcut("hfc", "height", "fit-content")
        )
        val expected = listOf(existing.single(), KeywordShortcut("hfc", "height", "fit-content"))
        assertEquals(expected, KeywordCatalog.mergeShortcuts(existing, generated))
        assertEquals(expected, KeywordCatalog.mergeShortcuts(existing.reversed(), generated.reversed()))
    }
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
