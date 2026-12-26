package com.amaranto.core.engine.input

import com.amaranto.core.engine.Editor
import com.amaranto.core.engine.EditorState
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.insert.reanchored
import com.amaranto.core.engine.table.tableReanchored
import com.amaranto.core.model.Document
import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.position.DocPosition
import com.amaranto.core.model.position.DocRange
import com.amaranto.core.model.position.Selection
import com.amaranto.core.model.style.Alignment
import com.amaranto.core.model.text.Graphemes

/** Tramo en offsets UTF-16 del texto completo. */
data class OffsetRange(val start: Int, val end: Int)

/** Portapapeles del sistema, del que el motor solo necesita el texto plano. */
interface PlainClipboard {
    fun read(): String?

    fun write(text: String)
}

/**
 * Qué cambió. [cancelledComposing] indica que algo ajeno al teclado interrumpió la palabra que
 * estaba componiendo y hay que avisarle para que empiece de nuevo.
 */
data class SessionChange(val textChanged: Boolean, val fromKeyboard: Boolean, val cancelledComposing: Boolean)

/**
 * Un documento abierto en el editor: reúne al motor de comandos con lo que necesitan el
 * teclado en pantalla, el teclado físico y los gestos. No es seguro entre hilos.
 */
class EditorSession(val editor: Editor) {

    private val listeners = ArrayList<(SessionChange) -> Unit>()
    private var cachedIndex: TextIndex? = null
    private var copiedText: String? = null

    /** Columna que se intenta conservar al subir y bajar con las flechas. */
    internal var goalX: Float? = null

    /** Si se activa, al escribir un carácter suelto se aplican las sustituciones de [SmartTyping]. */
    var smartTyping: Boolean = false

    /** Si se activa, al terminar una palabra se aplica la [AutoCorrect] (erratas, mayúsculas). */
    var autoCorrect: Boolean = false

    /** Idioma de las reglas de [AutoCorrect]. */
    var autoCorrectLanguage: AutoCorrectLanguage = AutoCorrectLanguage.SPANISH

    /**
     * El documento tal como quedaría al volver a anclar la imagen seleccionada en [dest] con
     * [align], sin tocar nada: sirve para enseñar el texto acomodándose mientras se arrastra.
     */
    fun previewReanchor(dest: Int, align: Alignment): Document? =
        editor.state.reanchored(dest, align)?.document

    /** Cómo quedaría el documento con la tabla actual llevada a [dest], sin tocar el real. */
    fun previewTableReanchor(dest: Int, align: Alignment): Document? =
        editor.state.tableReanchored(dest, align)?.document

    /** Palabra que el teclado aún está componiendo; se dibuja subrayada. */
    var composing: OffsetRange? = null
        private set

    val state: EditorState get() = editor.state

    val index: TextIndex
        get() = cachedIndex?.takeIf { it.document === state.document }
            ?: TextIndex(state.document).also { cachedIndex = it }

    val composingRange: DocRange?
        get() = composing?.let {
            val text = index
            DocRange(text.positionOf(it.start), text.positionOf(it.end))
        }

    fun addListener(listener: (SessionChange) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (SessionChange) -> Unit) {
        listeners.remove(listener)
    }

    private fun <T> change(fromKeyboard: Boolean, action: () -> T): T {
        val before = state
        val composingBefore = composing
        val result = action()
        if (state !== before || composing != composingBefore) {
            val notice = SessionChange(
                textChanged = state.document !== before.document,
                fromKeyboard = fromKeyboard,
                cancelledComposing = !fromKeyboard && composingBefore != null,
            )
            listeners.toList().forEach { it(notice) }
        }
        return result
    }

    /** Una acción que no viene del teclado en pantalla: botón, gesto o tecla física. */
    internal fun <T> external(keepColumn: Boolean = false, action: () -> T): T = change(false) {
        composing = null
        if (!keepColumn) goalX = null
        action()
    }

    private fun keyboard(action: () -> Unit) = change(true) {
        goalX = null
        action()
    }

    // --- Lo que el teclado puede leer ---

    val selectionStart: Int get() = index.offsetOf(state.selection.start)

    val selectionEnd: Int get() = index.offsetOf(state.selection.end)

    fun textBefore(count: Int): String {
        val start = selectionStart
        return index.text(start - minOf(maxOf(count, 0), start), start)
    }

    fun textAfter(count: Int): String {
        val end = selectionEnd
        return index.text(end, end + minOf(maxOf(count, 0), index.length - end))
    }

    fun selectedText(): String? =
        if (state.selection.isCollapsed) null else index.text(selectionStart, selectionEnd)

    // --- Lo que el teclado en pantalla puede escribir ---

    /** Texto definitivo. [newCursorPosition] sigue la convención de `InputConnection`. */
    fun commitText(text: String, newCursorPosition: Int = 1) = keyboard {
        var target = composingRange ?: state.selection.range
        var written = text
        if (smartTyping && composing == null && state.selection.isCollapsed) {
            SmartTyping.replacement(textBefore(SmartTyping.Context), text)?.let { change ->
                val caret = selectionStart
                target = DocRange(index.positionOf(caret - change.erase), index.positionOf(caret))
                written = change.insert
            }
        }
        if (autoCorrect && written == text) {
            val pending = composing
            if (pending == null && state.selection.isCollapsed) {
                AutoCorrect.replacement(textBefore(AutoCorrect.Context), text, autoCorrectLanguage)?.let { change ->
                    val caret = selectionStart
                    target = DocRange(index.positionOf(caret - change.erase), index.positionOf(caret))
                    written = change.insert
                }
            } else if (pending != null) {
                // El teclado entrega la palabra que compone junto con su espacio: se corrige el texto.
                val first = maxOf(0, pending.start - AutoCorrect.Context)
                AutoCorrect.correctedText(index.text(first, pending.start), text, autoCorrectLanguage)
                    ?.let { written = it }
            }
        }
        composing = null
        if (written == "\n") {
            selectInternal(Selection.of(target))
            editor.execute("edicion.nuevoParrafo")
        } else {
            replace(target, written)
        }
        placeCursor(written.length, newCursorPosition)
    }

    /** Texto provisional que el teclado seguirá cambiando. */
    fun setComposingText(text: String, newCursorPosition: Int = 1) = keyboard {
        val target = composingRange ?: state.selection.range
        replace(target, text)
        val end = selectionEnd
        composing = if (text.isEmpty()) null else OffsetRange(maxOf(0, end - text.length), end)
        placeCursor(text.length, newCursorPosition)
    }

    fun setComposingRegion(start: Int, end: Int) = keyboard {
        val from = minOf(start, end).coerceIn(0, index.length)
        val to = maxOf(start, end).coerceIn(0, index.length)
        composing = if (from == to) null else OffsetRange(from, to)
    }

    fun finishComposing() = keyboard { composing = null }

    /** Borra alrededor de la selección, en unidades UTF-16, sin borrar la selección. */
    fun deleteSurrounding(before: Int, after: Int) = keyboard {
        if (after > 0) {
            val end = selectionEnd
            remove(end, end + minOf(after, index.length - end))
        }
        if (before > 0) {
            val start = selectionStart
            val from = start - minOf(before, start)
            if (state.selection.isCollapsed && isBackspace(from, before)) {
                val length = index.length
                editor.execute("edicion.borrarAtras")
                composing = composing?.let { adjust(it, selectionStart, selectionStart + length - index.length) }
            } else {
                remove(from, start)
            }
        }
    }

    /** Como [deleteSurrounding], pero contando puntos de código. */
    fun deleteSurroundingCodePoints(before: Int, after: Int) {
        val left = textBefore(before * 2)
        val right = textAfter(after * 2)
        val leftCount = minOf(before, left.codePointCount(0, left.length))
        val rightCount = minOf(after, right.codePointCount(0, right.length))
        val leftUnits = left.length - left.offsetByCodePoints(left.length, -leftCount)
        deleteSurrounding(leftUnits, right.offsetByCodePoints(0, rightCount))
    }

    fun setSelection(start: Int, end: Int) = keyboard { selectOffsets(start, end) }

    fun performNewLine() = keyboard {
        composing = null
        editor.execute("edicion.nuevoParrafo")
    }

    /** El borrado equivale a pulsar Retroceso, que sabe salir de listas y entrar en tablas. */
    private fun isBackspace(from: Int, count: Int): Boolean {
        if (count == 1) return true
        val cursor = state.selection.start
        val paragraph = state.document.paragraphAt(cursor) ?: return false
        if (cursor.offset == 0) return false
        val boundary = Graphemes.previousBoundary(paragraph.text, cursor.offset)
        return index.offsetOf(cursor.copy(offset = boundary)) == from
    }

    private fun remove(from: Int, to: Int) {
        if (to <= from) return
        val text = index
        val start = text.positionOf(from)
        val end = text.positionOf(to)
        val selectedFrom = selectionStart
        val selectedTo = selectionEnd
        val anchorFirst = state.selection.anchor <= state.selection.focus
        val length = text.length
        if (start.inSameContainer(end)) {
            replace(DocRange(start, end), "")
        } else {
            editor.execute("edicion.borrarAtras")
            return
        }
        val removed = length - index.length
        composing = composing?.let { adjust(it, from, from + removed) }
        // La selección no se borra: solo se recorre si lo borrado estaba antes.
        val shift = if (to <= selectedFrom) removed else 0
        val first = selectedFrom - shift
        val last = selectedTo - shift
        if (anchorFirst) selectOffsets(first, last) else selectOffsets(last, first)
    }

    /** Mueve un tramo tras borrar [from, to). */
    private fun adjust(range: OffsetRange, from: Int, to: Int): OffsetRange? {
        val removed = maxOf(0, to - from)
        fun move(offset: Int) = when {
            offset <= from -> offset
            offset >= to -> offset - removed
            else -> from
        }
        val result = OffsetRange(move(range.start), move(range.end))
        return result.takeIf { it.start < it.end }
    }

    private fun replace(range: DocRange, text: String) {
        editor.execute("edicion.sustituirTexto", CommandArgs.Replace(range, text))
    }

    private fun placeCursor(length: Int, newCursorPosition: Int) {
        if (newCursorPosition == 1) return
        val end = selectionEnd
        val target = if (newCursorPosition > 0) end + newCursorPosition - 1 else end - length + newCursorPosition
        selectOffsets(target, target)
    }

    private fun selectOffsets(anchor: Int, focus: Int) {
        val text = index
        val current = state.selection
        // Si no cambia, se conserva la posición exacta (antes de una tabla, por ejemplo).
        if (text.offsetOf(current.anchor) == anchor && text.offsetOf(current.focus) == focus) return
        selectInternal(Selection(text.positionOf(anchor), text.positionOf(focus)))
    }

    internal fun selectInternal(selection: Selection) {
        editor.execute("seleccion.fijar", CommandArgs.Select(selection))
    }

    // --- Acciones de la interfaz ---

    fun open(document: Document) = external { editor.open(document) }

    fun execute(id: String, args: CommandArgs = CommandArgs.None): Boolean = external { editor.execute(id, args) }

    /** Las posiciones pueden venir de una paginación un paso atrasada: se ajustan al documento. */
    fun select(selection: Selection) = external {
        val document = state.document
        selectInternal(Selection(document.clamp(selection.anchor), document.clamp(selection.focus)))
    }

    /** Texto de un teclado físico. */
    fun type(text: String) = external { replace(state.selection.range, text) }

    /** Uno, dos o tres toques: cursor, palabra o párrafo. */
    fun tap(position: DocPosition, count: Int) = external {
        val target = state.document.clamp(position)
        selectInternal(Selection(target))
        if (count < 2) return@external
        if (state.document.paragraphAt(target) == null) {
            selectInternal(Selection(target.copy(offset = 0), target.copy(offset = 1)))
        } else {
            editor.execute(if (count == 2) "seleccion.palabra" else "seleccion.parrafo")
        }
    }

    fun copy(clipboard: PlainClipboard): Boolean = external {
        if (state.selection.isCollapsed) return@external false
        val text = index.text(selectionStart, selectionEnd).replace(TextIndex.Placeholder, "")
        editor.execute("edicion.copiar")
        copiedText = text
        clipboard.write(text)
        true
    }

    fun cut(clipboard: PlainClipboard): Boolean {
        if (!copy(clipboard)) return false
        return execute("edicion.cortar")
    }

    /** Pega con formato lo copiado aquí; lo que venga de otra app, como texto sin formato. */
    /** Pega sin formato: el texto toma el aspecto del sitio donde cae. */
    fun pastePlain(clipboard: PlainClipboard) {
        val text = clipboard.read() ?: return
        if (text.isNotEmpty()) execute("edicion.pegar", CommandArgs.Text(text))
    }

    fun paste(clipboard: PlainClipboard): Boolean {
        val text = clipboard.read()
        return if (text == null || text == copiedText) {
            execute("edicion.pegar")
        } else {
            execute("edicion.pegar", CommandArgs.Text(text))
        }
    }

    /** Indica si el párrafo del cursor pertenece a una lista. */
    internal fun isInList(paragraph: Paragraph): Boolean {
        val properties = state.document.styles
            .resolveParagraphProperties(paragraph.properties, paragraph.styleId)
        return properties.numbering?.let { it.numId != 0 } == true
    }
}
