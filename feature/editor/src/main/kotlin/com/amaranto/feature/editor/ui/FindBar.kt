package com.amaranto.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.amaranto.core.designsystem.components.GlassIconButton
import com.amaranto.core.designsystem.components.GlassTextField
import com.amaranto.core.designsystem.icons.AmarantoIcons
import com.amaranto.core.designsystem.theme.LocalGlassPalette
import com.amaranto.core.designsystem.tokens.GlassTokens
import com.amaranto.core.designsystem.tokens.contentMaxWidth
import com.amaranto.core.engine.command.CommandArgs
import com.amaranto.core.engine.input.EditorSession
import com.amaranto.core.model.search.SearchOptions
import com.amaranto.core.model.search.TextSearch
import com.amaranto.feature.editor.ui.ribbon.RibbonPill

/** Selecciona la siguiente coincidencia y dice cuál es de cuántas. */
private fun findNext(session: EditorSession, query: String, options: SearchOptions): String? {
    val pattern = TextSearch.compile(query, options) ?: return null
    val matches = TextSearch.find(session.state.document, pattern)
    if (matches.isEmpty()) return "Sin resultados"
    session.execute("edicion.buscarSiguiente", CommandArgs.Find(query, options = options))
    val selected = session.state.selection.range
    val number = matches.indexOfFirst { it.range == selected } + 1
    return "$number de ${matches.size}"
}

/**
 * Reemplaza la coincidencia seleccionada y pasa a la siguiente (si no hay ninguna
 * seleccionada, la busca). Con [all] las reemplaza todas.
 */
private fun replace(
    session: EditorSession,
    query: String,
    replacement: String,
    all: Boolean,
    options: SearchOptions,
): String? {
    val pattern = TextSearch.compile(query, options) ?: return null
    val matches = TextSearch.find(session.state.document, pattern)
    if (matches.isEmpty()) return "Sin resultados"
    val args = CommandArgs.Find(query, replacement, options)
    if (all) {
        session.execute("edicion.reemplazarTodo", args)
        return if (matches.size == 1) "1 cambiado" else "${matches.size} cambiados"
    }
    val replaces = matches.any { it.range == session.state.selection.range }
    session.execute("edicion.reemplazar", args)
    if (!replaces) return "Encontrado"
    val left = TextSearch.find(session.state.document, pattern).size
    return if (left == 0) "No quedan más" else "Cambiado"
}

/** Campo de búsqueda bajo la barra superior, con el de reemplazo si se pide. */
@Composable
fun FindBar(state: EditorUiState, session: EditorSession, onClose: () -> Unit) {
    val palette = LocalGlassPalette.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.findRequest) { focus.requestFocus() }

    val options = { SearchOptions(ignoreCase = !state.findMatchCase, wholeWord = state.findWholeWord) }

    val search = {
        val query = state.findField.text.toString()
        state.findResult = findNext(session, query, options())?.let { FindResult(query, it) }
    }
    // El resultado solo vale mientras no cambie lo escrito.
    val status = state.findResult?.takeIf { it.query == state.findField.text.toString() }?.message
    val count: (@Composable () -> Unit)? = if (status == null) {
        null
    } else {
        {
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                color = palette.contentSecondary,
                maxLines = 1,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }

    val swap = { all: Boolean ->
        val query = state.findField.text.toString()
        val replacement = state.replaceField.text.toString()
        state.findResult = replace(session, query, replacement, all, options())?.let { FindResult(query, it) }
    }

    Column(
        modifier = Modifier
            .widthIn(max = contentMaxWidth())
            .fillMaxWidth()
            .padding(horizontal = GlassTokens.Space.S)
            .padding(bottom = GlassTokens.Space.S),
        verticalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassTextField(
                state = state.findField,
                placeholder = "Buscar en el documento",
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus),
                imeAction = ImeAction.Search,
                onImeAction = search,
                leading = {
                    Icon(
                        AmarantoIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(GlassTokens.Size.IconSmall),
                        tint = palette.contentSecondary,
                    )
                },
                trailing = count,
            )
            GlassIconButton(
                AmarantoIcons.ChevronDown,
                "Buscar siguiente",
                onClick = search,
                size = GlassTokens.Size.RoundButtonSmall,
            )
            GlassIconButton(
                AmarantoIcons.Close,
                "Cerrar búsqueda",
                onClick = onClose,
                size = GlassTokens.Size.RoundButtonSmall,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
            // Cambiar una opción deja sin valor la cuenta que se estaba enseñando.
            RibbonPill(
                "Mayúsculas",
                onClick = {
                    state.findMatchCase = !state.findMatchCase
                    state.findResult = null
                },
                selected = state.findMatchCase,
                description = "Distinguir mayúsculas y minúsculas",
            )
            RibbonPill(
                "Palabra completa",
                onClick = {
                    state.findWholeWord = !state.findWholeWord
                    state.findResult = null
                },
                selected = state.findWholeWord,
            )
        }
        if (state.replaceVisible) {
            GlassTextField(
                state = state.replaceField,
                placeholder = "Reemplazar por",
                imeAction = ImeAction.Done,
                onImeAction = { swap(false) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(GlassTokens.Space.Xs)) {
                RibbonPill("Reemplazar", onClick = { swap(false) })
                RibbonPill("Reemplazar todo", onClick = { swap(true) })
            }
        } else {
            RibbonPill("Reemplazar…", onClick = { state.replaceVisible = true })
        }
    }
}
