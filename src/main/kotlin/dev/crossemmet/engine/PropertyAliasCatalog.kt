package dev.crossemmet.engine

/** Common CSS aliases supplement property initials without replacing them. */
object PropertyAliasCatalog {
    val aliases: Map<String, String> = buildList {
        fun alias(abbreviation: String, property: String) { add(abbreviation to property) }
        fun group(entries: String) {
            entries.split(Regex("\\s+")).filter(String::isNotBlank).forEach {
                val (abbreviation, property) = it.split('=')
                alias(abbreviation, property)
            }
        }
        group("""
            bg=background bgc=background-color bgi=background-image bgp=background-position
            bgr=background-repeat bgsz=background-size
            bd=border bdc=border-color bds=border-style bdw=border-width bdrs=border-radius
            bdtlrs=border-top-left-radius bdtrrs=border-top-right-radius
            bdblrs=border-bottom-left-radius bdbrrs=border-bottom-right-radius
            ol=outline olc=outline-color ols=outline-style olw=outline-width olo=outline-offset
            bxsh=box-shadow bxsz=box-sizing
            miw=min-width maw=max-width mih=min-height mah=max-height pos=position
            isz=inline-size bsz=block-size miisz=min-inline-size maisz=max-inline-size
            mibsz=min-block-size mabsz=max-block-size
            fz=font-size lts=letter-spacing lis=list-style lisi=list-style-image
            lisp=list-style-position list=list-style-type
            fx=flex fxb=flex-basis fxd=flex-direction fxf=flex-flow fxg=flex-grow
            fxsh=flex-shrink fxw=flex-wrap
            op=opacity ord=order ovx=overflow-x ovy=overflow-y cur=cursor rsz=resize
        """)
        listOf("t" to "top", "r" to "right", "b" to "bottom", "l" to "left").forEach { (short, side) ->
            alias("bd$short", "border-$side")
            alias("bd${short}c", "border-$side-color")
            alias("bd${short}w", "border-$side-width")
            alias(if (short == "r") "bdrst" else "bd${short}s", "border-$side-style")
        }
    }.also { entries ->
        require(entries.map { it.first }.distinct().size == entries.size)
        require(entries.all { (alias, property) ->
            alias.matches(Regex("[a-z]+")) && PropertyCatalog.properties.any { it.name == property }
        })
    }.sortedBy { it.first }.toMap()
}
