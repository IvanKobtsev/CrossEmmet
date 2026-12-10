package dev.crossemmet.engine

import java.io.File

fun main(args: Array<String>) {
    val output = File(args.single())
    output.parentFile.mkdirs()
    output.writeText(buildString {
        appendLine("# CrossEmmet abbreviation catalog")
        appendLine("\nGenerated from catalog version ${PropertyCatalog.VERSION}. Repeated abbreviations produce a chooser.\n")
        appendLine("## Property/value shortcuts\n")
        appendLine("Exact keyword shortcuts take precedence over property aliases and initials. Numeric suffixes still use the property catalog.\n")
        appendLine("Sizing suffixes: `f`/`fc` = fit-content, `mic` = min-content, `mac` = max-content. Other curated suffixes include `nm` = normal, `nw` = nowrap, `tk` = thick, `bt` = both, `bl` = baseline, `sm` = smaller, and `lg` = larger. Keyword first letters are also offered where unambiguous. Existing shortcuts retain their meanings; new combinations that collide with bare properties or different declarations are omitted.\n")
        appendLine("| Shortcut | Declaration |")
        appendLine("| --- | --- |")
        KeywordCatalog.shortcuts.forEach { appendLine("| `${it.abbreviation}` | `${it.property}: ${it.value};` |") }
        appendLine("\n## Common property aliases\n")
        appendLine("Aliases supplement property initials. Alias targets appear first when an abbreviation also matches initials. Numeric suffixes use the target property's numeric category and default unit.\n")
        appendLine("| Alias | Property |")
        appendLine("| --- | --- |")
        PropertyAliasCatalog.aliases.forEach { (alias, property) -> appendLine("| `$alias` | `$property` |") }
        appendLine("\n## Property initials\n")
        appendLine("| Abbreviation | Property | Numeric category | Default unit |")
        appendLine("| --- | --- | --- | --- |")
        PropertyCatalog.properties.forEach {
            appendLine("| `${it.abbreviation}` | `${it.name}` | ${it.kind.name.lowercase()} | ${it.defaultUnit.ifEmpty { "—" }} |")
        }
    })
}
