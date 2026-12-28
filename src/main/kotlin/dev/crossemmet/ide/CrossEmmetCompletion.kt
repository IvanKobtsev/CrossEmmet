package dev.crossemmet.ide

import com.intellij.codeInsight.completion.*
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.codeInsight.lookup.AutoCompletionPolicy
import com.intellij.patterns.PlatformPatterns
import com.intellij.util.ProcessingContext
import dev.crossemmet.engine.ExpansionEngine
import dev.crossemmet.engine.CompletionSuggestions
import dev.crossemmet.engine.ValueCompletionEngine
import dev.crossemmet.engine.ValueSuggestion

class CrossEmmetCompletion : CompletionContributor() {
    init {
        extend(CompletionType.BASIC, PlatformPatterns.psiElement(), object : CompletionProvider<CompletionParameters>() {
            override fun addCompletions(parameters: CompletionParameters, context: ProcessingContext, result: CompletionResultSet) {
                if (parameters.editor.caretModel.caretCount != 1) return
                val slot = AbbreviationContext.find(parameters.originalFile, parameters.offset)
                if (slot == null) {
                    val value = ValueCompletionContext.find(parameters.originalFile, parameters.offset) ?: return
                    completeValue(parameters, result, value)
                    return
                }
                val exact = ExpansionEngine.expand(slot.text)
                val isFuzzy = exact.isEmpty()
                val candidates = if (isFuzzy) CompletionSuggestions.fuzzy(slot.text) else exact
                val target = result.withPrefixMatcher(slot.text)
                target.restartCompletionOnAnyPrefixChange()
                candidates.forEachIndexed { index, candidate ->
                    target.addElement(PrioritizedLookupElement.withPriority(AutoCompletionPolicy.NEVER_AUTOCOMPLETE.applyPolicy(LookupElementBuilder.create(candidate, candidate.declaration)
                        .withLookupString(slot.text)
                        .withPresentableText(candidate.declaration)
                        .withTypeText(if (isFuzzy) "CrossEmmet · fuzzy" else "CrossEmmet")
                        .withInsertHandler { insertion, _ ->
                            insertion.setAddCompletionChar(false)
                            ExpansionInsertion.insert(insertion.editor, insertion.startOffset, insertion.tailOffset, candidate)
                        }), when {
                            isFuzzy -> 80.0 - index
                            candidate.isCommonAlias -> 120.0
                            candidate.property.name == "width" || candidate.property.name == "height" -> 110.0
                            else -> 100.0
                        }))
                }
                if (!isFuzzy && candidates.isNotEmpty()) result.stopHere()
            }
        })
    }

    private fun completeValue(parameters: CompletionParameters, result: CompletionResultSet, context: ValueCompletionContext) {
        val suggestions = ValueCompletionEngine.suggest(context.property, context.prefix)
        if (suggestions.isEmpty()) return
        val native = mutableSetOf<String>()
        result.runRemainingContributors(parameters) { completion ->
            val item = completion.lookupElement
            native.add(item.lookupString.lowercase())
            if (item.lookupString.endsWith("(")) native.add(item.lookupString.lowercase() + ")")
            result.passResult(completion)
        }
        val units = suggestions.first() is ValueSuggestion.Unit
        val prefix = if (units) context.prefix.takeLastWhile { it.isLetter() || it == '%' } else context.prefix
        val target = result.withPrefixMatcher(prefix)
        target.restartCompletionOnAnyPrefixChange()
        for (value in suggestions) {
            val key = value.text.lowercase()
            if (key in native || (units && context.prefix.dropLast(prefix.length) + key in native)) continue
            if (value is ValueSuggestion.Function && value.name.lowercase() in native &&
                suggestions.none { it is ValueSuggestion.Keyword && it.text == value.name }) continue
            val item = LookupElementBuilder.create(value, value.text)
                .withTypeText("CrossEmmet · CSS")
                .withInsertHandler { insertion, _ ->
                    if (value is ValueSuggestion.Function) {
                        insertion.editor.caretModel.moveToOffset(insertion.tailOffset - 1)
                        if (insertion.completionChar == '(') insertion.setAddCompletionChar(false)
                    }
                }
            target.addElement(PrioritizedLookupElement.withPriority(
                AutoCompletionPolicy.NEVER_AUTOCOMPLETE.applyPolicy(item), -1.0))
        }
    }
}
