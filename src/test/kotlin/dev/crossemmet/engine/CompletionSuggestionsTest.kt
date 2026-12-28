package dev.crossemmet.engine

import org.junit.Test
import kotlin.test.*

class CompletionSuggestionsTest {
    @Test fun exactResultsAlwaysWin() {
        (KeywordCatalog.shortcuts.map { it.abbreviation } + PropertyAliasCatalog.aliases.keys +
            listOf("w", "mi", "w100p", "aic2", "op.5")).forEach { input ->
            assertEquals(ExpansionEngine.expand(input), CompletionSuggestions.suggest(input), input)
        }
    }

    @Test fun propertyNamesPrefixesAndTypos() {
        mapOf("width" to "width", "widht" to "width", "wdth" to "width", "heig" to "height",
            "margin-inl" to "margin-inline").forEach { (input, property) ->
            val result = CompletionSuggestions.suggest(input).first()
            assertEquals("$property: ;", result.declaration, input)
            assertEquals(result.declaration.lastIndex, result.caretOffset, input)
        }
    }

    @Test fun keywordNamesAndTransposedAbbreviations() {
        listOf("hfit", "hcf", "height-fit-content").forEach { input ->
            val result = CompletionSuggestions.suggest(input).first()
            assertEquals("height: fit-content;", result.declaration, input)
            assertEquals(result.declaration.length, result.caretOffset, input)
        }
    }

    @Test fun numericSuffixesArePreservedAndValidated() {
        mapOf("widht100p" to "width: 100%;", "widht-1.5rem" to "width: -1.5rem;",
            "widht0" to "width: 0;").forEach { (input, expected) ->
            val result = CompletionSuggestions.suggest(input).first()
            assertEquals(expected, result.declaration, input)
            assertEquals(expected.length, result.caretOffset, input)
        }
        listOf("w12wat", "hfc12", "zi1.5", "op1px", "ad1px", "widht1s", "widht1wat").forEach {
            assertTrue(CompletionSuggestions.suggest(it).isEmpty(), it)
        }
    }

    @Test fun inputAndOutputAreBoundedAndDeterministic() {
        listOf("", "zz", "ha", "WIDHT", "hfit;", "width()", "w".repeat(49), "zzzzzzzz").forEach {
            assertTrue(CompletionSuggestions.suggest(it).isEmpty(), it)
        }
        listOf("height", "hfit", "margin", "border", "widht").forEach { input ->
            val results = CompletionSuggestions.suggest(input)
            assertTrue(results.isNotEmpty(), input)
            assertTrue(results.size <= CompletionSuggestions.LIMIT, input)
            assertEquals(results.size, results.map { it.declaration }.distinct().size, input)
            assertEquals(results, CompletionSuggestions.suggest(input), input)
        }
        assertTrue(ExpansionEngine.expand("widht").isEmpty(), "Direct expansion stays exact")
    }
}
