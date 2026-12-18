package com.amaranto.core.engine

import com.amaranto.core.engine.insert.ImageMeasures
import com.amaranto.core.model.block.Crop
import com.amaranto.core.model.block.Image
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ImageMeasuresTest {
    private val image = Image("m", 2000, 1000)

    @Test
    fun `recortar quita esa medida y la guarda como fraccion`() {
        val shape = assertNotNull(ImageMeasures.trim(image, 500, 0, 0, 100))
        assertEquals(1500, shape.width)
        assertEquals(900, shape.height)
        assertEquals(0.25f, shape.crop.left, 0.001f)
        assertEquals(0.1f, shape.crop.bottom, 0.001f)
    }

    @Test
    fun `un segundo recorte suma al primero`() {
        val first = assertNotNull(ImageMeasures.trim(image, 500, 0, 0, 0))
        val cropped = image.copy(width = first.width, height = first.height, crop = first.crop)
        val second = assertNotNull(ImageMeasures.trim(cropped, 0, 0, 750, 0))
        assertEquals(0.25f, second.crop.left, 0.001f)
        assertEquals(0.375f, second.crop.right, 0.001f)
    }

    @Test
    fun `no se recorta mas de lo que hay ni con medidas negativas`() {
        assertNull(ImageMeasures.trim(image, 2000, 0, 0, 0))
        assertNull(ImageMeasures.trim(image, -1, 0, 0, 0))
    }

    @Test
    fun `la proporcion cuadrada deja el centro`() {
        val shape = assertNotNull(ImageMeasures.toAspect(image, 1, 1))
        assertEquals(1000, shape.width)
        assertEquals(1000, shape.height)
        assertEquals(shape.crop.left, shape.crop.right, 0.001f)
    }

    @Test
    fun `la proporcion tambien recorta por arriba y abajo`() {
        val shape = assertNotNull(ImageMeasures.toAspect(image, 4, 1))
        assertEquals(2000, shape.width)
        assertEquals(500, shape.height)
        assertTrue(shape.crop.top > 0f)
    }

    @Test
    fun `quitar el recorte devuelve la imagen entera`() {
        val first = assertNotNull(ImageMeasures.trim(image, 500, 0, 500, 0))
        val cropped = image.copy(width = first.width, height = first.height, crop = first.crop)
        val back = assertNotNull(ImageMeasures.uncrop(cropped))
        assertEquals(2000, back.width)
        assertEquals(Crop(), back.crop)
    }

    @Test
    fun `ajustar al ancho conserva la proporcion`() {
        val shape = assertNotNull(ImageMeasures.fitWidth(image, 1000))
        assertEquals(1000, shape.width)
        assertEquals(500, shape.height)
    }

    @Test
    fun `llenar un tamano recorta el centro y lo deja exacto`() {
        val shape = assertNotNull(ImageMeasures.fill(image, 850, 1275))
        assertEquals(850, shape.width)
        assertEquals(1275, shape.height)
        assertTrue(shape.crop.left > 0f && shape.crop.top == 0f)
    }

    @Test
    fun `recortar con fracciones deja solo esa parte`() {
        val shape = assertNotNull(ImageMeasures.cropTo(image, Crop(0.25f, 0.1f, 0.25f, 0.1f)))
        assertEquals(1000, shape.width)
        assertEquals(800, shape.height)
    }

    @Test
    fun `un tamano demasiado pequeno se rechaza`() {
        assertNull(ImageMeasures.resize(image, 10, 500))
        assertNotNull(ImageMeasures.resize(image, 567, 567))
    }
}
