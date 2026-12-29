package dev.felov.aiyou.domain.model

enum class ThemePalette(val id: String) {
    INDIGO("indigo"),
    BLUE("blue"),
    TEAL("teal"),
    GREEN("green"),
    ORANGE("orange"),
    ROSE("rose"),
    VIOLET("violet"),
    GRAPHITE("graphite"),
    ;

    companion object {
        val DEFAULT: ThemePalette = INDIGO

        fun fromId(id: String?): ThemePalette =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

