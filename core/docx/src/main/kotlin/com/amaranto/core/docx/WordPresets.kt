package com.amaranto.core.docx

/** Formas de la lista de Word que coinciden con una de Amaranto (nombre de Word y nombre de la forma). */
internal object WordPresets {
    val Extra: Map<String, String> = mapOf(
        "rightArrow" to "BLOCK_RIGHT",
        "leftArrow" to "BLOCK_LEFT",
        "upArrow" to "BLOCK_UP",
        "downArrow" to "BLOCK_DOWN",
        "leftRightArrow" to "BLOCK_LEFT_RIGHT",
        "upDownArrow" to "BLOCK_UP_DOWN",
        "chevron" to "CHEVRON",
        "homePlate" to "HOME_PLATE",
        "diamond" to "DIAMOND",
        "rtTriangle" to "RIGHT_TRIANGLE",
        "parallelogram" to "PARALLELOGRAM",
        "trapezoid" to "TRAPEZOID",
        "pentagon" to "PENTAGON",
        "hexagon" to "HEXAGON",
        "octagon" to "OCTAGON",
        "star5" to "STAR",
        "heart" to "HEART",
        "flowChartProcess" to "FLOW_PROCESS",
        "flowChartAlternateProcess" to "FLOW_ALT_PROCESS",
        "flowChartTerminator" to "FLOW_TERMINATOR",
        "flowChartDecision" to "FLOW_DECISION",
        "flowChartConnector" to "FLOW_CONNECTOR",
    )

    /** La forma de Amaranto para [preset]; las flechas reflejadas apuntan al lado contrario. */
    fun kind(preset: String, flipH: Boolean, flipV: Boolean): String {
        val mirrored = when {
            flipH && preset == "rightArrow" -> "leftArrow"
            flipH && preset == "leftArrow" -> "rightArrow"
            flipV && preset == "upArrow" -> "downArrow"
            flipV && preset == "downArrow" -> "upArrow"
            else -> preset
        }
        return Extra.getValue(mirrored)
    }
}
