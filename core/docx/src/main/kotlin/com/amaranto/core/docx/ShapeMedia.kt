package com.amaranto.core.docx

import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Block
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeSpec
import com.amaranto.core.model.block.Table
import com.amaranto.core.model.block.TableCell
import com.amaranto.core.model.block.TableRow

/** Un documento y las imágenes que usa, listos para escribirse en un .docx. */
class DocumentWithMedia(val document: Document, val media: Map<String, ByteArray>)

/**
 * Las figuras se guardan en el documento con una imagen de tamaño fijo, pero en pantalla se dibujan
 * a su tamaño real. Para Word se vuelve a dibujar cada figura con las proporciones que tiene ahora,
 * así no sale estirada ni con el contorno deformado.
 */
object ShapeMedia {

    /**
     * Devuelve el documento con cada figura apuntando a una imagen dibujada a su tamaño actual.
     * [render] dibuja la figura [ShapeSpec] para una caja de ancho × alto (en twips) y devuelve el PNG,
     * o null si no puede; en ese caso la figura conserva su imagen original.
     */
    fun resolve(
        document: Document,
        media: Map<String, ByteArray>,
        render: (ShapeSpec, Int, Int) -> ByteArray?,
    ): DocumentWithMedia {
        val result = LinkedHashMap(media)
        // Una misma figura copiada con tamaños distintos necesita una imagen por tamaño.
        val made = HashMap<String, String>()
        var changed = false

        fun image(image: Image): Image {
            val spec = image.shape ?: return image
            val key = "${image.mediaId}|${image.width}x${image.height}|$spec"
            val id = made[key] ?: run {
                val bytes = render(spec, image.width, image.height) ?: return image
                val name = "figura-${made.size + 1}"
                result[name] = bytes
                made[key] = name
                name
            }
            changed = true
            return image.copy(mediaId = id)
        }

        fun blocks(list: List<Block>): List<Block> = list.map { block ->
            when (block) {
                is Image -> image(block)
                is Table -> block.copy(
                    rows = block.rows.map { row ->
                        TableRow(row.cells.map { cell -> cell.copy(blocks = blocks(cell.blocks)) }, row.isHeader, row.minHeight)
                    },
                )
                else -> block
            }
        }

        val sections = document.sections.map { section -> section.copy(blocks = blocks(section.blocks)) }
        return if (changed) DocumentWithMedia(document.copy(sections = sections), result) else DocumentWithMedia(document, media)
    }
}
