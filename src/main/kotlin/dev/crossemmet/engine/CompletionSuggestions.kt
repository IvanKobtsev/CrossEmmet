package dev.crossemmet.engine

/** Completion-only fallback; exact expansion remains the first and cheapest path. */
object CompletionSuggestions {
    const val LIMIT = 8
    private const val MAX_INPUT_LENGTH = 48
    private val syntax = Regex("^([a-z]+(?:-[a-z]+)*)([+-]?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+))?([a-z%]*)$")
    private data class Entry(val candidate: ExpansionCandidate, val keys: List<String>, val keyword: Boolean)
    private data class Match(val candidate: ExpansionCandidate, val score: Int)

    // Built once, only on the first eligible miss. No IDE indexes, I/O, or edit-distance matrices.
    private val index: List<Entry> by lazy {
        val prefixes = PropertyCatalog.properties.associateWith { property ->
            setOf(property.abbreviation) + PropertyAliasCatalog.aliases.filterValues { it == property.name }.keys
        }
        val properties = PropertyCatalog.properties.associateBy { it.name }
        buildList {
            prefixes.forEach { (property, aliases) ->
                add(Entry(checkNotNull(ExpansionEngine.expandProperty(property, "", "")),
                    (aliases + property.name.replace("-", "")).toList(), false))
            }
            KeywordCatalog.shortcuts.groupBy { it.property to it.value }.forEach { (declaration, shortcuts) ->
                val (name, value) = declaration
                val property = properties.getValue(name)
                val fullValue = value.replace("-", "")
                val text = "$name: $value;"
                val keys = shortcuts.map { it.abbreviation }.toSet() +
                    (prefixes.getValue(property) + name.replace("-", "")).map { it + fullValue }
                add(Entry(ExpansionCandidate(property, text, text.length), keys.toList(), true))
            }
        }
    }

    fun suggest(input: String): List<ExpansionCandidate> {
        val exact = ExpansionEngine.expand(input)
        if (exact.isNotEmpty()) return exact
        return fuzzy(input)
    }

    internal fun fuzzy(input: String): List<ExpansionCandidate> {
        if (input.length !in 3..MAX_INPUT_LENGTH) return emptyList()
        val match = syntax.matchEntire(input) ?: return emptyList()
        val (name, number, unit) = match.destructured
        val query = name.replace("-", "")
        if (query.length < 3 || (number.isEmpty() && unit.isNotEmpty())) return emptyList()
        // A recognized base with an invalid numeric value must never be "corrected" to another property.
        if (number.isNotEmpty() && ExpansionEngine.expand(name).isNotEmpty()) return emptyList()
        val best = ArrayList<Match>(LIMIT + 1)
        for (entry in index) {
            if (number.isNotEmpty() && entry.keyword) continue
            var bestScore = Int.MAX_VALUE
            for (key in entry.keys) bestScore = minOf(bestScore, score(query, key))
            if (bestScore == Int.MAX_VALUE) continue
            val candidate = if (number.isEmpty()) entry.candidate else
                ExpansionEngine.expandProperty(entry.candidate.property, number, unit) ?: continue
            val found = Match(candidate, bestScore)
            val at = best.indexOfFirst {
                bestScore < it.score || (bestScore == it.score && candidate.declaration < it.candidate.declaration)
            }.let { if (it < 0) best.size else it }
            if (at < LIMIT) {
                best.add(at, found)
                if (best.size > LIMIT) best.removeAt(LIMIT)
            }
        }
        val curated = best.map { it.candidate }
        if (number.isNotEmpty() || curated.size == LIMIT) return curated
        return (curated.asSequence() + ValueCompletionEngine.declarations(query))
            .distinctBy { it.declaration }.take(LIMIT).toList()
    }

    private fun score(query: String, key: String): Int {
        if (query == key) return 0
        if (query.first() != key.first()) return Int.MAX_VALUE
        if (key.startsWith(query)) return 10 + key.length - query.length
        if (oneEditApart(query, key)) return 100 + key.length
        // Ordered subsequence, with a bound on gaps to avoid unrelated matches.
        if (key.length < query.length || key.length > query.length * 2 + 3) return Int.MAX_VALUE
        var position = 0
        for (letter in key) if (position < query.length && query[position] == letter) position++
        return if (position == query.length) 200 + key.length - query.length else Int.MAX_VALUE
    }

    private fun oneEditApart(query: String, key: String): Boolean {
        if (kotlin.math.abs(query.length - key.length) > 1) return false
        var i = 0
        while (i < minOf(query.length, key.length) && query[i] == key[i]) i++
        if (i == minOf(query.length, key.length)) return true
        if (query.length == key.length) {
            if (query.regionMatches(i + 1, key, i + 1, query.length - i - 1)) return true
            return i + 1 < query.length && query[i] == key[i + 1] && query[i + 1] == key[i] &&
                query.regionMatches(i + 2, key, i + 2, query.length - i - 2)
        }
        return if (query.length > key.length) query.regionMatches(i + 1, key, i, key.length - i)
        else query.regionMatches(i, key, i + 1, query.length - i)
    }
}
