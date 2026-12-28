package dev.crossemmet.engine

sealed interface ValueSuggestion {
    val text: String
    data class Keyword(override val text: String) : ValueSuggestion
    data class Function(val name: String) : ValueSuggestion { override val text = "$name()" }
    data class Unit(override val text: String) : ValueSuggestion
}

object ValueCompletionEngine {
    private val math = setOf("calc", "min", "max", "clamp")
    private val numeric = Regex("""[+-]?(?:[0-9]+(?:\.[0-9]+)?|\.[0-9]+)([a-z%]*)""")

    fun suggest(property: String, prefix: String): List<ValueSuggestion> {
        val definition = WebRef.property(property) ?: return emptyList()
        val token = prefix.lowercase()
        val suffix = numeric.matchEntire(token)?.groupValues?.get(1)
        if (suffix != null) {
            return definition.valueTypes.flatMap(CssUnitCatalog::units).distinct()
                .filter { it.startsWith(suffix) && it != suffix }
                .sorted().map(ValueSuggestion::Unit)
        }
        return values(definition, token, compact = false)
    }

    private fun values(property: CssProperty, prefix: String, compact: Boolean): List<ValueSuggestion> {
        val keywords = property.keywords + WebRef.property("all")?.keywords.orEmpty()
        val functions = if (property.valueTypes.isEmpty()) property.functions else property.functions + math
        return (keywords.map(ValueSuggestion::Keyword) + functions.map(ValueSuggestion::Function))
            .filter {
                val key = if (compact) it.text.replace("-", "") else it.text
                key.startsWith(prefix, ignoreCase = true)
            }
            .sortedWith(compareBy({ !it.text.equals(prefix, ignoreCase = true) }, { it.text.length }, { it.text }))
    }

    // Only full property names participate. Never register WebRef entries as abbreviations.
    private val names by lazy { WebRef.properties().groupBy { it.name.replace("-", "") } }

    internal fun declarations(query: String): Sequence<ExpansionCandidate> = sequence {
        for (split in query.lastIndex downTo 1) {
            val matches = names[query.take(split)] ?: continue
            for (property in matches) {
                val definition = PropertyCatalog.properties.firstOrNull { it.name == property.name }
                    ?: PropertyDefinition(property.name, NumericKind.NONE)
                for (value in values(property, query.substring(split), compact = true)) {
                    val text = "${property.name}: ${value.text};"
                    yield(ExpansionCandidate(definition, text,
                        if (value is ValueSuggestion.Function) text.length - 2 else text.length))
                }
            }
        }
    }
}
