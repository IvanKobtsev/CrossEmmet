package dev.crossemmet.engine

enum class NumericKind { LENGTH, NUMBER, INTEGER, TIME, ANGLE, NONE }

data class PropertyDefinition(val name: String, val kind: NumericKind) {
    val abbreviation: String = name.split('-').joinToString("") { it.first().toString() }
    val defaultUnit: String get() = when (kind) {
        NumericKind.LENGTH -> "px"
        NumericKind.TIME -> "ms"
        NumericKind.ANGLE -> "deg"
        else -> ""
    }
}

data class ExpansionCandidate(val property: PropertyDefinition, val declaration: String, val caretOffset: Int, val isCommonAlias: Boolean = false)

object ExpansionEngine {
    private val syntax = Regex("^([a-z]+)([+-]?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+))?([a-z%]*)$")
    private val lengths = setOf("px", "rem", "em", "ex", "ch", "cap", "ic", "lh", "rlh", "vw", "vh", "vi", "vb", "vmin", "vmax", "svw", "svh", "svi", "svb", "svmin", "svmax", "lvw", "lvh", "lvi", "lvb", "lvmin", "lvmax", "dvw", "dvh", "dvi", "dvb", "dvmin", "dvmax", "cqw", "cqh", "cqi", "cqb", "cqmin", "cqmax", "cm", "mm", "q", "in", "pt", "pc", "%")

    fun expand(input: String): List<ExpansionCandidate> {
        KeywordCatalog.byAbbreviation[input]?.let { shortcut ->
            val property = PropertyCatalog.properties.single { it.name == shortcut.property }
            val declaration = "${shortcut.property}: ${shortcut.value};"
            return listOf(ExpansionCandidate(property, declaration, declaration.length))
        }
        val match = syntax.matchEntire(input) ?: return emptyList()
        val (alias, number, rawUnit) = match.destructured
        if (number.isEmpty() && rawUnit.isNotEmpty()) return emptyList()
        val aliasTarget = PropertyAliasCatalog.aliases[alias]
        return PropertyCatalog.properties.filter { it.name == aliasTarget || it.abbreviation == alias }
            .sortedByDescending { it.name == aliasTarget }
            .mapNotNull { property ->
                expandProperty(property, number, rawUnit, property.name == aliasTarget)
            }
    }

    internal fun expandProperty(
        property: PropertyDefinition, number: String, rawUnit: String, isCommonAlias: Boolean = false
    ): ExpansionCandidate? {
        val unit = if (rawUnit == "p") "%" else rawUnit
        if (number.isNotEmpty() && !accepts(property.kind, number, unit)) return null
        val value = if (number.isEmpty()) "" else number + when {
            unit.isNotEmpty() -> unit
            number.toBigDecimal().signum() == 0 && property.kind == NumericKind.LENGTH -> ""
            else -> property.defaultUnit
        }
        val prefix = "${property.name}: "
        val declaration = "$prefix$value;"
        val caretOffset = if (value.isEmpty()) declaration.lastIndex else declaration.length
        return ExpansionCandidate(property, declaration, caretOffset, isCommonAlias)
    }

    private fun accepts(kind: NumericKind, number: String, unit: String): Boolean = when (kind) {
        NumericKind.LENGTH -> unit.isEmpty() || unit in lengths
        NumericKind.NUMBER -> unit.isEmpty()
        NumericKind.INTEGER -> unit.isEmpty() && number.toBigDecimal().stripTrailingZeros().scale() <= 0
        NumericKind.TIME -> unit.isEmpty() || unit in setOf("s", "ms")
        NumericKind.ANGLE -> unit.isEmpty() || unit in setOf("deg", "rad", "grad", "turn")
        NumericKind.NONE -> false
    }
}
