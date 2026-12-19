package com.amaranto.feature.editor.input

import android.view.KeyCharacterMap
import android.view.KeyEvent
import com.amaranto.core.engine.input.EditorKey
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.engine.input.KeyOutcome
import com.amaranto.core.engine.input.KeyStroke
import com.amaranto.core.engine.input.LineNavigator
import com.amaranto.core.engine.input.PlainClipboard
import com.amaranto.core.engine.input.press

private fun editorKey(keyCode: Int): EditorKey? = when (keyCode) {
    KeyEvent.KEYCODE_A -> EditorKey.A
    KeyEvent.KEYCODE_B -> EditorKey.B
    KeyEvent.KEYCODE_C -> EditorKey.C
    KeyEvent.KEYCODE_E -> EditorKey.E
    KeyEvent.KEYCODE_F -> EditorKey.F
    KeyEvent.KEYCODE_I -> EditorKey.I
    KeyEvent.KEYCODE_J -> EditorKey.J
    KeyEvent.KEYCODE_L -> EditorKey.L
    KeyEvent.KEYCODE_P -> EditorKey.P
    KeyEvent.KEYCODE_R -> EditorKey.R
    KeyEvent.KEYCODE_S -> EditorKey.S
    KeyEvent.KEYCODE_U -> EditorKey.U
    KeyEvent.KEYCODE_V -> EditorKey.V
    KeyEvent.KEYCODE_X -> EditorKey.X
    KeyEvent.KEYCODE_Y -> EditorKey.Y
    KeyEvent.KEYCODE_Z -> EditorKey.Z
    KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD -> EditorKey.PLUS
    KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> EditorKey.MINUS
    KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> EditorKey.ZERO
    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> EditorKey.ENTER
    KeyEvent.KEYCODE_TAB -> EditorKey.TAB
    KeyEvent.KEYCODE_DEL -> EditorKey.BACKSPACE
    KeyEvent.KEYCODE_FORWARD_DEL -> EditorKey.DELETE
    KeyEvent.KEYCODE_DPAD_LEFT -> EditorKey.LEFT
    KeyEvent.KEYCODE_DPAD_RIGHT -> EditorKey.RIGHT
    KeyEvent.KEYCODE_DPAD_UP -> EditorKey.UP
    KeyEvent.KEYCODE_DPAD_DOWN -> EditorKey.DOWN
    KeyEvent.KEYCODE_MOVE_HOME -> EditorKey.HOME
    KeyEvent.KEYCODE_MOVE_END -> EditorKey.END
    else -> null
}

/** Las letras, el más, el menos y el cero solo cuentan como atajo con Ctrl: sin él se escriben. */
private val EditorKey.isLetter: Boolean get() = name.length == 1 || this == EditorKey.PLUS || this == EditorKey.MINUS || this == EditorKey.ZERO

/** Traduce las pulsaciones de un teclado físico a acciones del editor. */
class HardwareKeys(
    private val session: EditorSession,
    private val clipboard: PlainClipboard,
    private val lines: LineNavigator,
) {
    /** Acento "muerto" pendiente de la siguiente letra (´ seguido de a produce á). */
    private var accent = 0

    /**
     * Atiende [event]. [KeyOutcome.IGNORED] indica que la tecla no es del editor y debe
     * seguir su camino.
     */
    fun handle(event: KeyEvent): KeyOutcome {
        val key = editorKey(event.keyCode)
        // La tecla Cmd de un teclado de Mac cuenta como Ctrl.
        val control = event.isCtrlPressed || event.isMetaPressed
        val shortcut = key != null && (control || !key.isLetter)
        if (event.action != KeyEvent.ACTION_DOWN) {
            // Al soltar se consume lo mismo que se atendió al pulsar.
            return if (shortcut || event.unicodeChar != 0) KeyOutcome.HANDLED else KeyOutcome.IGNORED
        }
        if (key != null && shortcut) {
            accent = 0
            return session.press(KeyStroke(key, control, event.isShiftPressed), clipboard, lines)
        }
        if (control) return KeyOutcome.IGNORED
        var character = event.unicodeChar
        if (character == 0) return KeyOutcome.IGNORED
        if (character and KeyCharacterMap.COMBINING_ACCENT != 0) {
            accent = character and KeyCharacterMap.COMBINING_ACCENT_MASK
            return KeyOutcome.HANDLED
        }
        if (accent != 0) {
            val combined = KeyCharacterMap.getDeadChar(accent, character)
            if (combined != 0) {
                character = combined
            } else {
                session.type(String(Character.toChars(accent)))
            }
            accent = 0
        }
        session.type(String(Character.toChars(character)))
        return KeyOutcome.HANDLED
    }
}
