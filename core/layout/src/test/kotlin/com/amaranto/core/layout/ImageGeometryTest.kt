package com.amaranto.core.layout

import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Image
import com.amaranto.core.model.block.ShapeSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImageGeometryTest {
    private val image = Image("m", width = 2000, height = 1000)
    private val bounds = LayoutRect(100f, 100f, 300f, 200f)

    @Test
    fun `sin recorte solo hay esquinas y con recorte, ocho puntos`() {
        assertEquals(4, ImageGeometry.points(bounds, cropAllowed = false).size)
        assertEquals(8, ImageGeometry.points(bounds, cropAllowed = true).size)
    }

    @Test
    fun `se elige el punto tocado y fuera de alcance no hay ninguno`() {
        assertEquals(ImageGrip.TOP_LEFT, ImageGeometry.gripAt(bounds, 104f, 103f, 10f, true))
        assertEquals(ImageGrip.RIGHT, ImageGeometry.gripAt(bounds, 298f, 152f, 10f, true))
        assertNull(ImageGeometry.gripAt(bounds, 200f, 150f, 10f, true))
        assertNull(ImageGeometry.gripAt(bounds, 298f, 152f, 10f, false))
    }

    @Test
    fun `una esquina escala sin deformar`() {
        val bigger = ImageGeometry.reshape(image, bounds, ImageGrip.BOTTOM_RIGHT, 100f, 50f, maxWidth = 1000f)
        assertEquals(3000, bigger.width)
        assertEquals(1500, bigger.height)
        // Desde la esquina opuesta, mover hacia fuera también agranda.
        val other = ImageGeometry.reshape(image, bounds, ImageGrip.TOP_LEFT, -100f, -50f, maxWidth = 1000f)
        assertEquals(3000, other.width)
    }

    @Test
    fun `no crece más que el ancho disponible ni baja del mínimo`() {
        val limited = ImageGeometry.reshape(image, bounds, ImageGrip.BOTTOM_RIGHT, 5000f, 0f, maxWidth = 300f)
        assertEquals(3000, limited.width)
        val tiny = ImageGeometry.reshape(image, bounds, ImageGrip.BOTTOM_RIGHT, -5000f, 0f, maxWidth = 300f)
        assertTrue(tiny.width in 1..400)
        assertEquals(tiny.width / 2, tiny.height)
    }

    @Test
    fun `un lado recorta y encoge el hueco para no estirar lo que queda`() {
        val cropped = ImageGeometry.reshape(image, bounds, ImageGrip.LEFT, 50f, 0f, maxWidth = 1000f, cropMode = true)
        assertEquals(0.25f, cropped.crop.left, 0.001f)
        assertEquals(1500, cropped.width)
        assertEquals(1000, cropped.height)
        // Arrastrar hacia fuera devuelve lo recortado, sin pasar de cero.
        val back = ImageGeometry.reshape(image.copy(width = 1500, crop = cropped.crop), LayoutRect(100f, 100f, 250f, 200f), ImageGrip.LEFT, -500f, 0f, maxWidth = 1000f, cropMode = true)
        assertEquals(0f, back.crop.left, 0.001f)
        assertEquals(2000, back.width)
    }

    @Test
    fun `el recorte nunca cubre toda la imagen`() {
        val cut = ImageGeometry.reshape(image, bounds, ImageGrip.RIGHT, -5000f, 0f, maxWidth = 1000f, cropMode = true)
        assertTrue(cut.crop.right <= 0.9f)
        val both = ImageGeometry.reshape(image.copy(crop = Crop(left = 0.5f)), bounds, ImageGrip.RIGHT, -5000f, 0f, maxWidth = 1000f, cropMode = true)
        assertTrue(both.crop.left + both.crop.right <= 0.9f + 0.0001f)
    }

    @Test
    fun `el hueco resultante deja quieto el punto opuesto`() {
        val bigger = ImageGeometry.reshape(image, bounds, ImageGrip.TOP_LEFT, -100f, -50f, maxWidth = 1000f)
        val box = ImageGeometry.resultingBounds(image, bounds, ImageGrip.TOP_LEFT, bigger)
        assertEquals(bounds.right, box.right, 0.01f)
        assertEquals(bounds.bottom, box.bottom, 0.01f)
        assertEquals(300f, box.width, 0.01f)
    }

    @Test
    fun `sin modo recorte el lado de una foto la estira sin recortar`() {
        val wider = ImageGeometry.reshape(image, bounds, ImageGrip.RIGHT, 50f, 0f, maxWidth = 1000f)
        assertTrue(wider.width > image.width)
        assertEquals(image.height, wider.height)
        assertEquals(image.crop, wider.crop)
        val shorter = ImageGeometry.reshape(image, bounds, ImageGrip.BOTTOM, 0f, -20f, maxWidth = 1000f)
        assertTrue(shorter.height < image.height)
        assertEquals(image.width, shorter.width)
        assertEquals(image.crop, shorter.crop)
    }

    @Test
    fun `la esquina de una foto cambia de forma continua con el dedo`() {
        // Sin saltos: un pequeño avance del dedo nunca cambia la escala de golpe.
        var previous = ImageGeometry.reshape(image, bounds, ImageGrip.BOTTOM_RIGHT, 0f, 0f, maxWidth = 1000f).width
        for (step in 1..60) {
            val width = ImageGeometry.reshape(image, bounds, ImageGrip.BOTTOM_RIGHT, step.toFloat(), step * 0.2f, maxWidth = 1000f).width
            assertTrue(width - previous in 0..40, "salto de ${width - previous} en el paso $step")
            previous = width
        }
    }

    @Test
    fun `la esquina de una figura se redimensiona libre en cada eje`() {
        val shape = image.copy(shape = ShapeSpec("RECTANGLE", 0xFF000000.toInt(), null))
        val wide = ImageGeometry.reshape(shape, bounds, ImageGrip.BOTTOM_RIGHT, 100f, 0f, maxWidth = 1000f)
        assertEquals(3000, wide.width)
        assertEquals(1000, wide.height)
        val tall = ImageGeometry.reshape(shape, bounds, ImageGrip.BOTTOM_RIGHT, 0f, 100f, maxWidth = 1000f)
        assertEquals(2000, tall.width)
        assertEquals(2000, tall.height)
        // Desde la esquina superior izquierda el punto opuesto se queda quieto.
        val moved = ImageGeometry.reshape(shape, bounds, ImageGrip.TOP_LEFT, -100f, -20f, maxWidth = 1000f)
        val box = ImageGeometry.resultingBounds(shape, bounds, ImageGrip.TOP_LEFT, moved)
        assertEquals(bounds.right, box.right, 0.01f)
        assertEquals(bounds.bottom, box.bottom, 0.01f)
        assertEquals(300f, box.width, 0.01f)
        assertEquals(120f, box.height, 0.01f)
    }

    @Test
    fun `una figura no baja del mínimo por ningún eje`() {
        val shape = image.copy(shape = ShapeSpec("OVAL", 0xFF000000.toInt(), null))
        val tiny = ImageGeometry.reshape(shape, bounds, ImageGrip.BOTTOM_RIGHT, -5000f, -5000f, maxWidth = 1000f)
        assertTrue(tiny.width >= 1 && tiny.height >= 1)
        val box = ImageGeometry.resultingBounds(shape, bounds, ImageGrip.BOTTOM_RIGHT, tiny)
        assertTrue(box.width >= 11.9f && box.height >= 11.9f)
    }
}
