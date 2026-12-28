package dev.crossemmet.engine

import kotlinx.serialization.json.*

enum class CssValueType { LENGTH, PERCENTAGE, TIME, ANGLE, NUMBER, INTEGER, FREQUENCY, RESOLUTION, FLEX }

data class CssProperty(
    val name: String,
    val keywords: Set<String>,
    val functions: Set<String>,
    val valueTypes: Set<CssValueType>,
    val longhands: Set<String>,
    val resetLonghands: Set<String>
)

interface CssVocabulary {
    fun property(name: String): CssProperty?
    fun properties(): Collection<CssProperty>
}

object WebRef : CssVocabulary {
    private val index by lazy {
        try {
            decode(javaClass.getResourceAsStream("/css-vocabulary.json")!!.bufferedReader().use { it.readText() })
        } catch (error: Exception) {
            System.getLogger(javaClass.name).log(System.Logger.Level.WARNING, "CSS vocabulary unavailable", error)
            emptyMap()
        }
    }

    internal fun decode(data: String): Map<String, CssProperty> {
        val root = Json.parseToJsonElement(data).jsonObject
        require(root.getValue("schemaVersion").jsonPrimitive.int == 1)
        return root.getValue("properties").jsonObject.mapValues { (name, entry) ->
            fun strings(key: String) = entry.jsonObject.getValue(key).jsonArray.mapTo(mutableSetOf()) { it.jsonPrimitive.content }
            CssProperty(name, strings("keywords"), strings("functions"),
                strings("types").mapTo(mutableSetOf()) { CssValueType.valueOf(it.uppercase()) },
                strings("longhands"), strings("resetLonghands"))
        }
    }

    override fun property(name: String) = index[name.lowercase()]
    override fun properties() = index.values
}

internal object CssUnitCatalog {
    val lengths = setOf("px", "rem", "em", "ex", "ch", "cap", "ic", "lh", "rlh", "vw", "vh", "vi", "vb", "vmin", "vmax", "svw", "svh", "svi", "svb", "svmin", "svmax", "lvw", "lvh", "lvi", "lvb", "lvmin", "lvmax", "dvw", "dvh", "dvi", "dvb", "dvmin", "dvmax", "cqw", "cqh", "cqi", "cqb", "cqmin", "cqmax", "cm", "mm", "q", "in", "pt", "pc")
    val times = setOf("s", "ms")
    val angles = setOf("deg", "rad", "grad", "turn")

    fun units(type: CssValueType) = when (type) {
        CssValueType.LENGTH -> lengths
        CssValueType.PERCENTAGE -> setOf("%")
        CssValueType.TIME -> times
        CssValueType.ANGLE -> angles
        else -> emptySet()
    }
}
