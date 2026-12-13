# Amaranto · Desarrollo

Notas técnicas del proyecto. La portada está en [README](../README.md).

> Estado: etapa 2.4 (parte 2, Word). El proyecto compila, pasa sus pruebas y supera un recorrido
> en un emulador en GitHub Actions. Abrir y guardar Word **todavía no se ha probado en un teléfono
> real ni con Microsoft Word**. Ver "Comprobado y por comprobar".

## Módulos

```
app/                    actividad, navegación, barras flotantes, transición al editor
core/model/             documento inmutable (Kotlin puro)
core/engine/            Editor, comandos, historial y sesión de teclado (Kotlin puro)
core/layout/            paginación, posiciones y cuentas del zoom (Kotlin puro)
core/docx/              lectura y escritura de archivos de Word (Kotlin puro)
core/designsystem/      tokens, tema, vidrio, rebote, componentes e iconos
core/ui/                piezas que unen datos y diseño (filas de documento, pestañas)
data/                   documentos guardados (Room y archivos) y preferencias (DataStore)
feature/home/           Inicio
feature/library/        Biblioteca
feature/templates/      Plantillas
feature/settings/       Ajustes, Apariencia, Edición, Acerca de y laboratorio (solo debug)
feature/editor/         hoja, gestos, teclado, cinta, píldora del teclado y búsqueda
build-logic/            complementos de convención
gradle/libs.versions.toml
.github/workflows/      compilación del APK en GitHub
tools/verificar.sh      compila y prueba sin Gradle la lógica que no usa Android
tools/probar_en_emulador.py   recorre la app en un emulador
```

## Obtener el APK

La versión publicada está en [Releases](../../../releases). Para compilar:

### Con GitHub (sin computadora potente)

1. En la pestaña **Actions**, "Compilar APK" se ejecuta al subir cambios; también puedes pulsar
   **Run workflow**.
2. Al terminar, descarga **Amaranto-apk** (un `.zip` con el APK firmado) e instálalo.
3. Si falla, descarga **registro-de-compilacion** y compártelo para corregir los errores.

### Firma y versiones

- La clave de firma **no está en el repositorio**. Se guarda en GitHub, en *Settings › Secrets and
  variables › Actions*, como `FIRMA_AMARANTO`, con el formato `contraseña:clave en base64`
  (PKCS12, alias `amaranto`). Conserva una copia en un lugar privado: si se pierde, los teléfonos
  no podrán actualizar la app sin desinstalarla.
- Sin el secreto (por ejemplo, en una copia del repositorio) se usa una clave temporal, el artefacto
  se llama **Amaranto-apk-firma-temporal** y no se publica nada.
- `tools/huella-firma.txt` tiene la huella SHA-256 del certificado. La compilación se detiene si la
  clave del secreto no coincide.
- Para publicar una versión: sube `versionCode` y `versionName` en `app/build.gradle.kts`, escribe
  `docs/versiones/<versión>.md` y sube los cambios a `main`. La publicación ocurre sola después de
  las pruebas.

### Con Android Studio

Abre la carpeta, espera la sincronización y ejecuta la app. Necesitas una versión compatible con
Android Gradle Plugin 9.5 y el SDK 37.1. Por terminal:

```
./gradlew assembleDebug testDebugUnitTest :core:model:test :core:engine:test :core:layout:test :core:docx:test
```

El wrapper se generó con Gradle 8.14.3 y apunta a la distribución 9.9.2. Para actualizar también el
`.jar` del wrapper: `./gradlew wrapper`.

## Qué probar en el teléfono

### Word (etapa 2.4, parte 2)

| Prueba | Resultado esperado |
|---|---|
| Inicio > Menú > Abrir un archivo de Word | Se abre una copia en el editor |
| Abrir un archivo con cosas que Amaranto no admite | Un aviso dice cuáles |
| En WhatsApp, Drive o el correo: Abrir con > Amaranto | Se abre en la app |
| Editor > Más opciones > Guardar como Word | Eliges carpeta y aparece «Guardado como Word» |
| Abrir ese archivo en Word o en otra app | Se ve el texto con su formato |
| Biblioteca > mantener presionado > Guardar como Word | Igual, sin abrir el documento |

### Guardado (etapa 2.4, parte 1)

| Prueba | Resultado esperado |
|---|---|
| Abrir la app recién instalada | Está vacía y lo dice |
| Crear un documento y escribir | Arriba pasa de «Sin guardar» a «Guardado» |
| Cerrar la app desde recientes y volver a abrirla | El documento y su texto siguen ahí |
| Tocar el nombre del documento arriba | Se puede cambiar |
| Biblioteca > mantener presionado > Mover a la papelera | Aparece «Deshacer»; después está en el filtro «Papelera» |
| En la papelera, tocar un documento | Permite restaurar, o eliminar para siempre con confirmación |

### Correcciones tras la primera prueba

| Prueba | Resultado esperado |
|---|---|
| Escribir «SECCIÓN», «cómo estás tú» y ponerlo en negrita | Todas las letras iguales, y la negrita se ve |
| Dos toques sobre una palabra, con el teclado cerrado y abierto | La palabra queda seleccionada |
| Dos toques en el margen | Alterna entre la hoja completa y el texto a todo el ancho |
| Pellizcar hasta casi el ancho de la pantalla y soltar | La hoja queda ajustada exactamente |
| Abrir un documento | La hoja llega a los bordes, sin marco |
| Mantener presionado un icono | Sale un cuadrito con su nombre |
| Abrir Inicio | Fuente, tamaño, colores y B I U S se ven sin desplazar |
| Insertar una tabla de 4 × 7 y tocar una celda | Se escribe dentro de la celda |
| Con el teclado abierto, abrir color de letra | Los colores salen en una fila y el menú no los tapa |

### Cinta de herramientas (etapa 2.3)

| Prueba | Resultado esperado |
|---|---|
| Tocar una pestaña y volver a tocarla | El panel se abre y se recoge |
| Seleccionar texto y usar Inicio | El formato se aplica y los botones muestran lo que está puesto |
| Con el teclado abierto, deslizar la píldora | Pasan las páginas de herramientas |
| Píldora: color, resaltado, estilos, alineación y símbolo | Se despliegan encima sin cerrar el teclado |
| Píldora: «Más herramientas» y «Tabla» | Se cierra el teclado y se abre la cinta |
| Insertar > tocar la cuadrícula e «Insertar tabla» | Aparece la tabla; dentro de ella salen sus herramientas |
| Con el cursor en una tabla, arrastrar un punto de arriba | Cambian los anchos; la tabla no se sale de la página |
| Arrastrar un punto de la izquierda y el cuadro de la esquina | Cambian el alto de la fila y el tamaño de toda la tabla |
| Deshacer después de arrastrar | Cada arrastre se deshace de una sola vez |
| Deslizar el dedo hacia arriba sobre la tabla | La hoja se desplaza |
| Insertar fila encima y columna a la izquierda; seleccionar columna | Se insertan en ese lado; se resalta la columna |
| «Ajustar al contenido», «Ajustar a la página», «Igualar filas» | La tabla se acomoda al momento |
| Insertar > «Estilos de tabla» (Filas alternas) y «Bordes de la selección» (Exteriores, Doble) | Cambian bordes y sombreado de la tabla o la selección |
| «Al centro» / «Abajo» con una fila alta; «Centrada» / «Derecha» | El texto sube o baja dentro de la celda; la tabla se mueve en la hoja |
| «Ordenar A-Z» con el cursor en una columna; «Subir», «Bajar», «Dividir tabla» | Se ordenan las filas (sin el encabezado); la tabla cambia de sitio o se parte en dos |
| Más opciones > «Guardar como PDF», «Compartir como PDF» e «Imprimir» | Se guarda el PDF, se abre la hoja de compartir y la vista previa de impresión |
| Insertar > «Desde la galería», tocar la imagen, «50 %», «Girar a la derecha» | La imagen aparece, se selecciona, cambia de tamaño y gira |
| Tocar una imagen y arrastrar una esquina o un lado | Contorno de cómo quedará; al soltar cambia el tamaño o se recorta, y «Deshacer» lo quita de una vez |
| Marcar «Fila de encabezado» en una tabla de varias páginas | El encabezado se repite arriba de cada página |
| Disposición > márgenes, orientación y tamaño | La hoja cambia al momento |
| Disposición > márgenes a medida, escribiendo «2,5» | Se acepta la coma decimal |
| Diseño > juego de estilos y color de página | Cambian los títulos, la letra y el fondo |
| Vista > deslizador y botones de zoom | De 25 % a 500 % |
| Barra superior > buscar, y luego «Reemplazar…» | Reemplaza una coincidencia o todas |
| Atrás con herramientas abiertas | Cierra una cosa cada vez antes de salir |

### Editor (etapa 2.2)

| Prueba | Resultado esperado |
|---|---|
| Tocar el texto | Aparecen cursor, asa y teclado; la píldora queda sobre el teclado |
| Escribir con Gboard: autocorrección, deslizar y dictar | El texto entra una sola vez y la palabra en curso se subraya |
| Borrar, Enter dentro de una lista y emojis | La lista continúa; un emoji se borra completo |
| Dos y tres toques sobre una palabra | Selecciona la palabra y luego el párrafo |
| Mantener presionado y arrastrar | Selecciona, muestra la lupa (Android 9+) y el menú |
| Arrastrar un asa hasta el borde | La hoja se desplaza sola y la selección crece |
| Menú: Cortar, Copiar, Pegar, Formato… | Actúan sobre la selección; pegar en otra app funciona |
| Pellizcar más allá de 25 % o 500 % y soltar | Se resiste y rebota hasta el límite |
| Lanzar la hoja hasta el principio o el final | Frena con rebote |
| Dos toques fuera del texto (margen) | Alterna entre la hoja completa y el texto a todo el ancho |
| Barra superior > Buscar | Salta a cada coincidencia y muestra "2 de 5" |
| Teclado físico | Ctrl+B/I/U, Ctrl+Z/Y, Ctrl+C/X/V, Ctrl+F, Ctrl+S, Tab, Shift+Tab, flechas |
| Girar el teléfono | El texto y el cursor se conservan |

### Interfaz (entrega 1)

| Dónde | Prueba | Resultado esperado |
|---|---|---|
| Cualquier lista | Arrastrar más allá del borde y soltar | Se estira con resistencia y vuelve con un rebote |
| Ajustes > Apariencia | Apagar "Rebote al desplazar" | Vuelve el efecto normal de Android |
| Ajustes del sistema | Activar "Quitar animaciones" | Sin rebote ni animaciones de resorte |
| Apariencia | Cambiar transparencia, velocidad, tema, acento y estilo | Cambian en vivo y se conservan |
| Barra inferior | Tocar pestañas | La píldora se desliza y se estira |
| Biblioteca | Menú de un documento (pulsación larga) | Renombrar, duplicar, favorito, papelera con "Deshacer" |
| Documento | Abrirlo y usar el gesto Atrás | La miniatura se transforma en la hoja y regresa |
| Pestañas | Desde Biblioteca, arrastrar desde el borde sin soltar y regresar el dedo | La pantalla se encoge con el dedo y vuelve; la barra no cambia |
| Editor | Pellizcar la hoja y tocar el porcentaje | Aparece el porcentaje; al tocarlo alterna hoja completa y texto al ancho |
| Accesibilidad | TalkBack y tamaño de letra grande | Controles anunciados y nada cortado |

## El vidrio y `HazeState`

- Cada pantalla (`GlassScaffold`) marca su fondo y su lista como **origen** del desenfoque. La
  barra superior contraída y las hojas lo **consumen** (`BackdropConsumer`).
- `AmarantoApp` marca el `NavHost` como origen; la barra inferior y la mini barra lo consumen.
- El estado se pasa con un `CompositionLocal`. Ningún efecto lee un origen que lo contenga.
- Las tarjetas dentro de listas no desenfocan: usan relleno translúcido.
- Android 11 o anterior: relleno más opaco, sin desenfoque.

## Rebote

`BounceOverscrollEffect` implementa `OverscrollEffect` (API estable) y se activa para toda la app con
`LocalOverscrollFactory` en `AmarantoTheme`. La resistencia usa c = 0,55 y al soltar vuelve con un
resorte.

## El editor (etapa 2.2)

- `core:layout` reparte el documento en páginas; quien mide cada párrafo es una pieza que en
  Android usa `StaticLayout`. Los párrafos medidos se guardan en caché.
- Se pagina en un hilo de fondo; si se escribe más rápido, se saltan los pasos intermedios.
- Solo se dibujan las páginas visibles y una a cada lado. El zoom se aplica al dibujar.
- `EditorInputConnection` conecta el teclado con `EditorSession`, que no depende de Android.

## Motor de documentos (etapa 2.1)

```kotlin
val editor = Editor()
editor.execute("edicion.escribirTexto", CommandArgs.Text("Hola"))
editor.execute("seleccion.todo")
editor.execute("formato.negrita")
editor.commandState("formato.negrita").toggle   // ToggleState.ON
editor.execute("edicion.deshacer")
editor.registry.search("negrita")            // buscador de comandos
```

La interfaz solo debe leer `editor.state` y llamar a `editor.execute`. `Editor` no es seguro entre
hilos.

| Prefijo | Comandos |
|---|---|
| `select.` | set, all, word, sentence, paragraph |
| `edit.` | insertText, newParagraph, deleteBackward, deleteForward, copy, cut, paste, findNext, replace, replaceAll, undo, redo |
| `format.` | bold, italic, underline, strikethrough, superscript, subscript, fontFamily, fontSize, color, highlight, clear, copy, paste, uppercase, lowercase, capitalize |
| `para.` | alignLeft, alignCenter, alignRight, justify, indentIncrease, indentDecrease, lineSpacing, spaceBefore, spaceAfter, indentStart, indentEnd, firstLineIndent, specialIndent, bullets, numbering, letters, restartNumbering |
| `style.` | apply, create, update |
| `insert.` | table, image, pageBreak, blankPage |
| `table.` | insertRowBelow, insertColumnRight, deleteRow, deleteColumn, delete, mergeCells, splitCell, shading, borders, headerRow |
| `image.` | resize, rotate, crop, wrap, altText |
| `layout.` | pageSetup, portrait, landscape, pageSize, margins, pageColor, header, footer, pageNumbers |
| `design.` | paragraphSpacing, styleSet |
| `review.` | acceptAll, rejectAll, accept, reject |

Decisiones:

- Las medidas van en twips; el tamaño de fuente, en medios puntos (como en OOXML).
- Los offsets cuentan puntos de código. Borrar elimina un grafema completo.
- `DocPosition` añade `cell` a `(blockIndex, offset)` para situar el cursor dentro de una tabla.
- Escribir de corrido una palabra es un paso de deshacer; una pausa de más de 1 s o un cambio de
  selección cierra el grupo. Máximo 200 pasos.
- El autoformato de listas ("- ", "1. ", "a) ") se deshace por separado.

## Comprobado y por comprobar

Comprobado:

- El 30 de noviembre de 2026, GitHub Actions compiló el APK, pasaron las pruebas y el recorrido en
  un emulador de Android 14 (crear, escribir, cerrar, reabrir, papelera, y abrir y guardar Word).
- 347 pruebas con el compilador de Kotlin (95 del modelo, 127 del motor, 38 de maquetación, 26 de
  Word y 61 de la app).
- Ese mismo día, en un teléfono, la etapa 2.3 mostró errores; en esa prueba funcionaron la píldora
  sobre el teclado, el menú de cortar, copiar y pegar y el cambio a mayúsculas.

- Después, en el teléfono, las correcciones funcionaron salvo las píldoras sin rótulo y las
  pestañas cortadas, ya corregidas.

- El guardado se confirmó en el teléfono.

Sin comprobar en un teléfono: Word, lupa, rebote del zoom, fluidez con documentos largos y
TalkBack. Las revisiones están en [REVISION-ETAPA-2.4.md](historial/REVISION-ETAPA-2.4.md),
[REVISION-ETAPA-2.3.md](historial/REVISION-ETAPA-2.3.md) y
[REVISION-ETAPA-2.2.md](historial/REVISION-ETAPA-2.2.md). Los errores corregidos después y el reparto de
las funciones pendientes están en [CAMBIOS-PDF-UI.md](historial/CAMBIOS-PDF-UI.md).

## Limitaciones actuales

- El PDF se guarda, comparte e imprime desde el editor; desde la biblioteca todavía no.
- De un archivo de Word no se conserva todo; ver [REVISION-ETAPA-2.4.md](historial/REVISION-ETAPA-2.4.md).
- Desinstalar la app borra los documentos. Pasar de un APK de pruebas anterior a la versión 0.3.0
  obliga a desinstalar una última vez; desde la firma fija, las actualizaciones los conservan.
- Los documentos nuevos creados desde una plantilla empiezan en blanco.
- Calibri y Arial se dibujan con Carlito y Arimo, que miden lo mismo. Times New Roman, Cambria,
  Georgia, Courier New y Consolas usan letras del teléfono, así que sus cortes de línea no
  coinciden con Word.
- La paginación no controla líneas viudas ni huérfanas y no parte filas de tabla.
- Las imágenes van en su propia línea (sin texto alrededor) y solo se acomodan con asas (esquinas: tamaño; lados: recorte); los bordes dobles se dibujan sencillos.
- El teclado no recibe la posición del cursor en pantalla (`CursorAnchorInfo`).
- Al extender una selección con pulsación larga la hoja no se desplaza sola (con las asas sí).
- TalkBack todavía no lee el texto de la hoja.
- Compartir, Copia de seguridad, Registros y el apoyo al desarrollo muestran
  un aviso.
- No hay tablas anidadas. Los límites de grafema no cubren las reglas de sílabas hangul ni índicas.
- Al abrir otro documento se conserva el portapapeles interno, pero sus referencias a listas y
  estilos pertenecen al documento de origen.
- El control de cambios al escribir y los comentarios llegan en la etapa 3.1; las macros, en la 3.3.
- El nombre de paquete es `com.amaranto`; se puede cambiar.

## Letras incluidas

[Carlito](https://github.com/googlefonts/carlito), [Arimo](https://github.com/googlefonts/arimo) e
[Inter](https://github.com/rsms/inter) se distribuyen con la licencia SIL Open Font 1.1; el texto de
cada una está en [licencias](../licencias). Carlito va sin modificar. De Arimo e Inter se generaron
con fontTools los pesos fijos a partir de la versión variable publicada en Google Fonts.
