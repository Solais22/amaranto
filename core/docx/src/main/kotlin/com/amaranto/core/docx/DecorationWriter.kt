package com.amaranto.core.docx

import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeOutline
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.TextReserve

/**
 * Escribe los adornos de página de un encabezado o pie (marcos, pestañas, bandas) como formas de
 * Word: un `wp:anchor` detrás del texto, colocado respecto de la hoja, con una silueta propia (`a:custGeom`)
 * o una forma de la lista de Word. Es lo contrario de lo que lee [BodyReader] en `groupShape`.
 */
internal object DecorationWriter {
    private const val WordShape = "http://schemas.microsoft.com/office/word/2010/wordprocessingShape"

    /** Los nombres de forma de Word de las formas que la aplicación dibuja ella misma. */
    private val Presets = mapOf("OVAL" to "ellipse", "ROUNDED" to "roundRect", "TRIANGLE" to "triangle", "FRAME" to "frame") +
        WordPresets.Extra.entries.associate { (word, kind) -> kind to word }

    /** Si [image] se sabe escribir: es una forma con silueta propia o de la lista, o una imagen con sus bytes. */
    private fun canWrite(image: Image, relation: (String) -> String?): Boolean {
        val spec = image.shape ?: return relation(image.mediaId) != null
        return spec.outline != null || spec.kind in Presets
    }

    /**
     * Un solo párrafo con todos los adornos que se saben escribir, cada uno anclado a la hoja. El párrafo mide
     * un veinteavo de punto para no empujar el texto del encabezado; [nextId] da el número de cada dibujo.
     */
    fun paragraph(xml: XmlWriter, shapes: List<Image>, relation: (String) -> String?, nextId: () -> Int) {
        val writable = shapes.filter { canWrite(it, relation) }
        if (writable.isEmpty()) return
        xml.element("w:p") {
            element("w:pPr") {
                element("w:spacing", "w:before" to 0, "w:after" to 0, "w:line" to 20, "w:lineRule" to "exact")
            }
            for (image in writable) write(this, image, nextId(), relation)
        }
    }

    /** Si una forma libre del cuerpo se sabe escribir. */
    fun canWriteBody(image: Image): Boolean {
        val spec = image.shape ?: return false
        return spec.outline != null || spec.kind in Presets
    }

    /**
     * Una forma libre del cuerpo (una raya, un fondo de hoja, un marco) dentro del párrafo abierto en [xml]: se mide
     * desde la columna y, según venga de la hoja o del párrafo, desde el borde de arriba o desde el párrafo.
     */
    fun body(xml: XmlWriter, image: Image, id: Int) {
        if (!canWriteBody(image)) return
        write(
            xml, image, id, { null }, horizontal = "column",
            vertical = if (image.fromPageTop) "page" else "paragraph", behind = image.wrap == com.amaranto.core.model.block.TextWrap.BEHIND,
        )
    }

    private fun write(
        xml: XmlWriter, image: Image, id: Int, relation: (String) -> String?,
        horizontal: String = "page", vertical: String = "page", behind: Boolean = true,
    ) {
        val spec = image.shape
        val width = image.width.toLong() * Ooxml.EmuPerTwip
        val height = image.height.toLong() * Ooxml.EmuPerTwip
        // Con un cuarto de vuelta la maquetación guarda el cuadro girado: se vuelve al cuadro sin girar.
        val turned = image.rotationDegrees == 90 || image.rotationDegrees == 270
        val shiftX = if (turned) (image.width - image.height) / 2 else 0
        val shiftY = if (turned) (image.height - image.width) / 2 else 0
        val left = (image.offsetX - shiftX).toLong() * Ooxml.EmuPerTwip
        val top = (image.offsetY - shiftY).toLong() * Ooxml.EmuPerTwip
        xml.element("w:r") {
            element("w:drawing") {
                    element(
                        "wp:anchor",
                        "distT" to 0, "distB" to 0, "distL" to 0, "distR" to 0,
                        "simplePos" to 0, "relativeHeight" to relativeHeight(id, image),
                        "behindDoc" to if (behind) 1 else 0, "locked" to 0, "layoutInCell" to 1, "allowOverlap" to 1,
                    ) {
                        element("wp:simplePos", "x" to 0, "y" to 0)
                        element("wp:positionH", "relativeFrom" to horizontal) { element("wp:posOffset") { text(left.toString()) } }
                        element("wp:positionV", "relativeFrom" to vertical) { element("wp:posOffset") { text(top.toString()) } }
                        element("wp:extent", "cx" to width, "cy" to height)
                        element(if (image.reserve == TextReserve.NONE) "wp:wrapNone" else "wp:wrapTopAndBottom")
                        element("wp:docPr", "id" to id, "name" to drawingName("Adorno $id", image), "descr" to image.altText)
                        element("wp:cNvGraphicFramePr")
                        element("a:graphic") {
                            if (spec == null) {
                                picture(this, image, id, relation(image.mediaId) ?: return@element, width, height)
                            } else {
                                element("a:graphicData", "uri" to WordShape) {
                                    element("wps:wsp") {
                                        element("wps:cNvSpPr")
                                        element("wps:spPr") { properties(this, image, spec, width, height) }
                                        // El rótulo de la forma va como su cuadro de texto, centrado.
                                        if (spec.label.isNotBlank()) {
                                            element("wps:txbx") {
                                                element("w:txbxContent") {
                                                    for ((number, line) in spec.label.split('\n').withIndex()) {
                                                        val size = spec.lineSizes.getOrNull(number) ?: spec.labelSize
                                                        element("w:p") {
                                                            element("w:pPr") { element("w:jc", "w:val" to if (spec.labelStart) "left" else "center") }
                                                            element("w:r") {
                                                                if (spec.labelColor != null || size != null) {
                                                                    element("w:rPr") {
                                                                        spec.labelColor?.let { element("w:color", "w:val" to Ooxml.hex(it)) }
                                                                        size?.let { element("w:sz", "w:val" to it) }
                                                                    }
                                                                }
                                                                element("w:t", "xml:space" to "preserve") { text(line) }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            element("wps:bodyPr", "anchor" to "ctr")
                                        } else {
                                            element("wps:bodyPr")
                                        }
                                    }
                                }
                            }
                        }
                    }
            }
        }
    }

    /** Una imagen (logotipo) con su relación en la parte del encabezado; el óvalo y el giro se conservan. */
    private fun picture(xml: XmlWriter, image: Image, id: Int, relation: String, width: Long, height: Long) {
        xml.element("a:graphicData", "uri" to PictureUri) {
            element("pic:pic") {
                element("pic:nvPicPr") {
                    element("pic:cNvPr", "id" to id, "name" to image.mediaId)
                    element("pic:cNvPicPr")
                }
                element("pic:blipFill") {
                    element("a:blip", "r:embed" to relation)
                    element("a:stretch") { element("a:fillRect") }
                }
                element("pic:spPr") {
                    val rotation = image.rotationDegrees * Ooxml.AngleUnit
                    element("a:xfrm", "rot" to rotation.takeIf { it != 0 }) {
                        element("a:off", "x" to 0, "y" to 0)
                        element("a:ext", "cx" to width, "cy" to height)
                    }
                    element("a:prstGeom", "prst" to if (image.oval) "ellipse" else "rect") { element("a:avLst") }
                }
            }
        }
    }

    private const val PictureUri = "http://schemas.openxmlformats.org/drawingml/2006/picture"

    private fun relativeHeight(id: Int, image: Image): Int = id + (image.layer + Image.MaxLayer) * 4

    private fun properties(xml: XmlWriter, image: Image, spec: ShapeSpec, width: Long, height: Long) {
        val rotation = image.rotationDegrees * Ooxml.AngleUnit
        xml.element("a:xfrm", "rot" to rotation.takeIf { it != 0 }) {
            element("a:off", "x" to 0, "y" to 0)
            element("a:ext", "cx" to width, "cy" to height)
        }
        val outline = spec.outline
        if (outline != null) {
            customGeometry(xml, outline, width, height)
        } else {
            val preset = Presets.getValue(spec.kind)
            xml.element("a:prstGeom", "prst" to preset) {
                element("a:avLst") {
                    // El grosor del marco son cienmilésimas del lado corto.
                    if (spec.kind == "FRAME" && spec.adjust != null) {
                        element("a:gd", "name" to "adj1", "fmla" to "val ${((spec.adjust ?: 0f) * FrameUnit).toInt()}")
                    }
                }
            }
        }
        val fill = spec.fill
        if (fill == null) {
            xml.element("a:noFill")
        } else {
            xml.element("a:solidFill") { element("a:srgbClr", "val" to Ooxml.hex(fill)) }
        }
        if (spec.strokeWidth == 0) {
            xml.element("a:ln") { element("a:noFill") }
        } else {
            xml.element("a:ln", "w" to spec.strokeWidth * StrokeEmu) {
                element("a:solidFill") { element("a:srgbClr", "val" to Ooxml.hex(spec.stroke)) }
            }
        }
    }

    /** La silueta (trazos cerrados con puntos entre 0 y 1) como un camino de 1000 × 1000 unidades. */
    private fun customGeometry(xml: XmlWriter, outline: String, width: Long, height: Long) {
        val paths = ShapeOutline.decode(outline, PathSize.toFloat(), PathSize.toFloat())
        xml.element("a:custGeom") {
            element("a:avLst")
            element("a:gdLst")
            element("a:ahLst")
            element("a:cxnLst")
            element("a:rect", "l" to 0, "t" to 0, "r" to "r", "b" to "b")
            element("a:pathLst") {
                element("a:path", "w" to PathSize, "h" to PathSize) {
                    for (path in paths) {
                        path.points.forEachIndexed { index, point ->
                            val name = if (index == 0) "a:moveTo" else "a:lnTo"
                            element(name) { element("a:pt", "x" to Math.round(point.x), "y" to Math.round(point.y)) }
                        }
                        element("a:close")
                    }
                }
            }
        }
    }

    private const val PathSize = 1000
    private const val FrameUnit = 100000f

    /** Un píxel de dibujo de contorno en EMU (un punto son 12700). */
    /** Lo que mide en EMU un píxel de diseño del contorno: 7,5 twips, como se dibuja en pantalla. */
    internal const val StrokeEmu = 4763
}
