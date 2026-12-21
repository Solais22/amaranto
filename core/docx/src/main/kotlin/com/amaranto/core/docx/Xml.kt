package com.amaranto.core.docx

import java.io.ByteArrayInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/** El archivo no es un documento de Word que se pueda abrir. El mensaje es para la persona. */
class DocxException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Un elemento XML. [name] y los atributos usan siempre los prefijos habituales de Word ("w:p",
 * "r:embed"), sean cuales sean los del archivo.
 */
internal class XmlNode(val name: String, val attributes: Map<String, String>) {
    val children = ArrayList<XmlNode>(0)
    private var buffer: StringBuilder? = null
    val text: String get() = buffer?.toString().orEmpty()

    fun append(chars: CharArray, start: Int, length: Int) {
        (buffer ?: StringBuilder().also { buffer = it }).append(chars, start, length)
    }

    operator fun get(attribute: String): String? = attributes[attribute]

    fun child(name: String): XmlNode? = children.firstOrNull { it.name == name }

    fun all(name: String): List<XmlNode> = children.filter { it.name == name }

    /** El `w:val` del hijo [name], o null si no existe. */
    fun value(name: String): String? = child(name)?.get("w:val")

    /** El primer descendiente llamado [name]. */
    fun find(name: String): XmlNode? {
        for (child in children) {
            if (child.name == name) return child
            child.find(name)?.let { return it }
        }
        return null
    }
}

/**
 * Lee un XML a un árbol. Se rechazan las declaraciones `DOCTYPE` (Word nunca las usa y sirven
 * para ataques) y los árboles desmesurados.
 */
internal object Xml {

    private const val MaxDepth = 120
    private const val MaxNodes = 1_500_000

    private val Prefixes: Map<String, String> = buildMap {
        fun both(prefix: String, transitional: String, strict: String) {
            put("http://schemas.openxmlformats.org/$transitional", prefix)
            put("http://purl.oclc.org/ooxml/$strict", prefix)
        }
        both("w", "wordprocessingml/2006/main", "wordprocessingml/main")
        both("r", "officeDocument/2006/relationships", "officeDocument/relationships")
        both("a", "drawingml/2006/main", "drawingml/main")
        both("wp", "drawingml/2006/wordprocessingDrawing", "drawingml/wordprocessingDrawing")
        both("pic", "drawingml/2006/picture", "drawingml/picture")
        both("m", "officeDocument/2006/math", "officeDocument/math")
        put("http://schemas.openxmlformats.org/markup-compatibility/2006", "mc")
        put("http://schemas.microsoft.com/office/word/2010/wordml", "w14")
        put("http://schemas.microsoft.com/office/word/2012/wordml", "w15")
        put("http://schemas.microsoft.com/office/word/2010/wordprocessingShape", "wps")
        put("http://schemas.microsoft.com/office/word/2010/wordprocessingGroup", "wpg")
        put("urn:schemas-microsoft-com:vml", "v")
        put("http://purl.org/dc/elements/1.1/", "dc")
        // OpenDocument (.odt)
        for (name in listOf("office", "text", "table", "style", "meta")) {
            put("urn:oasis:names:tc:opendocument:xmlns:$name:1.0", name)
        }
        put("urn:oasis:names:tc:opendocument:xmlns:drawing:1.0", "draw")
        put("urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0", "fo")
        put("urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0", "svg")
        put("urn:oasis:names:tc:opendocument:xmlns:manifest:1.0", "manifest")
        put("http://www.w3.org/1999/xlink", "xlink")
    }

    fun parse(bytes: ByteArray): XmlNode = parse(ByteArrayInputStream(bytes))

    /**
     * Como [parse], pero el texto que va entre elementos se guarda en orden como hijos llamados
     * `#text`: lo que necesita un formato de texto mezclado con marcas, como los párrafos de OpenDocument.
     */
    fun parseMixed(bytes: ByteArray): XmlNode {
        val handler = TreeHandler(null, mixed = true)
        run(ByteArrayInputStream(bytes), handler)
        return handler.root ?: throw DocxException("El archivo está dañado: hay una parte vacía")
    }

    fun parse(input: InputStream): XmlNode {
        val handler = TreeHandler(null)
        run(input, handler)
        return handler.root ?: throw DocxException("El archivo está dañado: hay una parte vacía")
    }

    /**
     * Lee el cuerpo de un documento sin guardarlo entero: cada hijo directo de `w:body` (párrafo,
     * tabla…) se entrega a [onChild] en cuanto se cierra y se descarta después, así que en memoria
     * solo hay un bloque cada vez. Devuelve la raíz, que conserva lo que va fuera del cuerpo, como
     * `w:background`; [onChild] recibe esa raíz para consultarlo. Los límites de nodos y de
     * profundidad valen para cada bloque, no para el documento entero.
     */
    fun streamBody(input: InputStream, onChild: (root: XmlNode, child: XmlNode) -> Unit): XmlNode {
        val handler = TreeHandler(onChild)
        run(input, handler)
        val root = handler.root ?: throw DocxException("El archivo está dañado: hay una parte vacía")
        if (!handler.sawBody) throw DocxException("No es un documento de Word (.docx)")
        return root
    }

    private fun run(input: InputStream, handler: TreeHandler) {
        try {
            val factory = SAXParserFactory.newInstance()
            factory.isNamespaceAware = true
            factory.newSAXParser().parse(DoctypeGuard(input), handler)
        } catch (error: SAXException) {
            throw damaged(error)
        } catch (error: DocxException) {
            throw error
        } catch (error: IOException) {
            // Por ejemplo, una parte que declara una codificación que no existe.
            throw damaged(error)
        }
    }

    private fun damaged(cause: Exception) =
        DocxException("El archivo está dañado: una de sus partes no se puede leer", cause)

    /**
     * Vigila el flujo de bytes mientras se lee y rechaza el documento si aparece "<!DOCTYPE", también
     * en UTF-16, donde las letras van separadas por ceros. Así se comprueba entero sin cargarlo.
     */
    private class DoctypeGuard(input: InputStream) : FilterInputStream(input) {
        private var matched = 0

        private fun feed(byte: Int) {
            if (byte == 0) return
            val needle = Needle
            matched = when {
                byte == needle[matched].code -> matched + 1
                byte == needle[0].code -> 1
                else -> 0
            }
            if (matched == needle.length) throw DocxException("El archivo contiene XML no permitido")
        }

        override fun read(): Int = super.read().also { if (it >= 0) feed(it) }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val read = super.read(buffer, offset, length)
            for (index in offset until offset + maxOf(read, 0)) feed(buffer[index].toInt() and 0xFF)
            return read
        }

        private companion object {
            const val Needle = "<!DOCTYPE"
        }
    }

    private class TreeHandler(private val onChild: ((XmlNode, XmlNode) -> Unit)?, private val mixed: Boolean = false) : DefaultHandler() {
        var root: XmlNode? = null
        var sawBody = false
        private val open = ArrayList<XmlNode>()
        private var count = 0

        /** ¿Es [open] el camino `w:document` > `w:body`, o sea, el siguiente nodo es un bloque? */
        private fun atBodyChild(): Boolean =
            onChild != null && open.size == 2 && open[0].name == "w:document" && open[1].name == "w:body"

        override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            val streamed = atBodyChild()
            // Cada bloque del cuerpo empieza su propia cuenta: el documento puede ser enorme.
            if (streamed) count = 0
            if (open.size >= MaxDepth || ++count > MaxNodes) {
                throw DocxException("El documento es demasiado grande o complejo")
            }
            val values = HashMap<String, String>(attributes.length)
            for (index in 0 until attributes.length) {
                val space = attributes.getURI(index)
                values[qualified(space, attributes.getLocalName(index))] = attributes.getValue(index)
            }
            val node = XmlNode(qualified(uri, localName), values)
            val parent = open.lastOrNull()
            if (parent == null) root = node else if (!streamed) parent.children.add(node)
            if (parent != null && onChild != null && open.size == 1 && node.name == "w:body") sawBody = true
            open.add(node)
        }

        override fun endElement(uri: String, localName: String, qName: String) {
            val node = open.removeAt(open.lastIndex)
            if (atBodyChild()) onChild!!(open[0], node)
        }

        override fun characters(chars: CharArray, start: Int, length: Int) {
            val parent = open.lastOrNull() ?: return
            if (!mixed) {
                parent.append(chars, start, length)
                return
            }
            // Texto y elementos mezclados: cada tramo de texto es un hijo, para conservar el orden.
            val last = parent.children.lastOrNull()
            if (last != null && last.name == "#text") last.append(chars, start, length)
            else parent.children.add(XmlNode("#text", emptyMap()).also { it.append(chars, start, length) })
        }

        // Nada se descarga de fuera del archivo.
        override fun resolveEntity(publicId: String?, systemId: String?): InputSource =
            InputSource(ByteArrayInputStream(ByteArray(0)))

        private fun qualified(uri: String, localName: String): String {
            if (uri.isEmpty()) return localName
            // Los espacios desconocidos no deben confundirse con los de Word.
            return (Prefixes[uri] ?: "?") + ":" + localName
        }
    }
}
