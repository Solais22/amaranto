package com.amaranto.core.docx

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.TextReserve

/** El grupo de un objeto y si aparta el texto viajan en el nombre del dibujo, que Word conserva. */
internal fun drawingName(base: String, image: Image): String {
    val group = if (image.group == 0) "" else " grupo:${image.group}"
    val reserve = when (image.reserve) {
        TextReserve.NONE -> ""
        TextReserve.BAND -> " aparta:banda"
        TextReserve.LINE -> " aparta:linea"
    }
    return base + group + reserve
}
