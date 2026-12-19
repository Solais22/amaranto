package com.amaranto.feature.settings

import androidx.compose.ui.graphics.vector.ImageVector
import com.amaranto.core.designsystem.icons.AmarantoIcons

/** Apartados de la lista de atajos, en el orden en que se muestran. */
internal enum class ShortcutGroup(val title: String) {
    General("General"),
    Edicion("Edición"),
    Formato("Formato"),
    Parrafo("Párrafo"),
    Moverse("Moverse y seleccionar"),
    Vista("Vista"),
    Raton("Ratón"),
}

/** Una variación del atajo: otra combinación y lo que hace. */
internal data class ShortcutVariation(val keys: List<String>, val text: String)

/**
 * Un atajo explicado. [combos] son las combinaciones equivalentes, cada una con sus teclas en
 * orden. [tile] elige el color del cuadro dentro de la paleta de [ShortcutArt].
 */
internal data class Shortcut(
    val id: String,
    val group: ShortcutGroup,
    val title: String,
    val summary: String,
    val combos: List<List<String>>,
    val icon: ImageVector,
    val tile: Int,
    val what: String,
    val steps: List<String>,
    val tip: String,
    val variations: List<ShortcutVariation> = emptyList(),
)

private const val Connect = "Conecta un teclado físico por Bluetooth o cable."
private const val FocusSheet = "Toca la hoja para que el cursor quede dentro del documento."

/** Todos los atajos que la app entiende de verdad, agrupados por apartado. */
internal val ShortcutCatalog: List<Shortcut> by lazy {
    listOf(
        Shortcut(
            id = "guardar", group = ShortcutGroup.General, title = "Guardar",
            summary = "Guarda el documento ahora mismo",
            combos = listOf(listOf("Ctrl", "S")), icon = AmarantoIcons.Save, tile = 1,
            what = "Escribe el documento en el teléfono sin esperar al guardado automático. " +
                "Si tienes activado «Guardar a mano» en Ajustes, es la forma de guardar.",
            steps = listOf(Connect, FocusSheet, "Pulsa Ctrl y S al mismo tiempo; aparece un aviso."),
            tip = "Sin teclado puedes guardar desde el menú de tres puntos: «Guardar ahora».",
        ),
        Shortcut(
            id = "buscar", group = ShortcutGroup.General, title = "Buscar",
            summary = "Busca palabras o texto en el documento",
            combos = listOf(listOf("Ctrl", "F")), icon = AmarantoIcons.Search, tile = 2,
            what = "Abre la barra de búsqueda encima de la hoja. Escribe lo que buscas y salta de una " +
                "coincidencia a otra; también puede reemplazar.",
            steps = listOf(Connect, FocusSheet, "Pulsa Ctrl y F, escribe la palabra y avanza por las coincidencias."),
            tip = "También se abre desde el icono de la lupa de la barra superior.",
        ),
        Shortcut(
            id = "imprimir", group = ShortcutGroup.General, title = "Imprimir",
            summary = "Prepara el documento y abre la impresión",
            combos = listOf(listOf("Ctrl", "P")), icon = AmarantoIcons.Print, tile = 4,
            what = "Convierte el documento en PDF y abre el diálogo de impresión del teléfono, donde " +
                "eliges impresora, copias y páginas.",
            steps = listOf(Connect, FocusSheet, "Pulsa Ctrl y P y espera a que aparezca el diálogo de impresión."),
            tip = "Si activaste «Imprimir la cuadrícula» en Vista, también sale en el papel.",
        ),
        Shortcut(
            id = "saltoPagina", group = ShortcutGroup.General, title = "Salto de página",
            summary = "Empieza una página nueva en el cursor",
            combos = listOf(listOf("Ctrl", "Intro")), icon = AmarantoIcons.PageBreak, tile = 3,
            what = "Inserta un salto de página: lo que escribas después empieza en la hoja siguiente.",
            steps = listOf(Connect, "Coloca el cursor donde debe terminar la página.", "Pulsa Ctrl e Intro."),
            tip = "Para quitarlo, coloca el cursor justo después del salto y borra hacia atrás.",
        ),

        Shortcut(
            id = "deshacer", group = ShortcutGroup.Edicion, title = "Deshacer y rehacer",
            summary = "Revierte o repite la última acción",
            combos = listOf(listOf("Ctrl", "Z"), listOf("Ctrl", "Shift", "Z"), listOf("Ctrl", "Y")),
            icon = AmarantoIcons.Undo, tile = 3,
            what = "Ctrl y Z deshace el último cambio. Ctrl, Shift y Z, o Ctrl e Y, lo vuelve a hacer.",
            steps = listOf(Connect, "Haz un cambio en el documento.", "Pulsa Ctrl y Z para deshacerlo y Ctrl, Shift y Z para rehacerlo."),
            tip = "Se puede deshacer varias veces seguidas, cambio por cambio.",
            variations = listOf(
                ShortcutVariation(listOf("Ctrl", "Shift", "Z"), "Rehacer"),
                ShortcutVariation(listOf("Ctrl", "Y"), "Rehacer"),
            ),
        ),
        Shortcut(
            id = "portapapeles", group = ShortcutGroup.Edicion, title = "Copiar, cortar y pegar",
            summary = "Mueve o repite texto",
            combos = listOf(listOf("Ctrl", "C"), listOf("Ctrl", "X"), listOf("Ctrl", "V")),
            icon = AmarantoIcons.Copy, tile = 4,
            what = "Ctrl y C copia lo seleccionado, Ctrl y X lo corta y Ctrl y V lo pega donde esté el cursor.",
            steps = listOf(Connect, "Selecciona un texto con Shift y las flechas.", "Pulsa Ctrl y C o Ctrl y X; mueve el cursor y pulsa Ctrl y V."),
            tip = "Pegar respeta el formato de lo que copiaste dentro del documento.",
        ),
        Shortcut(
            id = "todo", group = ShortcutGroup.Edicion, title = "Seleccionar todo",
            summary = "Selecciona todo el documento",
            combos = listOf(listOf("Ctrl", "A")), icon = AmarantoIcons.SelectAll, tile = 0,
            what = "Selecciona de una vez todo el texto del documento, para copiarlo, darle formato o borrarlo.",
            steps = listOf(Connect, FocusSheet, "Pulsa Ctrl y A."),
            tip = "Después de seleccionar todo, cualquier formato que elijas se aplica a todo el documento.",
        ),
        Shortcut(
            id = "borrarPalabra", group = ShortcutGroup.Edicion, title = "Borrar una palabra",
            summary = "Borra palabra por palabra",
            combos = listOf(listOf("Ctrl", "Retroceso"), listOf("Ctrl", "Supr")),
            icon = AmarantoIcons.Eraser, tile = 2,
            what = "Ctrl y Retroceso borra la palabra que está antes del cursor; Ctrl y Supr, la que está después.",
            steps = listOf(Connect, "Coloca el cursor junto a la palabra.", "Pulsa Ctrl y Retroceso, o Ctrl y Supr."),
            tip = "Es mucho más rápido que borrar letra por letra.",
        ),
        Shortcut(
            id = "tabulador", group = ShortcutGroup.Edicion, title = "Tabulador",
            summary = "Sangría, nivel de lista o celda siguiente",
            combos = listOf(listOf("Tab"), listOf("Shift", "Tab")),
            icon = AmarantoIcons.IndentIncrease, tile = 1,
            what = "Depende de dónde esté el cursor: en una lista cambia de nivel, en una tabla salta a la " +
                "celda siguiente y en un párrafo normal escribe un tabulador. Con Shift hace lo contrario.",
            steps = listOf(Connect, "Coloca el cursor en una lista, una tabla o un párrafo.", "Pulsa Tab, o Shift y Tab para ir hacia atrás."),
            tip = "En la primera o la última celda de una tabla, Tab no hace nada más.",
        ),

        Shortcut(
            id = "formatoRapido", group = ShortcutGroup.Formato, title = "Negrita, cursiva y subrayado",
            summary = "Cambia el estilo del texto",
            combos = listOf(listOf("Ctrl", "B"), listOf("Ctrl", "I"), listOf("Ctrl", "U")),
            icon = AmarantoIcons.Bold, tile = 2,
            what = "Pone o quita negrita (B), cursiva (I) o subrayado (U) en el texto seleccionado. Sin " +
                "selección, vale para lo que escribas a continuación.",
            steps = listOf(Connect, "Selecciona el texto.", "Pulsa Ctrl y B, I o U; vuelve a pulsarlo para quitarlo."),
            tip = "Se pueden combinar: Ctrl B y Ctrl I a la vez dan negrita cursiva.",
        ),
        Shortcut(
            id = "tachado", group = ShortcutGroup.Formato, title = "Tachado",
            summary = "Tacha el texto seleccionado",
            combos = listOf(listOf("Ctrl", "Shift", "X")), icon = AmarantoIcons.Strikethrough, tile = 0,
            what = "Pone una raya sobre el texto, útil para marcar lo que ya no vale sin borrarlo.",
            steps = listOf(Connect, "Selecciona el texto.", "Pulsa Ctrl, Shift y X; repítelo para quitarlo."),
            tip = "Con Ctrl y X, sin Shift, se corta el texto: no los confundas.",
        ),
        Shortcut(
            id = "copiarFormato", group = ShortcutGroup.Formato, title = "Copiar y pegar formato",
            summary = "Pasa el aspecto de un texto a otro",
            combos = listOf(listOf("Ctrl", "Shift", "C"), listOf("Ctrl", "Shift", "V")),
            icon = AmarantoIcons.FormatCopy, tile = 3,
            what = "Ctrl, Shift y C guarda el formato del texto donde está el cursor; Ctrl, Shift y V lo " +
                "aplica a otro texto seleccionado, sin tocar las palabras.",
            steps = listOf(Connect, "Coloca el cursor en el texto con el formato que quieres copiar y pulsa Ctrl, Shift y C.", "Selecciona el otro texto y pulsa Ctrl, Shift y V."),
            tip = "Sirve para que varios títulos queden exactamente iguales.",
        ),

        Shortcut(
            id = "alinear", group = ShortcutGroup.Parrafo, title = "Alineación",
            summary = "Izquierda, centro, derecha o justificado",
            combos = listOf(listOf("Ctrl", "L"), listOf("Ctrl", "E"), listOf("Ctrl", "R"), listOf("Ctrl", "J")),
            icon = AmarantoIcons.AlignCenter, tile = 4,
            what = "Cambia cómo se acomoda el párrafo donde está el cursor: L a la izquierda, E al centro, " +
                "R a la derecha y J justificado.",
            steps = listOf(Connect, "Coloca el cursor en el párrafo.", "Pulsa Ctrl y la letra de la alineación que quieres."),
            tip = "Funciona con varios párrafos a la vez si los seleccionas.",
            variations = listOf(
                ShortcutVariation(listOf("Ctrl", "L"), "Alinear a la izquierda"),
                ShortcutVariation(listOf("Ctrl", "E"), "Centrar"),
                ShortcutVariation(listOf("Ctrl", "R"), "Alinear a la derecha"),
                ShortcutVariation(listOf("Ctrl", "J"), "Justificar"),
            ),
        ),
        Shortcut(
            id = "vinetas", group = ShortcutGroup.Parrafo, title = "Lista con viñetas",
            summary = "Convierte el párrafo en lista",
            combos = listOf(listOf("Ctrl", "Shift", "L")), icon = AmarantoIcons.BulletList, tile = 2,
            what = "Pone o quita las viñetas del párrafo donde está el cursor, o de todos los seleccionados.",
            steps = listOf(Connect, "Coloca el cursor en el párrafo.", "Pulsa Ctrl, Shift y L."),
            tip = "Con Tab bajas un nivel dentro de la lista y con Shift y Tab subes.",
        ),

        Shortcut(
            id = "flechas", group = ShortcutGroup.Moverse, title = "Flechas",
            summary = "Mueve el cursor y selecciona",
            combos = listOf(listOf("←", "→", "↑", "↓"), listOf("Shift", "←", "→", "↑", "↓")),
            icon = AmarantoIcons.MoveFree, tile = 1,
            what = "Las flechas mueven el cursor un carácter o una línea. Con Shift se va seleccionando " +
                "lo que se recorre.",
            steps = listOf(Connect, FocusSheet, "Usa las flechas para moverte; mantén Shift para seleccionar."),
            tip = "Si hay un texto seleccionado, una flecha sola salta al borde de la selección.",
        ),
        Shortcut(
            id = "palabra", group = ShortcutGroup.Moverse, title = "Saltar por palabras",
            summary = "Mueve el cursor palabra por palabra",
            combos = listOf(listOf("Ctrl", "←"), listOf("Ctrl", "→")),
            icon = AmarantoIcons.MoveRight, tile = 3,
            what = "Mueve el cursor al principio de la palabra anterior o al final de la siguiente.",
            steps = listOf(Connect, FocusSheet, "Pulsa Ctrl y la flecha izquierda o derecha."),
            tip = "Añade Shift para seleccionar palabra por palabra.",
            variations = listOf(
                ShortcutVariation(listOf("Ctrl", "Shift", "←"), "Selecciona la palabra anterior"),
                ShortcutVariation(listOf("Ctrl", "Shift", "→"), "Selecciona la palabra siguiente"),
            ),
        ),
        Shortcut(
            id = "inicioFin", group = ShortcutGroup.Moverse, title = "Inicio y fin",
            summary = "Salta al borde de la línea o del documento",
            combos = listOf(listOf("Inicio"), listOf("Fin"), listOf("Ctrl", "Inicio"), listOf("Ctrl", "Fin")),
            icon = AmarantoIcons.ArrowUpRight, tile = 0,
            what = "Inicio y Fin llevan el cursor al principio o al final de la línea. Con Ctrl, al " +
                "principio o al final de todo el documento.",
            steps = listOf(Connect, FocusSheet, "Pulsa Inicio o Fin; añade Ctrl para ir al documento entero."),
            tip = "Con Shift selecciona todo lo que recorres.",
        ),

        Shortcut(
            id = "zoom", group = ShortcutGroup.Vista, title = "Zoom",
            summary = "Acerca, aleja o vuelve al tamaño real",
            combos = listOf(listOf("Ctrl", "+"), listOf("Ctrl", "-"), listOf("Ctrl", "0")),
            icon = AmarantoIcons.Zoom, tile = 4,
            what = "Ctrl y + acerca la hoja un 10 %, Ctrl y − la aleja y Ctrl y 0 la lleva al tamaño real (100 %).",
            steps = listOf(Connect, FocusSheet, "Pulsa Ctrl y + o Ctrl y − las veces que quieras; Ctrl y 0 para volver."),
            tip = "También puedes pellizcar la pantalla con dos dedos.",
        ),

        Shortcut(
            id = "rueda", group = ShortcutGroup.Raton, title = "Rueda del ratón",
            summary = "Desplaza la hoja hacia arriba o abajo",
            combos = listOf(listOf("Rueda")), icon = AmarantoIcons.Mouse, tile = 1,
            what = "Girar la rueda sobre la hoja la desplaza hacia arriba o hacia abajo, como lo haría un dedo.",
            steps = listOf("Conecta un ratón por Bluetooth o cable; el puntero aparece en la pantalla.", "Coloca el puntero sobre la hoja.", "Gira la rueda."),
            tip = "Funciona en el editor; en las listas de Inicio y Biblioteca se sigue desplazando con el dedo.",
        ),
        Shortcut(
            id = "zoomRueda", group = ShortcutGroup.Raton, title = "Zoom con la rueda",
            summary = "Acerca o aleja alrededor del puntero",
            combos = listOf(listOf("Ctrl", "Rueda")), icon = AmarantoIcons.Zoom, tile = 3,
            what = "Con Ctrl pulsado, la rueda hace zoom en vez de desplazar. El zoom se centra donde " +
                "está el puntero, así que lo que miras no se aparta.",
            steps = listOf("Conecta un ratón.", "Mantén pulsada la tecla Ctrl.", "Gira la rueda hacia arriba para acercar o hacia abajo para alejar."),
            tip = "Ctrl y 0 devuelve el zoom al tamaño real.",
        ),
        Shortcut(
            id = "clics", group = ShortcutGroup.Raton, title = "Clic, doble y triple clic",
            summary = "Coloca el cursor y selecciona",
            combos = listOf(listOf("Clic"), listOf("Doble clic"), listOf("Triple clic")),
            icon = AmarantoIcons.Mouse, tile = 0,
            what = "Un clic coloca el cursor donde señalas. Un doble clic sobre una palabra la selecciona y " +
                "un triple clic selecciona el párrafo entero. Un doble clic fuera del texto alterna el zoom.",
            steps = listOf("Conecta un ratón.", "Haz clic en el texto para colocar el cursor.", "Haz doble o triple clic para seleccionar."),
            tip = "Después de seleccionar, Ctrl y C copia y Ctrl y B pone negrita.",
        ),
        Shortcut(
            id = "arrastrar", group = ShortcutGroup.Raton, title = "Arrastrar para seleccionar",
            summary = "Selecciona texto con el botón pulsado",
            combos = listOf(listOf("Arrastrar")), icon = AmarantoIcons.SelectAll, tile = 4,
            what = "Pulsa el botón izquierdo sobre el texto y mueve el puntero sin soltar: la selección va " +
                "desde donde empezaste hasta donde estés. Si llevas el puntero al borde de arriba o de abajo, " +
                "la hoja se desplaza sola. Al soltar aparece el menú de texto.",
            steps = listOf("Conecta un ratón.", "Pulsa el botón izquierdo al principio de lo que quieres seleccionar.", "Arrastra hasta el final y suelta."),
            tip = "Si empiezas a arrastrar sobre una imagen o fuera del texto, la hoja se desplaza en vez de seleccionar.",
        ),
        Shortcut(
            id = "clicDerecho", group = ShortcutGroup.Raton, title = "Clic derecho",
            summary = "Abre el menú de lo que hay bajo el puntero",
            combos = listOf(listOf("Clic derecho")), icon = AmarantoIcons.Mouse, tile = 2,
            what = "Sobre el texto abre el menú de texto: copiar, cortar, pegar, seleccionar todo y formato. " +
                "Sobre una imagen o figura la selecciona y abre el menú de objeto: mover, capas, alinear y ajuste. " +
                "Fuera del texto (márgenes o espacios vacíos) abre el menú de la hoja: orientación, márgenes, fondo y salto de página.",
            steps = listOf("Conecta un ratón.", "Coloca el puntero sobre el texto o sobre una imagen.", "Pulsa el botón derecho y elige una opción."),
            tip = "Si ya hay un texto seleccionado y haces clic derecho dentro de él, la selección se conserva.",
        ),
    )
}

/** El atajo con ese [id], o null si no existe. */
internal fun shortcutById(id: String): Shortcut? = ShortcutCatalog.firstOrNull { it.id == id }
