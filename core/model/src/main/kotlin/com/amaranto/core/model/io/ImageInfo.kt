package com.amaranto.core.model.io

/** Tipo y tamaño en píxeles de una imagen, leídos de su cabecera sin decodificarla. */
class ImageInfo(val mime: String, val width: Int, val height: Int) {
    companion object {
        /** Reconoce PNG, JPEG y GIF; devuelve null si [bytes] no es uno de ellos o está truncado. */
        fun of(bytes: ByteArray): ImageInfo? = png(bytes) ?: gif(bytes) ?: jpeg(bytes)

        private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
        private fun be16(b: ByteArray, i: Int) = (u8(b, i) shl 8) or u8(b, i + 1)
        private fun be32(b: ByteArray, i: Int) = (be16(b, i) shl 16) or be16(b, i + 2)
        private fun le16(b: ByteArray, i: Int) = u8(b, i) or (u8(b, i + 1) shl 8)

        private fun png(b: ByteArray): ImageInfo? {
            val signature = intArrayOf(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            if (b.size < 24 || signature.indices.any { u8(b, it) != signature[it] }) return null
            return sized("image/png", be32(b, 16), be32(b, 20))
        }

        private fun gif(b: ByteArray): ImageInfo? {
            if (b.size < 10 || String(b, 0, 3, Charsets.ISO_8859_1) != "GIF") return null
            return sized("image/gif", le16(b, 6), le16(b, 8))
        }

        private fun jpeg(b: ByteArray): ImageInfo? {
            if (b.size < 4 || u8(b, 0) != 0xFF || u8(b, 1) != 0xD8) return null
            var i = 2
            while (i + 9 < b.size) {
                if (u8(b, i) != 0xFF) {
                    i++
                    continue
                }
                val marker = u8(b, i + 1)
                if (marker == 0xFF) {
                    i++
                    continue
                }
                // SOF0..SOF15, salvo DHT (C4), JPG (C8) y DAC (CC): traen el tamaño.
                if (marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC) {
                    return sized("image/jpeg", be16(b, i + 7), be16(b, i + 5))
                }
                i += if (marker in 0xD0..0xD9 || marker == 0x01) 2 else 2 + be16(b, i + 2)
            }
            return null
        }

        private fun sized(mime: String, width: Int, height: Int): ImageInfo? =
            if (width in 1..MaxSide && height in 1..MaxSide) ImageInfo(mime, width, height) else null

        private const val MaxSide = 30000
    }
}
