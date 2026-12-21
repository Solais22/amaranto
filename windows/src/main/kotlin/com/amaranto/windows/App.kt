package com.amaranto.windows

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amaranto.core.engine.command.CommandArgs
import kotlinx.coroutines.delay

private val Magenta = Color(0xFF8A1548)
private val Vidrio = Color(0x26FFFFFF)

/** Lo que la ventana hace con archivos y portapapeles. */
class Acciones(
    val nuevo: () -> Unit = {},
    val abrir: () -> Unit = {},
    val guardar: () -> Unit = {},
    val guardarComo: () -> Unit = {},
)

/** Barra superior, hojas a la izquierda, panel de formato a la derecha y barra de estado. */
@Composable
fun App(sesion: Sesion, zoom: Float, cambiarZoom: (Float) -> Unit, foco: FocusRequester, acciones: Acciones) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Magenta)) {
        Column(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(0xFFB83270), Magenta, Color(0xFF5B2A78)))),
        ) {
            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Boton("Nuevo", acciones.nuevo)
                Boton("Abrir", acciones.abrir)
                Boton("Guardar", acciones.guardar)
                Boton("Guardar como", acciones.guardarComo)
                Spacer(Modifier.width(16.dp))
                Boton("Deshacer") { sesion.ejecutar("edicion.deshacer"); foco.requestFocus() }
                Boton("Rehacer") { sesion.ejecutar("edicion.rehacer"); foco.requestFocus() }
            }
            if (sesion.perdidas.isNotEmpty()) {
                Text(
                    "Este archivo trae cosas que no se conservarán al guardar: " + sesion.perdidas.joinToString("; "),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().background(Color(0x66000000)).padding(8.dp),
                )
            }
            Row(Modifier.weight(1f)) {
                Documento(sesion, zoom, foco, Modifier.weight(1f).fillMaxHeight())
                Panel(sesion, foco)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("${sesion.hojas.pages.size} página(s) · Guardado solo en esta computadora", color = Color.White, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Boton("−") { cambiarZoom(zoom - 0.1f) }
                Text("${(zoom * 100).toInt()} %", color = Color.White, fontSize = 12.sp)
                Boton("+") { cambiarZoom(zoom + 0.1f) }
            }
        }
    }
}

@Composable
private fun Documento(sesion: Sesion, zoom: Float, foco: FocusRequester, modificador: Modifier) {
    var encendido by remember { mutableStateOf(true) }
    LaunchedEffect(sesion.seleccion) {
        encendido = true
        while (true) {
            delay(530)
            encendido = !encendido
        }
    }
    val lista = rememberLazyListState()
    // Al escribir o moverse, la hoja del cursor se mantiene a la vista.
    LaunchedEffect(sesion.seleccion.focus) {
        val pagina = sesion.hojas.caret(sesion.seleccion.focus)?.page ?: return@LaunchedEffect
        if (lista.layoutInfo.visibleItemsInfo.none { it.index == pagina }) lista.scrollToItem(pagina)
    }
    Box(modificador.focusRequester(foco).focusable()) {
        Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = lista,
                modifier = Modifier.width((sesion.hojas.pages.maxOf { it.width } * zoom / 3f + 48f).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
            ) {
                items(sesion.hojas.pages.size) { i ->
                    Hoja(sesion, i, zoom, encendido) { foco.requestFocus() }
                }
            }
        }
        VerticalScrollbar(rememberScrollbarAdapter(lista), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
    }
}

/** Panel lateral derecho con el formato. */
@Composable
private fun Panel(sesion: Sesion, foco: FocusRequester) {
    fun hacer(id: String, args: CommandArgs = CommandArgs.None) {
        sesion.ejecutar(id, args)
        foco.requestFocus()
    }
    Column(
        Modifier.width(230.dp).fillMaxHeight().padding(8.dp).clip(RoundedCornerShape(18.dp)).background(Vidrio)
            .verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Titulo("Texto")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Boton("N", negrita = true) { hacer("formato.negrita") }
            Boton("K", cursiva = true) { hacer("formato.cursiva") }
            Boton("S", subrayado = true) { hacer("formato.subrayado") }
            Boton("abc", tachado = true) { hacer("formato.tachado") }
        }
        Titulo("Fuente")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (nombre in listOf("Calibri", "Arial")) {
                Boton(nombre) { hacer("formato.tipoLetra", CommandArgs.Text(nombre)) }
            }
        }
        Titulo("Tamaño")
        for (fila in listOf(listOf(9, 10, 11, 12, 14), listOf(16, 18, 24, 32, 48))) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // El motor mide el tamaño en medios puntos.
                for (puntos in fila) Boton("$puntos") { hacer("formato.tamanoLetra", CommandArgs.Number(puntos * 2)) }
            }
        }
        Titulo("Párrafo")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Boton("Izq.") { hacer("parrafo.alinearIzquierda") }
            Boton("Centro") { hacer("parrafo.centrar") }
            Boton("Der.") { hacer("parrafo.alinearDerecha") }
        }
        Boton("Justificar") { hacer("parrafo.justificar") }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Boton("Viñetas") { hacer("parrafo.vinetas") }
            Boton("Números") { hacer("parrafo.numeracion") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Boton("Sangría −") { hacer("parrafo.reducirSangria") }
            Boton("Sangría +") { hacer("parrafo.aumentarSangria") }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.height(18.dp))
}

@Composable
private fun Boton(
    texto: String,
    accion: () -> Unit,
) = Boton(texto, negrita = false, accion = accion)

@Composable
private fun Boton(
    texto: String,
    negrita: Boolean = false,
    cursiva: Boolean = false,
    subrayado: Boolean = false,
    tachado: Boolean = false,
    accion: () -> Unit,
) {
    Text(
        texto,
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = if (negrita) FontWeight.Bold else null,
        fontStyle = if (cursiva) FontStyle.Italic else null,
        textDecoration = when {
            subrayado -> TextDecoration.Underline
            tachado -> TextDecoration.LineThrough
            else -> null
        },
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Vidrio)
            // Los botones no roban el foco: el teclado sigue en la hoja.
            .focusProperties { canFocus = false }
            .clickable(onClick = accion)
            .padding(horizontal = 9.dp, vertical = 6.dp),
    )
}
