# Historial de cambios

Generado desde [docs/versiones](docs/versiones) con `python3 tools/generar_changelog.py`.
Cada versión está en [Releases](../../releases) con su APK firmado.

## 1.0.17 · Mover, limpiar y ordenar

- **Mover y niveles** (Inicio): subir, bajar y duplicar párrafos, y subir o bajar el nivel de título.
- **Limpiar texto** (Inicio): quitar espacios dobles y líneas en blanco, y restablecer el párrafo.
- **Seleccionar texto** (Inicio): la oración o el párrafo.
- **Comentarios** (Revisar): eliminar los resueltos o todos.

## 1.0.16 · Lo de todos los días

- **Marcas de formato** (Vista): se ven espacios, tabuladores, saltos de línea y fines de párrafo. No se imprimen.
- **Buscar** distingue mayúsculas o palabra completa, también al reemplazar.
- **Pegar solo texto**, desde el menú al tocar el documento y desde Opciones.
- **Salto de línea** (Insertar › Texto, o Mayús+Intro), **espacio** y **guion de no separación**.
- **Portada** (Insertar › Páginas) con título, subtítulo, autor y fecha.
- **Ordenar párrafos** (Inicio): de la A a la Z, y al repetir al revés. Los números cuentan por su valor.
- **Eliminar estilos** propios desde el panel de estilos.
- **Subrayado doble** (Inicio), que se conserva al guardar en Word.
- **Guardar como plantilla** (Opciones). Aparecen en Plantillas › Mis plantillas.

## 1.0.15 · Iconos propios y un menú más limpio

- **Iconos propios** para apartados y botones que repetían icono o mostraban el genérico.
- **Menú a la medida**: el panel ocupa lo que miden sus opciones, hasta un tope, y el cambio de alto se anima.
- **Borde difuminado** abajo cuando quedan opciones por ver.
- **Pestaña abierta centrada** en la fila de pestañas.
- **Número de página** abajo a la derecha; aparece al desplazarte y luego se oculta.
- **«¿Qué quieres hacer?»** pasa de la barra superior al menú de opciones.
- **Diseño de página**: el panel de hojas queda después de Orientación.

## 1.0.14 · Los nombres se leen y los contornos tienen el grosor de Word

- **Letra de las formas al tamaño del documento**: en la 1.0.13 salía a la mitad.
- **Nombres centrados** en las píldoras importadas.
- **Contornos con el grosor de Word**: antes todos salían gruesos.
- **Recuadros de varios renglones**: cada renglón cae a lo alto como en Word.
- **Sin nombres partidos**: si la letra del teléfono es más ancha, sobresale en vez de bajar a otro renglón.
- **Texto suelto tras guardar en .docx**: vuelve como texto flotante y ya no como tabla.

## 1.0.13 · Columnas por sección y el árbol genealógico en las mismas hojas que Word

- **Columnas por sección en la misma hoja**: cada tramo usa sus propias columnas, de hasta 8 y de anchos distintos, como en Word.
- **Saltos de columna**: se importan, se muestran y se guardan.
- **Sin hojas casi vacías**: corregido el error de la 1.0.12 que empujaba las bandas mucho más abajo.
- **Renglones encima de un dibujo**: el texto que cabe sobre una banda se queda ahí.
- **Saltos de sección**: su párrafo vacío ya no ocupa altura, y las filas quedan alineadas.
- **Nombres en la misma línea**: los espacios entre dibujos sueltos ya no los bajan en escalera.
- **Texto de los recuadros**: conserva párrafos, tamaño de letra de cada renglón y alineación a la izquierda.

## 1.0.12 · Las formas apartan el texto y llegan los conectores con flecha

- **Banda «arriba y abajo»**: los grupos de formas que en Word apartan el texto ahora reservan su altura, para que las filas de un árbol genealógico no se encimen.
- **Dibujos en línea con el texto**: también ocupan su altura en la hoja, como en Word.
- **Conectores con punta de flecha**: se importan las líneas rectas y en codo, con el grosor y el tamaño de punta del original.
- **Más formas de Word**: flechas de bloque, rombo, cheurón, polígonos, estrella, corazón y cajas de diagrama de flujo.
- **Botón «Apartar texto»**: en el menú de un objeto suelto, apartado Ajuste; aparta también a su grupo.
- **Guardado en .docx**: la banda se escribe como «arriba y abajo» y vuelve igual al abrir.

## 1.0.11 · Cuadros de texto de encabezados y pies, ahora con su texto

- **Cuadros de texto de encabezados y pies**: los que Word ancla a la hoja (títulos sobre una banda, rótulos, números de página decorativos) se importan como una forma con su texto, en su sitio, en lugar de perderse.
- **Sin relleno ni borde**: un cuadro de texto transparente conserva su texto y su posición sobre la hoja.
- Se conserva el color del texto del cuadro.
- Ya no sale el aviso «Encabezados y pies: no se importan todo» por estos cuadros (en el árbol genealógico desapareció).
- Al guardar en .docx, el texto de esas formas vuelve a escribirse como cuadro de texto y se lee igual.
- Pruebas nuevas: cuadro con relleno, cuadro transparente e ida y vuelta a .docx.

## 1.0.10 · Círculos de color en los temas y mejores iconos en la cinta

- **Tema de color**: cada tema muestra a su lado un círculo con su color representativo, en lugar del mismo icono repetido.
- **Juego de estilos**: cada juego muestra un círculo con el color de sus títulos.
- Las píldoras de la cinta aceptan una muestra de color con aro, que se distingue también sobre la opción elegida.
- **Configurar hoja**: los márgenes (estrecho, normal, ancho) ya llevan su propio icono, como en la pestaña Diseño de página.
- El icono de cada margen se decide en un solo sitio, para que no vuelvan a repetirse.
- Pruebas nuevas: cada tema y cada juego de estilos tienen un color propio.

## 1.0.9 · Grupos en la misma línea, uno al lado del otro

- **Varios grupos en una línea ya no se encimen**: cuando Word pone varias formas agrupadas (las píldoras de una fila de un árbol) una detrás de otra en el mismo párrafo, cada una empieza donde acaba la anterior, en lugar de quedar todas en el mismo punto.
- Prueba nueva para dos grupos en una misma línea.

## 1.0.8 · Las secciones continuas ya no abren hojas de más

- **Un salto de sección continuo sigue en la misma hoja aunque cambie el margen de arriba, el de abajo o el número de columnas**: en Word esos cambios valen para la hoja siguiente, no para la que ya está empezada. Los documentos convertidos desde PDF por Adobe, que alternan márgenes de 900 y 1860 en cada sección, pasan de 13 hojas a 9 en la prueba (Word las muestra en 8).
- **Sigue abriendo otra hoja** cuando cambia el ancho del texto (los márgenes de los lados), porque Amaranto no puede mezclar dos anchos en una misma hoja.

## 1.0.7 · Interlineado exacto con letra diminuta

- **Las formas ya no se amontonan**: el interlineado exacto de un párrafo con letra diminuta (los que en Word sostienen cada forma de un árbol) se limitaba a tres veces la línea sencilla y las formas quedaban apretadas; ahora la línea mide lo que fija Word.
- Prueba nueva en el motor de maquetación para este caso.

## 1.0.6 · Rótulos visibles en las formas importadas e interlineado exacto

- **Se ve el texto dentro de las formas importadas**: en la 1.0.5 el texto de las píldoras se leía bien pero no se dibujaba; las formas libres de Word ahora pintan su rótulo, centrado y con el color del texto.
- **Interlineado exacto**: la altura fija de línea de Word («exactamente», que usan las plantillas convertidas desde PDF) se lee, se respeta al maquetar y se guarda de vuelta en Word, en lugar de perderse con un aviso. Los párrafos diminutos que en Word sostienen las formas ya no se hinchan y las formas dejan de amontonarse.
- **Los rótulos vuelven a Word**: el texto de una forma libre se guarda como su cuadro de texto centrado, con su color.
- **Cuadros de texto con silueta propia**: una forma libre anclada con texto (una píldora suelta) se importa como forma con rótulo y no como una tabla de una celda.

## 1.0.5 · Texto dentro de las formas agrupadas y saltos de sección continuos

- **El texto va dentro de su forma**: en un grupo de Word (las píldoras de un árbol genealógico, las etiquetas de una plantilla) el texto de cada cuadro de texto se escribe dentro de la forma que lo contiene, con su color, en lugar de apilarse en tablas blancas debajo.
- **Todos los cuadros de un grupo**: ya no se lee solo el primer cuadro de texto de cada dibujo; se leen todos, y los que no caen dentro de ninguna forma quedan en su sitio como texto suelto.
- **Grupos en la línea con su sangría**: un grupo que Word coloca en la línea del texto empieza donde empieza su párrafo, con la sangría que tenga.
- **Saltos de sección continuos**: un salto de sección «continuo» de Word ya no abre una hoja nueva si la hoja es igual; el documento deja de inflarse (un árbol de 36 secciones pasa de 36 a 13 hojas en mi medición de prueba; en Word son 8). Se lee, se guarda en Word y se conserva en el archivo de Amaranto.

## 1.0.4 · Las rayas y formas libres vuelven a Word, grupos girados y formas en la línea

- **Las rayas y formas libres se guardan en Word**: las rayas separadoras, los fondos de hoja y los marcos del cuerpo del documento ya no se pierden al exportar a .docx; vuelven con su color, tamaño, capa y posición.
- **Grupos de formas girados**: un grupo girado entero en Word gira ahora cada pieza sobre el centro del grupo, y las piezas quedan donde Word las pone (antes quedaban sin girar y daba aviso).
- **Formas en la línea del texto**: círculos, marcos y rectángulos que en Word van dentro de la línea (no flotando) ya se importan, sin el aviso de «Se abrió con cambios».
- **Imágenes medidas desde el borde de la hoja**: las imágenes del cuerpo que Word coloca respecto al borde de la hoja, y no al margen, quedan en su sitio.
- Pruebas nuevas: ida y vuelta de rayas, grupo girado, forma en la línea.

## 1.0.3 · Fondos de página completa de borde a borde

- **Fondos a hoja completa**: un rectángulo o una imagen detrás del texto (el fondo crema del currículum de Kristi) ya cubre la hoja de borde a borde; antes se quedaba dentro de los márgenes y dejaba franjas blancas.
- **Posición desde el borde de la hoja**: las formas del cuerpo que Word mide desde el borde de la hoja (no desde el margen) se colocan donde Word las pone.
- **Imágenes sueltas con todo el ancho**: las imágenes detrás o delante del texto pueden llegar hasta los bordes de la hoja y ya no se encogen al ancho del texto.
- Prueba nueva en el motor de maquetación para este caso.

## 1.0.2 · Logotipos y fondos en encabezados, líneas separadoras y espaciado contextual

- **Logotipos y fondos en encabezados y pies**: las imágenes de los encabezados y pies de Word (logotipos, fondos de página completa con degradado) ahora se importan como adornos de página y se pueden mover, cambiar de tamaño y de capa como los demás.
- **Se guardan en Word**: al exportar a .docx esas imágenes vuelven al encabezado con su recorte, giro y capa.
- **Líneas separadoras**: las rayas horizontales de las plantillas de currículum (conectores rectos de Word) ya no se pierden; aparecen como barras del mismo color y grosor.
- **Espaciado contextual**: se respeta «No agregar espacio entre párrafos del mismo estilo» (listas y títulos de las plantillas), así que el texto ya no queda más separado que en Word. Se lee, se guarda en Word y se conserva en el archivo de Amaranto.
- **Posición correcta en el encabezado**: las imágenes ancladas al párrafo dentro de un encabezado o pie se miden desde donde Word las mide, y no quedan corridas hacia abajo.
- **Avisos más precisos**: «Se abrió con cambios» ya no menciona las imágenes de encabezados ni las líneas rectas, que ahora sí se importan.

## 0.101.0 · Editar los adornos de página, guardarlos en Word, permisos y aviso de cierres

- **Editar los adornos de página**: en «Encabezado y pie» aparece la sección «Adornos de página» con la lista de marcos, pestañas y bandas del encabezado y del pie (también de la primera página y de las pares). Se elige uno y se puede mover, hacer más grande o pequeño, cambiar de color, duplicar, subir o bajar de capa y quitar.
- **Se guardan en Word**: al exportar a .docx, los adornos de página se escriben como formas de Word (silueta propia, marco, óvalo, giro y capa) y vuelven iguales al abrir el archivo.
- **Capas**: los adornos de un encabezado se dibujan según su capa, de abajo hacia arriba.
- **Permisos al abrir**: la primera vez que abres Amaranto sale un aviso con botones para permitir el almacenamiento y la instalación de actualizaciones, y dice cuáles ya están dados.
- **Aviso de cierres inesperados**: si la app se cerró por un error, la siguiente vez que la abres muestra el motivo con un botón «Copiar» para poder mandarlo y corregirlo.
- **Seis comandos nuevos del motor** (`pagina.adornoMover`, `adornoTamano`, `adornoColor`, `adornoDuplicar`, `adornoCapa`, `adornoQuitar`), con pruebas.

## 0.100.0 · Marcos y pestañas en los encabezados, VML y títulos con dos grosores

- **Adornos de página**: los marcos, pestañas y bandas que una plantilla de Word pone en el encabezado o el pie (el marco beige de un currículum, por ejemplo) se importan y se dibujan detrás del texto en cada página donde el encabezado se usa, también al exportar a PDF.
- **Primera página distinta**: si la plantilla tiene otro encabezado para la primera página, sus adornos salen solo ahí.
- **Formas VML**: las formas del formato antiguo de Word (marcos con agujero, pestañas, grupos) se leen, con sus trazos, rellenos, giros y volteos.
- **Marcos de Word modernos**: la forma «marco» con su grosor propio se importa como figura editable.
- **Colocación sobre la hoja**: las formas centradas, a la derecha o abajo respecto a la hoja o a los márgenes quedan donde las puso Word.
- **Títulos con línea gruesa arriba y fina abajo**: el borde de un párrafo guarda un grosor distinto para el lado de abajo, y se dibuja así.
- **Sin avisos de más**: un cuadro de texto vacío dentro de un adorno ya no genera el aviso de «cuadros de texto en encabezados».
- **Formato de documento 34**: guarda los adornos y el lado de abajo; los documentos anteriores se abren igual.

## 0.99.0 · Formas de Word giradas, sueltas y con arcos, con lector propio

- **Lector de siluetas propio**: la lectura de las formas libres de Word (trazos, curvas y colocación en grupos) se reescribió desde cero siguiendo la especificación pública del formato, en archivos nuevos de Amaranto.
- **Formas giradas**: una forma o un icono girado en Word, a cualquier ángulo, se importa girado sobre su centro, y los cuartos de vuelta conservan su posición.
- **Arcos**: los tramos curvos de tipo arco (medias lunas, semicírculos, óvalos recortados) ya se trazan en vez de quedar sin ese tramo.
- **Formas sueltas**: una forma de Word que no va dentro de un grupo se importa, detrás o delante del texto según su anclaje.
- **Iconos girados dentro de grupos**: un icono o imagen de un grupo también conserva su giro.
- **Aviso claro de grupos girados**: si el grupo entero está girado, Amaranto lo cuenta en los cambios al abrir en lugar de colocarlo mal sin avisar.

## 0.98.3 · El texto de contacto de la plantilla de Word se acerca a su píldora

- **El párrafo que sostiene un grupo de formas conserva su línea**: en Word, el párrafo donde se anclan los banners y las píldoras ocupa una línea y empuja la tabla hacia abajo. Amaranto la descartaba y el texto de contacto quedaba más arriba que su píldora; ahora se conserva vacía.
- **Sin líneas de más al guardar**: solo se conserva para grupos importados de Word, así que guardar y abrir no añade párrafos vacíos.

## 0.98.2 · La foto redonda de la plantilla de Word y una lectura sin puntos de más

- **Foto en círculo**: una imagen que en Word tiene forma de óvalo (las fotos de perfil de los currículums) se importa recortada en óvalo, y redonda si es cuadrada.
- **Se ve igual en pantalla y en PDF**: el recorte en óvalo se usa al dibujar la hoja y al exportar a PDF.
- **Se guarda como óvalo en Word**: al guardar como Word, la foto conserva su forma redonda.
- **Sin puntos de selección en «Solo lectura»**: ya no aparecen los puntos de arrastre de imágenes ni de tablas cuando solo estás leyendo.
- **Formato de documento 33**: guarda si una foto es redonda; los documentos anteriores se abren igual.
- **Fotos en grupos**: una foto de un grupo de Word también conserva su forma de óvalo.

## 0.98.1 · La plantilla de currículum de Word cabe en una hoja y sin cajas de más

- **Celdas combinadas en vertical bien repartidas**: el contenido de una celda que abarca varias filas ya no estira solo la primera. Reparte su alto entre todas las filas que cubre y solo crece la última si hace falta. Tu plantilla de currículum pasa de varias páginas a una.
- **Las combinaciones no se parten**: si una combinación en vertical cabe en una hoja, pasa entera a la página siguiente en vez de quedar cortada.
- **Subrayado de título**: el borde de un párrafo que solo tiene el lado de abajo se dibuja como una línea y no como una caja alrededor del nombre.
- **Se guarda y se lee en Word**: al guardar como Word solo se escriben los lados que de verdad tienen borde.
- **Formato de documento 32**: guarda qué lados tiene el marco de un párrafo; los documentos anteriores se abren igual.

## 0.98.0 · Las plantillas de Word con banners y píldoras de color ya se ven

- **Formas libres de Word**: los banners de color, las píldoras de contacto y los iconos de las plantillas de currículum (grupos de formas) se abren y se dibujan con su forma y su color de tema.
- **Colocadas desde la hoja**: las formas que Word pone respecto al borde de arriba de la página quedan en su sitio, detrás del texto.
- **Se acabó el óvalo blanco**: un grupo del tamaño de la hoja ya no estira un icono pequeño por toda la página.
- **Se conservan al guardar**: el formato interno sube a la versión 31 y sigue leyendo los documentos anteriores.
- **Se dibujan en vectores**: las formas libres no necesitan imagen detrás, así que se ven nítidas a cualquier zoom y salen igual en el PDF.
- **Al guardar como Word no sobra texto**: las formas libres importadas ya no dejan líneas «[Imagen: forma-libre]» en el archivo.

## 0.97.0 · Tablas con esquinas redondeadas y más formas con punto amarillo

- **Esquinas redondeadas de tabla**: en la pestaña Tabla, sección «Esquinas», elige Rectas, Suaves, Medias, Redondas o Muy redondas. Solo se redondean las cuatro esquinas de fuera de la tabla.
- **Ajuste fino con Menos y Más**: cada toque cambia el radio unos 1,3 mm, hasta unos 12,7 mm.
- **El fondo y los bordes siguen la curva**: el color de relleno de las celdas de las esquinas se recorta a la curva y los bordes se dibujan con un arco en cada esquina.
- **También en el PDF**: al exportar, las esquinas redondeadas salen igual que en la hoja.
- **Seis formas más con punto amarillo**: marco, bisel, anillo, arco grueso, cubo y esquina doblada. Arrastra el punto para cambiar su grosor o profundidad, o usa − y + en «Estilo de la forma».
- **Formato de documento 30**: guarda el radio de las esquinas de la tabla; los documentos anteriores se abren igual que antes.

## 0.96.0 · Puntos amarillos en las formas y degradados de hasta cinco colores

- **Punto amarillo en las formas**: al tocar una forma con esquinas o puntas ajustables (rectángulo redondeado, esquinas cortadas, estrellas…) aparece un punto amarillo. Arrástralo y ves cómo cambian en vivo; al soltar se guarda.
- **Degradados de hasta cinco colores**: además del primero y el último, puedes añadir hasta tres colores intermedios repartidos a partes iguales, o quitar el último.
- **Degradado radial**: elige «Lineal» o «Radial»; el radial parte del centro de la forma hacia fuera.
- **Seis degradados nuevos**: Arcoíris, Trópico, Crepúsculo, Hielo, Brillo radial y Esfera radial (ya son 14 en total).
- **Invertir los colores** del degradado con un toque.
- **Dirección libre**: además de las ocho direcciones de siempre, «Girar −15°» y «Girar +15°» para cualquier ángulo.
- **Ajuste fino con botones**: en «Estilo de la forma», − y + cambian esquinas o puntas de 5 en 5 % y «Restablecer» vuelve al valor de siempre.
- **El ajuste se guarda en el documento** (también en Word dentro de Amaranto) y los documentos anteriores se abren igual que antes.

## 0.95.0 · Los iconos de tu hoja, y ahora sí siguen al color de acento

- **Los siete iconos de tu hoja, tal cual**: coral, ámbar, verde, celeste, índigo, morado y rosa. Cada color de acento usa su propio dibujo en vez de uno solo con el tono girado, así que los degradados y las hojas se ven como en el diseño.
- **El icono sigue al color de acento de forma fiable**: al elegir un color en Ajustes → Apariencia, el icono del lanzador pasa a ese color, en claro u oscuro según el tema.
- **Sin icono que desaparece**: primero se activa el icono nuevo y después se apagan los anteriores, así el acceso de la pantalla de inicio no se pierde mientras cambia.
- **Reintento automático**: si tu lanzador no refrescó el icono la primera vez, Amaranto lo vuelve a pedir la siguiente vez que sales de la app.
- **Fondo del icono sin halos**: el fondo del icono adaptable prolonga los colores de dentro del cuadrado hacia fuera, así que no queda un marco pálido alrededor con las máscaras redondas de Android.
- **Silueta de Android 13 más limpia**: la A con la hoja, de una sola tinta, ya no lleva manchas de grano.
- **Sin rastro de los iconos anteriores**: se borra el dibujo maestro rosa de antes y se rehacen los logos de «Acerca de», el icono del README y la hoja `docs/portada/iconos.png` con los nuevos.

## 0.94.0 · Un icono minimalista: la A con una hoja

- **Icono minimalista nuevo**: una A blanca con una hoja de amaranto dentro, sobre un cuadrado redondeado con degradado. Sin brillos ni adornos, como el resto de la interfaz.
- **Cambia de color con tu tema**: rojo, naranja, verde, celeste, índigo, morado y rosa. Al elegir el color en Ajustes → Apariencia, el icono del lanzador toma ese color.
- **Claro y oscuro**: cada color tiene su variante oscura, más profunda, que se activa con el modo oscuro de la app.
- **Icono con tema de Android 13 o posterior**: la silueta es la A con la hoja recortada, de una sola tinta, para que el teléfono la pinte con los colores del fondo de pantalla.
- **Logo de «Acerca de»** con el dibujo nuevo y el color de tu acento.
- **README y hoja de iconos**: la portada del repositorio enseña el icono nuevo, y `docs/portada/iconos.png` junta las 14 variantes.

## 0.93.0 · Icono más limpio y logo que cambia de color

- **Otro dibujo para el icono**: más aire alrededor y un vidrio más limpio, para que la flor, la A y la pluma se lean bien incluso en el tamaño pequeño del lanzador y no se corten con ninguna forma de icono (círculo, cuadrado redondeado o gota).
- **Los 14 iconos, rehechos**: los siete colores en claro y en oscuro, a partir del dibujo nuevo.
- **Silueta de Android 13 rehecha**: el icono con tema ya no arrastra el borde brillante del vidrio; queda la A, la hoja, la flor y la pluma.
- **El logo de «Acerca de» cambia de color** con el acento que eliges, igual que el icono del lanzador.
- **README con el icono**: la portada del repositorio enseña el icono nuevo.
- **Hoja de iconos** en `docs/portada/iconos.png` con las 14 variantes, y la herramienta `tools/generar_iconos.py` que las produce a partir de un solo dibujo.

## 0.92.0 · El icono nuevo de Amaranto, en cada color y en claro y oscuro

- **Icono nuevo**: la A con la flor, la hoja y la pluma, reemplaza al icono anterior.
- **Un icono por color**: rojo, naranja, verde, celeste, violeta, morado y rosa. Cambia solo al elegir el color en Ajustes → Apariencia (o el más parecido al color dinámico de tu teléfono).
- **Claro y oscuro**: en modo oscuro el icono se vuelve más profundo, y vuelve al claro cuando cambias de modo. Sigue al tema de la app, sea el del sistema o el que elijas.
- **Icono con tema de Android 13 o posterior**: si tu teléfono colorea los iconos con el fondo de pantalla, Amaranto aporta una silueta propia de la A, la flor, la hoja y la pluma.
- **Logo en «Acerca de»**: la pantalla muestra el icono junto al nombre y la versión.
- **Cómo colaborar**: el repositorio tiene ahora `CONTRIBUTING.md`, que ahora aclara que los cambios entran solo por pull request y con la aprobación del autor, y `docs/PUBLICACION.md`, con el texto para presentar la app en un grupo.

## 0.91.0 · Degradados, sombras y texto dentro de las formas

- **Degradados en las formas**: ocho listos para usar (Atardecer, Océano, Bosque, Amaranto, Oro, Metal, Aurora y Fuego) desde **Degradado y texto** en la cinta de la forma.
- **Segundo color propio**: elige cualquier color como final del degradado, con transparencia si quieres. El primer color sigue siendo el relleno de siempre.
- **Dirección del degradado**: ocho direcciones, de izquierda a derecha, en diagonal, de arriba abajo, etc. El color llega justo a los bordes de la forma, sea ancha o alta.
- **Contorno continuo, con guiones o con puntos**.
- **Sombra suave** abajo a la derecha, que acompaña a la forma cuando la cambias de tamaño o de lugar.
- **Texto dentro de la forma**: escribe un rótulo y se centra en el interior de la forma (en un rombo o un triángulo, en la zona donde cabe), con la letra más grande que quepa y en negro o blanco según lo oscuro que sea el relleno. También puedes fijar su color.
- Todo esto sirve igual para las formas nuevas: elige el estilo antes de insertar y la siguiente forma lo usa.

## 0.90.0 · Galería de más de cien formas y propiedades con medidas reales

- **Galería de formas**: más de cien formas, cada una dibujada en su casilla y repartidas por grupos: líneas y conectores, rectángulos, formas básicas, flechas de bloque, diagrama de flujo, cintas y estrellas, y llamadas. Se abre desde **Insertar → Formas → Galería de formas**.
- **Formas nuevas**: círculo, cuadrado, polígonos de 5 a 12 lados, sector, segmento, lágrima, marco, cilindro, cubo, anillo, prohibido, corazón, rayo, sol, luna, nube, corchetes y llaves, estrellas de 4 a 32 puntas, explosión, ondas, cintas y llamadas de globo, óvalo y nube.
- **Propiedades de la forma**: al tocar de nuevo una forma ya seleccionada (o con **Medidas** en su menú) se abre una ventana que dice lo que mide en la vida real. En un círculo: diámetro, radio, circunferencia y área. En las demás: ancho, alto, perímetro y área.
- **Tamaño exacto en centímetros**: escribe el ancho y el alto, o solo el diámetro en un círculo, con la opción de mantener las proporciones. Hay medidas rápidas de 1 a 10 cm y atajos para volver un óvalo círculo o un rectángulo cuadrado.
- **Insertar ya con su medida**: antes de elegir la forma puedes escoger el ancho con que nace, por ejemplo un círculo de 4 cm de diámetro listo para imprimir.
- **Cambiar de forma**: con una forma puesta, **Cambiar de forma** la sustituye por otra de la galería sin perder su tamaño, su color ni su lugar.
- **Hueco real en las formas**: el marco, el anillo y la carita se rellenan con hueco, sin tapar lo que hay detrás.

## 0.89.0 · Archivos de otras apps protegidos, temas de color y datos de Excel

- **Tu archivo original, a salvo**: cuando abres un documento desde otra app (Google Drive, Archivos, WhatsApp…), Amaranto guarda su propia copia en tu lista y lo muestra en solo lectura. El archivo original nunca se modifica.
- **Editar la copia, con aviso**: al pulsar **Editar** en un documento que vino de otra app, Amaranto te explica que vas a trabajar sobre su copia y te pide confirmación. Con **Ahora no** sigues leyendo.
- **Etiqueta en la lista**: los documentos que vinieron de otra app y siguen protegidos dicen «De otra app, protegido».
- **8 temas de color**: azul, amaranto, océano, bosque, atardecer, violeta, dorado y grafito. Un toque cambia el color de título, subtítulo y encabezados 1 a 3 de todo el documento, y se puede deshacer.
- **3 juegos de estilos nuevos**: Moderno, Académico y Cálido, cada uno con su tipo de letra y color.
- **Datos desde Excel**: combinar correspondencia, etiquetas y sobres ahora aceptan libros `.xlsx` además de `.csv`. Se lee la primera hoja; la primera fila son los nombres de columna. Fechas, horas, números, valores Sí/No y resultados de fórmulas salen legibles.
- **Avisos claros con Excel**: un `.xls` antiguo o protegido con contraseña dice que hay que guardarlo como `.xlsx` o `.csv`.

## 0.88.0 · Abrir documentos .doc antiguos de Word

- **Abrir .doc de Word 97 a 2003**: desde **Abrir** puedes elegir un `.doc` antiguo, y también «Abrir con Amaranto» desde otra app. Se convierte en un documento de Amaranto en tu lista; el archivo original no se toca. También sirve para compararlo con otro documento.
- **El texto llega completo**: acentos, eñes, símbolos y emojis, y también documentos guardados por partes (guardado rápido de Word).
- **Formato de letra**: negrita, cursiva, subrayado, tachado, versalitas y mayúsculas, subíndice y superíndice, tamaño, color, resaltado, espacio entre letras y tipo de letra.
- **Formato de párrafo**: títulos del 1 al 9, título y subtítulo, alineación, sangrías, espacio antes y después, interlineado, saltos de página y «mantener con el siguiente».
- **Tablas**: filas, celdas y anchos de columna, y las filas con menos celdas se completan para que la tabla cuadre. Las celdas combinadas no se conservan.
- **Hoja por sección**: tamaño de papel, orientación apaisada, márgenes y columnas de cada sección.
- **Enlaces**: los de páginas web y correos conservan su destino.
- **Avisos claros**: si el .doc trae imágenes, formas, listas, encabezados, pies o notas, la app dice qué no se importó. Un .doc con contraseña o de Word 6/95 da un mensaje que explica qué hacer.

## 0.87.0 · Combinar correspondencia, etiquetas y sobres

- **Combinar correspondencia**: en **Opciones → Combinar correspondencia** (o buscando «correspondencia» en «¿Qué quieres hacer?») escribes el documento una vez con campos como «Nombre» y lo repites con los datos de cada persona. El documento abierto es la plantilla y no cambia: el resultado se guarda como un documento nuevo en tu lista.
- **Datos desde un archivo .csv**: lee comas, punto y coma, tabuladores y barras verticales (lo detecta solo), datos entre comillas con comas o saltos de línea, y archivos de Excel en español (Windows-1252). La primera fila son los nombres de las columnas. Lee hasta 5 000 registros.
- **Campos en el texto**: un toque en el nombre de la columna escribe «Columna» en el cursor con el formato con que escribes. Funcionan también en tablas, encabezados y pies, y conservan negrita, tamaño y color. Además: «Nombre:mayusculas», «Nombre:minusculas», «Nombre:titulo» (respeta de, del, la…) y «Nombre|texto» para poner ese texto si el dato está vacío.
- **Vista previa**: ves el texto del registro elegido ya combinado y pasas de uno a otro antes de crear nada. Avisa de los campos que no están en los datos.
- **Cartas, etiquetas y sobres**: **cartas** (una copia por registro, cada una en su página), **etiquetas** (seis distribuciones, de 6 a 30 por hoja, en papel Carta o A4, con la opción de empezar en la etiqueta que quieras para aprovechar una hoja ya usada) y **sobres** (DL, C5, C6 y N.º 10, con remitente arriba a la izquierda y destinatario hacia el centro).
- **Elegir registros**: escribe «1-5, 8» para combinar solo esos; vacío son todos.
- **Se abre en Word**: las etiquetas son una tabla sin bordes y los sobres una hoja apaisada del tamaño del sobre, así que el .docx se abre igual en Word.

## 0.86.0 · Ratón completo, Cmd en Mac y copia de recuperación

- **La hoja se desplaza sola al seleccionar con el ratón**: si arrastras para seleccionar y llevas el puntero al borde de arriba o de abajo, la hoja sigue avanzando aunque el ratón esté quieto, y la selección crece con ella.
- **Menú de la hoja con clic derecho**: fuera del texto (márgenes o espacios vacíos), el clic derecho abre **Hoja**, con orientación, márgenes, fondo de la hoja y salto de página. En un documento abierto solo para leer no aparece.
- **Cmd en el teclado de Mac**: la tecla Cmd funciona igual que Ctrl en todos los atajos, y con la rueda del ratón acerca y aleja la hoja.
- **El fondo de la hoja viaja a Word**: el papel rayado, cuadriculado, de puntos o milimétrico se guarda en el .docx como propiedad propia de Amaranto y vuelve al abrirlo aquí. Word lo conserva sin mostrarlo.
- **Copia de recuperación con «Guardar a mano»**: al pasar la app a segundo plano con cambios sin guardar, se deja una copia aparte. Si Android cierra la app, al abrir el documento se ofrece **Recuperar** o **Descartar**. Guardar, «No guardar» o descartar la borran.
- **Prueba del giro de pantalla**: el recorrido automático en el emulador gira el teléfono y comprueba que el documento no vuelve a solo lectura (el fallo de la 0.85.1).
- **Hoja de ruta al día**: se marcaron las funciones que ya estaban hechas (listas multinivel, referencias cruzadas, índice analítico, reglas y más formas).

## 0.85.1 · Girar el teléfono ya no bloquea la edición



## 0.85.0 · Clic derecho y selección con el ratón

- **Clic derecho**: sobre el texto abre el menú de texto (copiar, cortar, pegar, seleccionar todo y formato); sobre una imagen o figura la selecciona y abre su menú de objeto (mover, capas, alinear y ajuste). Si haces clic derecho dentro de una selección, esta se conserva.
- **Arrastrar para seleccionar**: con el ratón, pulsa el botón izquierdo sobre el texto y arrastra; la selección sigue al puntero y, al soltar, aparece el menú de texto. Sobre una imagen o fuera del texto, arrastrar sigue desplazando la hoja.
- **Puntero de texto**: sobre la hoja, el puntero del ratón es el de texto.
- **Sin pulsación larga con el ratón**: mantener el botón quieto ya no selecciona una palabra por sorpresa.
- **Guía de atajos al día**: Ajustes → Atajos de teclado explica el arrastre y el clic derecho.

## 0.84.0 · Atajos de teclado y ratón

- **Atajos de teclado** en **Ajustes**: la lista está dividida en General, Edición, Formato, Párrafo, Moverse y seleccionar, Vista y Ratón. Cada atajo tiene sus teclas dibujadas y un cuadro con su imagen.
- **Detalle de cada atajo**: al tocarlo se abre otra pantalla con qué hace, cómo funciona paso a paso, un consejo útil y sus variaciones.
- **Atajos nuevos**: Ctrl+Intro inserta un salto de página, Ctrl+P imprime y Ctrl con + o − acerca y aleja la hoja (Ctrl+0 vuelve al tamaño real).
- **Rueda del ratón**: con un ratón conectado, la rueda desplaza la hoja y, con Ctrl pulsado, hace zoom alrededor del puntero.
- La guía solo incluye atajos que la app entiende de verdad.

## 0.83.0 · El teléfono en horizontal, fondos de hoja y guardar a mano

- **Teléfono en horizontal**: el panel de Navegación ya no ocupa un tercio de la pantalla. Flota sobre la hoja: se abre con el botón de la barra o deslizando desde el borde, y se cierra deslizándolo hacia el borde, tocando fuera o eligiendo un título.
- **Panel a izquierda o derecha**: el botón de las dos flechas del panel lo cambia de lado y la elección se recuerda. También sirve en pantallas anchas, donde el panel queda fijo.
- **Más hoja al escribir**: en horizontal la barra superior es más delgada y, con el teclado abierto, se oculta junto con el panel para que se vea el texto. El modo enfoque sigue ocultando todo.
- **Estilo de fondo de la hoja**: papel liso, rayado, cuadriculado, de puntos o milimétrico, en **Disposición**. Se guarda en el documento, se ve en pantalla y sale en el PDF y en las imágenes.
- **Guardar a mano**: en **Ajustes → Edición**. Con el interruptor puesto, el documento no se escribe mientras editas: se guarda con «Guardar ahora» (menú ⋮) o Ctrl+S, o con «Guardar» al salir. «No guardar» no deja rastro.
- **Aviso al volver**: con guardado a mano, al regresar a la app se recuerda si quedaron cambios sin guardar.

## 0.82.0 · Abrir para leer, guardar al salir

- **Solo lectura al abrir**: un documento que ya existe se abre para leer, sin teclado ni herramientas. Toca **Editar** para escribir o **Leer** para el modo lectura. Los documentos recién creados se abren listos para escribir.
- **Aviso al salir**: si cambiaste algo, al volver atrás pregunta «Se realizaron modificaciones en el documento antes de salir. ¿Desea guardarlas?» con Guardar, No guardar y Cancelar. «No guardar» devuelve el documento a como estaba al empezar a editar.
- **Sugerido a tu gusto**: el menú de la tarjeta permite abrirlo, fijar un documento como sugerido, dejar de fijarlo o quitarlo de Inicio (se vuelve a mostrar desde el menú).
- **Accesos rápidos en Inicio**: En blanco, Abrir Word, Favoritos y Plantillas, en lugar de repetir las plantillas que ya tiene su pestaña.
- **Ocho recientes** en Inicio en vez de cinco.
- La barra superior dice «Solo lectura» mientras no editas.

## 0.81.0 · Hojas a tu manera

- **Insertar nueva hoja** (pestaña Disposición): eliges antes la orientación, el papel y el lugar (después de la actual, al final o antes) y luego la insertas.
- **Reorganizar hojas**: lista de las hojas del documento; toca una para ir a ella y sube o baja la que estés viendo.
- **Configurar hoja**: márgenes, orientación y papel de la hoja activa, con "Solo esta hoja" o "Todo el documento" y el botón "Aplicar cambios".
- **Restablecer valores predeterminados**: carta, vertical y márgenes normales.

Una hoja es una sección: abre una página nueva y puede tener su propio papel. Si su texto no cabe, sigue en la página siguiente.

## 0.80.0 · Papel cuadriculado impreso

- **Imprimir la cuadrícula** (pestaña Vista): sale en el papel al imprimir, en el PDF y en las imágenes de página, detrás del texto.
- **Mismos cuadros que en pantalla**: 1 mm (milimétrico), 0,25, 0,5 o 1 cm, con una línea más fuerte cada centímetro.
- **Color a elegir**: gris de cuaderno, azul o verde.
- La cuadrícula de pantalla y la impresa se controlan por separado: puedes imprimirla sin verla, o verla sin imprimirla.
- También está en el buscador de funciones.

## 0.79.0 · El escáner encuentra la hoja

- **Escáner que recorta**: al escanear, si se distingue la hoja sobre la mesa, se quitan los bordes que sobran.
- **Detectar la hoja** en cualquier foto: en Figura, Medidas en centímetros, "Detectar y recortar la hoja".
- **Regla con números**: cada centímetro lleva su número cuando el zoom deja espacio.
- La hoja de medidas avisa que las figuras no se recortan, y el ángulo de giro tiene su propio campo.

## 0.78.0 · Regla y fotos a su medida

- **Regla en centímetros** (pestaña Vista): marcas en el borde de arriba y de la izquierda de cada hoja, más largas cada centímetro y cada 5.
- **Ajustar al ancho**: una imagen al ancho de todo el texto, a la mitad o a un tercio, sin deformarla.
- **Fotos impresas**: 10×15, 13×18, 9×13 y tamaño carné; recorta el centro y deja la medida exacta.
- **Ángulo exacto**: escribe los grados a los que quieres la imagen.
- La regla también aparece en el buscador de funciones.

## 0.77.0 · Medidas reales para tus imágenes

- **Medidas en centímetros** (pestaña Figura, con una foto seleccionada): una hoja donde escribes cuánto quitar por la izquierda, derecha, arriba y abajo, y la foto se recorta justo eso.
- **Tamaño exacto**: ancho y alto de la imagen en centímetros.
- **Recortar a una proporción**: 1:1, 4:3, 3:4, 16:9 o 3:2, dejando el centro de la foto.
- **Quitar el recorte**: devuelve la foto entera con la misma escala.
- **Cuadrícula a tu medida**: cada cuadro puede medir 0,25, 0,5 o 1 cm en la hoja a tamaño real.
- **Línea fuerte cada centímetro** en la cuadrícula, para contar medidas de un vistazo.

## 0.76.1 · Iconos que sí dicen lo que hacen



## 0.76.0 · Más formas y ecuaciones más completas

- **Seis formas nuevas**, en Insertar › Formas: rombo, pentágono, hexágono, estrella, cruz y flecha doble. Se les cambia color, relleno y grosor como a las demás.
- **Teclado de signos en las ecuaciones**: π, √, ∑, ∫, ∞, ±, ≤, ≥, ≠, letras griegas y más, con un toque.
- **Fracciones comunes**: escribe `1/2` o `3/4` y salen ½ y ¾.
- **Más palabras**: `grados`, `flecha`, `aprox`, `paratodo`, `existe`, `union`, `angulo`…

## 0.75.0 · Escanear, ecuaciones y márgenes de libro

- **Escanear documento**, en Insertar › Imagen: toma la foto de una hoja y entra en blanco y negro, con más contraste.
- **Ecuaciones**, en Insertar › Ecuación: escribe `x^2`, `sqrt`, `pi` o `<=` y se convierte en sus signos.
- **Márgenes simétricos**, en Disposición: en las hojas pares se intercambian el margen izquierdo y el derecho, como en un libro. Se guarda en Word.
- **Párrafos de derecha a izquierda**, en Inicio, para árabe o hebreo. Se guarda en Word.
- **La pantalla no se apaga** mientras estás en modo lectura.

## 0.74.2 · Opciones en vertical



## 0.74.1 · El panel de herramientas ya no brinca



## 0.74.0 · Dibujar a mano

En **Insertar › Dibujar a mano**:

- **Pluma** para escribir o dibujar con el dedo.
- **Marcatextos** semitransparente.
- **Línea recta** para subrayar o trazar derecho.
- **Borrador**, que quita el trazo que toques.
- **Ocho colores y tres grosores**.
- **Deshacer y rehacer** trazos, y **Mover hoja** para desplazarte sin rayar.

Al tocar **Listo**, el dibujo queda como imagen delante del texto: se puede mover, cambiar de tamaño y se guarda en Word.

## 0.73.0 · Leer en voz alta, revisión más cómoda y buscador de funciones

- **Leer en voz alta**, en Revisar: desde el principio o desde el cursor, a tres velocidades, con la voz de tu teléfono.
- **Mostrar para revisión**: mira el documento sin cambios marcados o en su versión original, sin modificarlo. Con Atrás vuelves a editar.
- **Cambio anterior y siguiente**, en Revisar.
- **Comentario anterior y siguiente**, en Revisar.
- **Una página**: en Vista › Zoom, para ver la hoja entera.
- **Buscador de funciones**: el botón de arriba abre «¿Qué quieres hacer?»; escribe «márgenes» o «negrita» y toca la función.

## 0.72.0 · Grupos, panel de selección, cuadrícula e iconos en los menús

- **Iconos en los menús**: cada opción de Inicio, Insertar, Diseño y Disposición lleva delante un dibujo para reconocerla de un vistazo.
- **Agrupar y desagrupar**: las imágenes y figuras sueltas (delante o detrás del texto) se pueden agrupar y entonces se mueven juntas. Está en Vista › Panel de selección › Agrupar o desagrupar.
- **Panel de selección**: en Vista, una lista con todas las imágenes, figuras, tablas y cuadros de texto; toca uno para ir a él.
- **Márgenes internos de tabla**: ninguno, estrechos, normales o amplios, en la pestaña Tabla. Se guardan en el Word.
- **Texto alternativo** para tablas, imágenes y figuras, en las pestañas Tabla y Figura.
- **Cuadrícula** de medio centímetro sobre la hoja, en Vista. No se imprime ni se guarda.
- **La hoja se desplaza sola** al arrastrar una tabla o una imagen con texto alrededor hasta el borde de arriba o de abajo.
- Arreglo: una tabla con texto alrededor ya no pierde ese ajuste al añadir filas o columnas o cambiarle el tamaño.

## 0.71.0 · Mover tablas y cuadros de texto con el dedo

- **Mover tablas y cuadros de texto arrastrándolos**: toca dentro de la tabla y arrastra el cuadrito con una cruz que aparece en su esquina superior izquierda.
- El **texto se acomoda en vivo** mientras arrastras: la tabla pasa delante del párrafo que tienes bajo el dedo.
- Llevada **a la izquierda o a la derecha** queda de ese lado con el texto alrededor (si es lo bastante estrecha); **al centro** queda sola entre párrafos.
- Todo el movimiento es **un solo paso de deshacer**, y un segundo dedo lo cancela.

## 0.70.0 · Orden de los objetos como en Word y LibreOffice

- Las imágenes y figuras sueltas forman **una sola pila con el texto en medio**, como en Word, LibreOffice y WordCraft: lo que queda por debajo del texto está detrás y lo que queda por encima, delante.
- **Traer al frente**: la deja encima de todo. **Enviar atrás**: debajo de todo, también del texto y de las demás imágenes.
- **Subir una capa** y **Bajar una capa** dan un solo escalón y pueden cruzar el texto: bajar la imagen de más abajo de las de delante la pasa detrás del texto, y subir la de más arriba de las de detrás la pasa delante.
- El orden vale para todo el documento, también para las imágenes dentro de tablas.

## 0.69.1 · La imagen detrás del texto queda de verdad detrás



## 0.69.0 · Mover libremente las imágenes dentro de una tabla

- Una imagen dentro de una celda de tabla ya se puede mover libremente: selecciónala, pulsa **Mover libremente** en el menú de arriba y arrástrala adonde quieras de la hoja.
- Mientras la mueves, el menú cambia a **Dejar aquí**, **Alinear** y **Más**; **Dejar aquí** la deja donde está y cierra el menú.
- Una imagen que flota (delante o detrás del texto) dentro de una celda ya no estira la fila: conserva su tamaño y solo se dibuja desplazada.

## 0.68.1 · Arreglo al poner texto alrededor de una imagen

- Nuevo recorrido automático (`tools/recorrido_en_emulador.py`, flujo «Recorrido en emulador»): crea un documento, escribe, inserta una imagen, cambia su ajuste, la mueve, deshace y reabre, guardando capturas, el texto visible y el registro de Android de cada paso.

## 0.68.0 · Texto estrecho que sigue la figura

- Con el ajuste «Estrecho», el texto ahora sigue el contorno de un óvalo o de un triángulo: se acerca a la figura donde ella se afina y se aparta donde es más ancha.
- Funciona con la figura a la izquierda o a la derecha.
- Con «Cuadrado», o con una figura rectangular o una foto, todo sigue igual que antes.

## 0.67.1 · Pruebas del arrastre de objetos

- Las cuentas del arrastre de objetos (cuánto se estira el contorno al pasar del borde de la hoja, a qué lado queda una imagen al soltarla y qué tamaño cabe) pasaron a un lugar propio y ahora tienen pruebas automáticas.
- Un arreglo pequeño: al agrandar un objeto flotante junto al borde de la hoja, el tamaño que cabe ya no puede salir negativo.
- Es el primer paso para probar el lienzo del editor, que hasta ahora no tenía pruebas.

## 0.67.0 · APK más pequeño y rápido con R8

- El APK de lanzamiento ahora se reduce y se optimiza con R8: quita el código y los recursos que no se usan, por lo que pesa menos y la app abre antes.
- Es el mismo programa: no cambia nada de lo que ves ni de cómo se usa.
- El CI sigue probando el APK firmado en un teléfono virtual (abrir, escribir, guardar, Word y PDF) antes de publicarlo.
- El mapa de nombres (`mapping.txt`) queda guardado con el registro de cada compilación, para poder leer los errores del APK de lanzamiento.

## 0.66.0 · Las imágenes sueltas ya no se salen por abajo de la hoja

- Una imagen o figura detrás o delante del texto ya no puede quedar por debajo del borde de la hoja, venga su posición de donde venga: del dedo, de un documento de Word o de un cambio de tamaño u orientación de la hoja.
- Hasta ahora ese tope solo existía al arrastrar con el dedo y por los lados; ahora lo pone el motor de maquetación, una sola vez, para todos los casos.
- Si una imagen es más alta que la hoja, queda pegada arriba en vez de salirse.

## 0.65.0 · Imágenes con texto alrededor que se acomodan al arrastrar

- Una imagen o figura con ajuste de texto «cuadrado», «estrecho» o «arriba y abajo» ya no se suelta delante del texto al arrastrarla: se vuelve a anclar, como en Office.
- Mientras la arrastras, el texto se reacomoda en vivo alrededor de su nuevo sitio. Un contorno acompaña a tu dedo.
- El lado lo decide dónde la sueltas: en el 40 % izquierdo de la hoja queda a la izquierda, en el 40 % derecho a la derecha y en el centro queda sola entre párrafos.
- El párrafo lo decide el que hay bajo el dedo: la imagen queda justo antes de él.
- Un segundo dedo cancela el movimiento y todo vuelve a su sitio. Soltar es un solo paso de Deshacer.
- Las imágenes detrás o delante del texto se mueven libres, como antes.

## 0.64.0 · Autocorrección de palabras

- Al terminar una palabra (con un espacio o un signo), Amaranto arregla las erratas más comunes: «tambien» pasa a «también», «informacion» a «información», «porfavor» a «por favor».
- Corrige las dos mayúsculas iniciales («TOdo» pasa a «Todo») y deja en mayúscula la primera palabra de cada oración, sin tocar lo que sigue a una abreviatura como «etc.» o «Sr.».
- Respeta las direcciones, los usuarios, las etiquetas y los números: lo que va pegado a «@», «/», «.» o un dígito se deja como está.
- Funciona con el teclado del teléfono y con teclado físico, y sigue el idioma del documento (español o inglés).
- Se activa y desactiva con «Autocorrección» en Ajustes, en Edición.

## 0.63.0 · Panel de la cinta con flecha y objetos elásticos

- El panel de la cinta ahora es un globo: una flecha en su borde de arriba apunta a la pestaña abierta y la sigue si deslizas las pestañas.
- Al arrastrar una figura, imagen o cuadro más allá del borde de la hoja, su contorno se estira con resistencia, como una banda elástica, en vez de salirse sin freno.
- Al soltarlo, el objeto queda dentro de su hoja y el contorno vuelve con rebote al lugar donde quedó.
- Al cambiar el tamaño de un objeto flotante, ya no puede crecer más allá de su hoja: el borde contrario al que arrastras se queda quieto.

## 0.62.0 · Cinta con menús y objetos dentro de la hoja

- La cinta de Inicio, Insertar, Diseño y Disposición ahora es un menú: ves una lista corta de secciones con una flecha «>», tocas una y se abre solo esa, con una flecha para volver. No se quitó ninguna función.
- En Inicio, la fila de alineación y listas queda a mano en el primer nivel.
- Las figuras, imágenes y cuadros ya no se pueden dejar fuera de su hoja: al soltarlos, o al moverlos con las flechas, se quedan dentro de la página.
- «Abrir enlace» avisa si el teléfono no tiene ninguna app para abrirlo.
- Mejoras de color: el avatar y la tarjeta «Sugerido» usan el acento elegido.

## 0.61.1 · Letra capital con Word

- La letra capital ahora viaja con el documento: al guardar en .docx, Word la muestra como letra capital de las líneas que elegiste, y al abrir un .docx con letra capital de Word, Amaranto la conserva.

## 0.61.0 · Versalitas y espaciado entre letras

- Nueva sección **Versalitas y espaciado** en Inicio.
- **Versalitas**: las minúsculas se ven como mayúsculas más pequeñas, sin cambiar lo que escribiste.
- **Espaciado entre letras**: Junto, Normal, Separado o Muy separado, para el texto seleccionado.
- Ambos viajan con el documento a Word y vuelven al abrirlo. Antes, las versalitas de un .docx se perdían con un aviso.

## 0.60.1 · Marca de agua con Word

- La marca de agua («BORRADOR», «CONFIDENCIAL»…) ahora viaja con el documento: al guardar en .docx, Word la muestra en diagonal detrás del texto, y al abrir un .docx con marca de agua de Word, Amaranto la conserva.
- Ya no aparece el aviso de «formas no importadas» por culpa de la marca de agua.

## 0.60.0 · Revisión tocable y cinta con gesto

- En Revisar, la palabra dudosa («Eramos» · párrafo 289) ahora se puede tocar: queda seleccionada en la hoja para verla en su sitio y se resalta en la lista. Después, al tocar una sugerencia, se cambia justo esa palabra.
- Lo mismo con las dudas de gramática.
- La cinta de herramientas responde a un gesto: desliza hacia abajo para recogerla y hacia arriba para abrirla. Si no habías elegido ninguna pestaña, se abre Inicio.
- Con el panel abierto, desliza hacia abajo cuando ya estés arriba del todo para recogerlo.

## 0.59.1 · Cambio de tema sin parpadeo

- Al cambiar de tema o de color de acento, la barra inferior, los chips y los interruptores cambian al mismo tiempo que el fondo, sin quedarse a medias con colores mezclados.
- Seleccionar una pestaña, un chip o un interruptor conserva su animación suave.

## 0.59.0 · Estilo Material con capas y acento

- En el estilo Material, el color de acento ahora cambia de verdad el aspecto: fondo, tarjetas, barra y botones toman el tono elegido, en modo claro y en oscuro.
- Las capas se distinguen: fondo, tarjetas y barra tienen cada una un tono más oscuro que la anterior en modo claro (y más claro en oscuro).
- Los chips de Tema («Oscuro», «Claro», «Automático») se ven igual en modo claro y oscuro, también los que no están seleccionados.
- «Transparencia del vidrio» se oculta en Material, donde no hace nada.
- «AMOLED oscuro» se desactiva con una nota cuando el tema es Claro.

## 0.58.2 · Color dinámico con fondo a juego

- Con **Color dinámico**, el fondo ahora toma el color de tu fondo de pantalla, igual que los botones y la barra. Antes se quedaba morado y chocaba con ellos.

## 0.58.1 · Cambiar de color ya no congela la app

- Al elegir un color de acento la app ya no se congela unos segundos ni se reinicia: el icono del lanzador cambia después, cuando sales de la app.

## 0.58.0 · Temas completos por color de acento

- Al elegir un color de acento cambia todo el aspecto de la app: fondo, superficies, manchas de luz y la tarjeta «Sugerido», no solo los botones.
- Los acentos ahora se llaman Coral, Amarillo dorado, Verde esmeralda, Azul cian, Violeta azul, Orquídea y Rosa frambuesa.
- El modo claro muestra el color vivo; el modo oscuro es una versión más profunda del mismo color. AMOLED sigue siendo negro.
- Las barras del sistema usan iconos claros sobre el fondo de color.

## 0.57.2 · Guiones automáticos con Word

- Los guiones automáticos al final de la línea ahora viajan con el documento: si los activas aquí y guardas en .docx, Word los respeta, y al abrir un .docx que los tiene activados, también se activan en Amaranto.

## 0.57.1 · Ecuaciones y tablas anidadas de Word

- Las ecuaciones de un .docx ahora se leen como texto legible en una línea: «(a+b)/c», «x²», «√(x+1)», «∑_(i=1)^n i», matrices y paréntesis.
- Las tablas dentro de tablas ya no se desparraman: cada fila queda como una línea con las celdas separadas por «|».

## 0.57.0 · Referencias cruzadas

- Nuevo botón **Referencia cruzada** en Insertar › Referencias.
- Elige un título o una leyenda del documento y pon en el cursor su texto («Figura 2», «Resultados») o su número de página («página 5»).
- La referencia es un enlace que lleva al destino.
- Las referencias a leyendas se renumeran solas: si añades una figura antes y «Figura 1» pasa a ser «Figura 2», la referencia se pone al día.

## 0.56.4 · Índice analítico más completo

- Ahora se puede marcar como entrada del índice analítico **cualquier texto**, también un título o un texto que ya es un marcador. Antes la marca chocaba con ellos.
- Las marcas son una anotación propia del texto. Las que hiciste en la 0.56.3 se convierten solas al abrir el documento.
- Al guardar en Word, cada entrada sale como un campo de índice de Word (`XE`), y al abrir un archivo de Word sus entradas se reconocen y entran en el índice.

## 0.56.3 · Índice analítico

- Nuevo **índice analítico** en Insertar › Referencias: selecciona un término y pulsa «Marcar entrada».
- «Índice analítico» lista los términos marcados en orden alfabético (sin distinguir mayúsculas ni acentos), con todas las páginas donde aparecen; cada entrada enlaza a su primera aparición.
- «Quitar entrada» deshace la marca del término donde está el cursor.
- Volver a pulsar «Índice analítico» lo regenera en su sitio, sin duplicarlo.

## 0.56.2 · Índice sin saltos y documento de demostración

- El número de página de cada entrada del índice ya no cae a otra línea cuando coincide con el margen derecho.
- El título «Bibliografía» (y los de los índices y las notas) se queda junto a su primera entrada, sin quedar solo al final de una página.
- Nuevo documento de ejemplo en el repositorio, `docs/demo/Informe-de-demostracion.docx`, hecho con el propio motor: índice, tabla con fórmulas, leyendas, citas, bibliografía, comentario y cambio controlado.

## 0.56.1 · Citas y bibliografía

- Nuevo botón «Citas y bibliografía» en Insertar › Referencias.
- Añade fuentes con autor, título, año y editorial: entran en una lista «Bibliografía» al final del documento, con sangría francesa y ordenada por autor.
- Cita una fuente en el cursor: se escribe «(Apellido, año)» y es un enlace que lleva a la fuente.
- Quita una fuente de la lista; si era la última, desaparece también el título.

## 0.56.0 · Índice de figuras y de tablas

- Nuevo «Índice de figuras» y «Índice de tablas» en Insertar › Referencias: listan las leyendas con su número de página, punteado hasta el margen.
- Cada entrada es un enlace a su leyenda.
- Si ya existe, volver a pulsar el botón lo regenera en su sitio, sin duplicarlo.

## 0.55.3 · Difuminados y esquinas corregidos

- El difuminado del óvalo seleccionado en los filtros de Plantillas ya no se corta en el borde izquierdo.
- La barra superior recupera sus esquinas inferiores redondeadas a ambos lados.

## 0.55.2 · Comparar documentos

- **Comparar documentos.** En «Revisar» → «Comparar documentos» eliges otro archivo (Word, ODT, RTF, HTML o texto) y las diferencias de texto con el que tienes abierto aparecen como cambios controlados: las palabras nuevas, las quitadas y los párrafos añadidos o eliminados. Los aceptas o rechazas como cualquier cambio: si aceptas todo, tu texto queda igual al del otro archivo.
- El archivo con el que comparas no se guarda en tu biblioteca ni se modifica.
- Se puede deshacer la comparación.

## 0.55.1 · Restringir edición y pulsaciones más limpias

- **Restringir edición.** En «Revisar» → «Restringir edición» puedes proteger el documento: se puede leer, buscar y exportar, pero no cambiar. La contraseña es opcional. La protección se guarda con el documento.
- **Pulsación con la forma del botón.** En el estilo Material, al mantener pulsado «Ver todo», los menús, los estilos, el esquema y los círculos de plantillas, la onda ya no ilumina un rectángulo.
- **Sombras sin recortar** en los extremos de la fila de plantillas.
- **Barra superior sin punta** al desplazar: sus esquinas redondeadas ya no asoman en el borde de la pantalla.

## 0.55.0 · Comprobador de accesibilidad

- **Comprobador de accesibilidad.** En «Revisar» → «Accesibilidad» busca lo que dificulta leer el documento con lector de pantalla o con poca vista: imágenes sin texto alternativo, tablas sin fila de encabezado, títulos que se saltan de nivel, documentos largos sin títulos, párrafos vacíos usados como espacio, texto con poco contraste, letra menor de 9 pt, enlaces que dicen «aquí» y celdas combinadas.
- Cada aviso explica cómo arreglarlo y tiene un botón «Ir allí» que lleva al lugar.

## 0.54.4 · Icono del color de acento

- **El icono de la app cambia con tu color.** Hay un icono por cada color de acento (rojo, naranja, verde, celeste, violeta, púrpura y rosa). Al elegir el color en Apariencia, el icono del lanzador lo sigue.
- **Con color dinámico**, se usa el icono del color más parecido al del sistema en ese momento; se actualiza al abrir la app.
- **Interruptor «Icono del color de acento»** en Apariencia para apagarlo (queda el icono violeta de siempre).

## 0.54.3 · Filas de tabla que se parten entre páginas

- **Filas que se parten entre páginas.** Si una fila de tabla no cabe en lo que queda de la hoja, ya no salta entera a la siguiente: se corta entre líneas de texto y sigue arriba en la página de al lado. Una fila más alta que una hoja ya no se sale por abajo.
- Las filas de encabezado se siguen repitiendo en cada página.

## 0.54.2 · Barra superior y plantillas más limpias

- **Sin recuadro al subir.** Al desplazar la pantalla, la barra de arriba ya no deja un recuadro tenue detrás del botón de menú: el vidrio entra en la segunda mitad del desplazamiento y el encabezado grande se apaga antes.
- **Plantillas sin sombras cortadas.** Los círculos de «Plantillas» ya no pierden la sombra por los bordes.

## 0.54.1 · Color de página propio y botones más claros

- **Color de página propio.** En «Diseño» ahora puedes crear tu color con «+» y volver a usar los que ya elegiste, igual que en letra, resaltado y celdas.
- **Contorno en los botones de la cinta.** El botón elegido lleva un borde claro sobre el relleno y los demás uno tenue, así la elección se ve sin depender solo del color.
- **Sombras sin recortar.** Las sombras de las píldoras de la cinta, de las pestañas y de los filtros de la biblioteca ya no se cortan por arriba, abajo ni en los bordes.

## 0.54.0 · Fórmulas y texto a tabla

- **Fórmulas de celda.** En la pestaña «Tabla», botones para sumar, promediar, sacar el máximo, el mínimo o contar las celdas de arriba o de la izquierda. El resultado se escribe en la celda del cursor.
- **Texto a tabla.** Selecciona párrafos y conviértelos en tabla: cada línea es una fila y el tabulador, el punto y coma o la coma parten las columnas.
- **Tabla a texto.** Lo contrario: la tabla vuelve a ser párrafos separados por el carácter que elijas.

## 0.53.5 · Tema claro por defecto y pulsación redondeada

- **Tema claro por defecto.** Quien no haya elegido tema empieza en claro; quien ya eligió uno lo conserva.
- **Mismo color de acento en claro y oscuro.** Con «Color dinámico» activo, el acento salía en un tono distinto en cada modo (café en claro, durazno en oscuro). Ahora es el mismo en los dos.
- **La onda de pulsación sigue la forma del botón.** En el estilo Material, al pulsar una píldora, un botón redondo o una tarjeta, la onda salía como rectángulo; ahora se recorta a la forma visible. Corregido en botones, píldoras de la cinta, selectores de tema y estilo, colores de acento, muestras de color, tarjetas de documentos y barra inferior.

## 0.53.4 · Letra capital

- **Letra capital.** En la pestaña Inicio, sección «Letra capital»: la primera letra del párrafo se dibuja grande y ocupa 2, 3 o 4 líneas, con el texto rodeándola. «Ninguna» la quita. También sale en el PDF.

## 0.53.3 · Guiones al final de línea

- **Guiones.** En Diseño de página → Marca y borde: parte las palabras largas con guion al final de la línea, con las reglas del español, para que el texto justificado no quede con huecos grandes entre palabras. Se aplica a todo el texto de la sección.

## 0.53.2 · Alineación vertical de la página

- **Alineación vertical de la hoja.** En Diseño de página → Marca y borde: deja el contenido arriba (como siempre), centrado entre los márgenes o pegado abajo. Útil para portadas y carteles. Viaja a Word y vuelve.

## 0.53.1 · Números de línea

- **Números de línea.** En Diseño de página → Marca y borde: numera las líneas del texto en el margen izquierdo, empezando en 1 en cada hoja. Viaja a Word y vuelve.

## 0.53.0 · Marca de agua y borde de página

- **Marca de agua.** En Diseño de página → Marca y borde: escribe un texto (o elige BORRADOR, CONFIDENCIAL o COPIA) y aparece en diagonal, apenas visible, detrás del contenido de todas las hojas de la sección. También puedes quitarla.
- **Borde de página** con tres grosores (fino, medio y grueso) o sin borde. Viaja a Word y vuelve.

## 0.52.0 · Diseño para tableta

- **Panel de navegación fijo.** En pantallas anchas (una tableta en horizontal) los títulos del documento quedan siempre a la vista junto a la hoja: la sección donde estás aparece marcada, se ve el tiempo de lectura y al pulsar un título saltas a él. Se actualiza mientras escribes.
- **Barras más anchas en tableta.** La cinta de herramientas, la barra superior, la búsqueda y la píldora del teclado aprovechan el ancho extra en vez de quedarse del tamaño de un móvil.
- En el móvil todo queda como estaba.
- **Auditoría de originalidad** (`docs/AUDITORIA-ORIGINALIDAD.md`): qué es nuestro, qué viene de terceros y con qué licencia. Se añadieron a los avisos de terceros las letras Carlito, Arimo e Inter, que ya se distribuían con su licencia pero no figuraban en esa lista.

## 0.51.0 · Galería y panel de estilos

- **Galería de estilos** en Inicio: cada estilo se ve con su propio aspecto (negrita, cursiva, color, tamaño, tipo de letra y resaltado) sobre un trozo de hoja. Los de párrafo van arriba y los de carácter debajo; el que está bajo el cursor aparece marcado.
- **Estilos de carácter.** Aplícalos a una palabra o a una selección sin tocar el estilo del párrafo: Énfasis, Énfasis fuerte, Código, Texto tenue y Marca. **Quitar estilo de carácter** los deja como estaban.
- **Más estilos de párrafo:** Cita, Cita destacada, Sin espacio y Bloque de código. Se añaden a tu documento la primera vez que los usas.
- **Panel de estilos** (Inicio → Panel de estilos): crea un estilo de párrafo desde el párrafo donde estás, o un estilo de carácter desde el formato de la selección, escribiendo solo su nombre. También puedes **actualizar un estilo** con el formato que tienes ahora y todos los textos que lo usan cambian a la vez.
- Los estilos de carácter viajan a Word y vuelven.

## 0.50.0 · Lectura, enfoque y navegación

- **Modo lectura.** Se esconden la cinta y el teclado y el documento queda protegido: no se puede escribir, borrar, pegar ni deshacer por error. Sigues pudiendo copiar y seleccionar. Una barra flotante te deja saltar al título anterior o siguiente, abrir la navegación y salir.
- **Modo enfoque.** Se esconden las barras y se atenúa todo menos el párrafo donde escribes. Un botón arriba a la derecha te saca del modo; el botón Atrás también.
- Los dos modos están en **Vista → Modos** y en el menú de opciones del documento.
- **Panel de navegación:** ahora marca la sección donde está el cursor y dice cuánto tarda en leerse el documento.

## 0.49.0 · Gramática en vivo

- **Gramática en español mientras escribes.** Las dudas se subrayan en azul, con una línea ondulada, unos instantes después de que dejes de teclear. La revisión se hace aparte, sin frenar la escritura.
- Reglas propias: palabras repetidas, espacios de más o que faltan, signos ¿ ¡ y paréntesis sin pareja, minúscula tras punto, «de el» y «a el» (que se contraen) y expresiones como «a pesar que» o «haber si».
- **Revisar → Gramática** lista cada duda con su explicación. **Aplicar** pone la corrección, **Ir al texto** te lleva a ella y **Omitir** la oculta en esta sesión.
- Si cambias un párrafo, sus subrayados desaparecen hasta la siguiente revisión, así nunca quedan marcas en el lugar equivocado.

## 0.48.6 · El índice lleva al título

- Cada entrada del índice ahora es un **enlace al título** que le corresponde. Pon el cursor en la entrada y toca **Abrir enlace** (Insertar → Enlace): el cursor salta al título.
- Al insertar o actualizar el índice, Amaranto pone un marcador oculto en cada título. No aparecen en tu lista de marcadores y se conservan al actualizar.
- Los enlaces del índice viajan a Word y vuelven: se guardan como enlaces internos de Word y los índices de Word cuyos enlaces usan marcadores `_Toc…` también se abren con su navegación.
- Los marcadores que tú pones ya no pueden empezar por «_»: ese prefijo queda para los del programa.

## 0.48.5 · Páginas como imagen

- Nuevo **Guardar esta página como imagen (.png)** en Opciones: guarda la página que estás viendo, tal como se ve, con 150 puntos por pulgada.
- Nuevo **Guardar todas las páginas como imágenes (.zip)**: un ZIP con una imagen PNG por página, numeradas en orden (`pagina-01.png`, `pagina-02.png`…).
- Las imágenes usan el mismo dibujo que el PDF: texto, tablas, bordes, sombreados, imágenes y color de página.

## 0.48.4 · Documentos OpenDocument (.odt)

- Ahora puedes **abrir archivos .odt** (LibreOffice, OpenOffice y otros): Amaranto los lee con su propio lector y conserva párrafos, títulos, alineación, sangrías, espacios, negrita, cursiva, subrayado, tachado, superíndice, subíndice, fuente, tamaño, color, resaltado, enlaces, notas al pie, listas de varios niveles, tablas con celdas combinadas, imágenes PNG, JPEG y GIF, saltos de página y el tamaño y los márgenes de la hoja.
- Nuevo **Guardar como OpenDocument (.odt)** en Opciones: el documento se abre en LibreOffice y en otros procesadores de texto.
- Un archivo que no es un documento de texto de OpenDocument se rechaza con un aviso claro, y las imágenes con rutas fuera del archivo se ignoran.

## 0.48.3 · Imágenes y celdas combinadas en .html y .rtf

- **Imágenes en .html**: las imágenes PNG, JPEG y GIF incrustadas en la página se abren en el documento, y al guardar como página web viajan dentro del archivo.
- **Imágenes en .rtf**: se abren las PNG y JPEG (también las que guarda Word) y se guardan al exportar.
- **Celdas combinadas hacia abajo** (y hacia la derecha en .rtf): las tablas de .html y .rtf conservan sus celdas combinadas al abrir y al guardar.
- **Listas anidadas en .html**: una lista numerada dentro de una de viñetas ahora se numera 1., 2., 3. en vez de usar letras.

## 0.48.2 · Texto enriquecido (.rtf)

- Ahora puedes **abrir archivos .rtf**: Amaranto los lee con su propio lector y conserva acentos y símbolos, títulos, alineación, negrita, cursiva, subrayado, tachado, superíndice, subíndice, fuente, tamaño, color, resaltado, enlaces, listas, tablas y saltos de página.
- Nuevo **Guardar como texto enriquecido (.rtf)** en Opciones: el archivo se abre en otros procesadores de texto.
- Un archivo roto o que no es RTF no hace fallar la apertura: se rescata el texto.

## 0.48.1 · Formatos de lista propios

- **Formato propio de lista**: en «Formato de la lista» escribes el texto que quieras («Artículo %n:», «(%n)», «Parte %n») y eliges el contador: 1, a, A, i o I.
- **Solo en los párrafos elegidos**: un interruptor en la misma hoja hace que el cambio afecte únicamente a los párrafos seleccionados. Pasan a una copia de la lista que cuenta aparte y el resto de la lista queda igual.

## 0.48.0 · Páginas web

- Ahora puedes **abrir archivos .html**: Amaranto los lee con su propio lector y conserva títulos, párrafos, negrita, cursiva, subrayado, color, tamaño, enlaces, listas anidadas, tablas y saltos de página.
- Nuevo **Guardar como página web (.html)** en Opciones: el documento sale como una página que se abre en cualquier navegador.
- El lector no se rompe con páginas mal escritas y nunca ejecuta nada: ignora scripts y estilos, y solo guarda enlaces web, de correo o de teléfono.

## 0.47.0 · Listas multinivel

- Nuevo botón **Lista de esquema**: numera 1., 1.1., 1.1.1. y baja o sube de nivel con los botones de sangría.
- Nuevo botón **Formato de la lista**: elige 1., 1), a), A., i., I. o una viñeta (•, –, ✓, ➤) para el nivel donde está el cursor, sin tocar los demás.
- Nuevo botón **Empezar la numeración en…**: escribe el número desde el que sigue contando la lista.

## 0.46.0 · Campos del pie

- Nuevo botón **Página X de Y** en Insertar: el pie dice «Página 3 de 12» y se mantiene al día al escribir.
- Nuevo botón **Fecha de hoy**: el pie muestra la fecha del día («9 de diciembre de 2026») y cambia sola cada día.
- Al cambiar el texto del pie, la página, el total y la fecha se conservan.
- Los dos campos viajan a Word y vuelven: se guardan como campos de Word (total de páginas y fecha) y se abren como campos de Amaranto.

## 0.45.1 · Cuadros de texto de Word

- Los **cuadros de texto** de Word ya se abren como cuadros de texto de Amaranto, con su texto dentro, su relleno, el color y el grosor de su borde y su ancho.
- Si el cuadro estaba solo en su párrafo, ya no queda un párrafo vacío antes de él.
- Se pueden editar igual que los cuadros que insertas desde Amaranto.

## 0.45.0 · Notas y marcadores en Word

- Las **notas al pie** de un archivo de Word ya se abren como notas al pie de Amaranto, con su texto y sus números, y salen al fondo de la página.
- Al guardar en Word, tus notas al pie viajan como notas al pie de Word.
- Los **marcadores** también se abren y se guardan en Word. Word no admite espacios en el nombre: «Mi marcador» queda como «Mi_marcador».
- Los archivos con **columnas** ya no avisan de pérdida cuando las columnas son iguales (hasta tres): se abren y se guardan en columnas.
- El aviso de lo que no se pudo abrir ahora solo menciona lo que de verdad se pierde: columnas de distinto ancho o más de tres, notas al final y notas dentro de tablas.

## 0.44.0 · Marcadores

- Nuevo botón **Marcador** en Insertar: seleccionas un texto, le pones nombre y queda marcado.
- Desde la misma ventana puedes **ir a un marcador**, **quitarlo** o **citar su página** en el texto («página 4»).
- Si escribes antes del texto marcado, el marcador lo sigue; si repites un nombre, el marcador se mueve al nuevo texto.
- Los marcadores se guardan con el documento.

## 0.43.0 · Índice con páginas

- El **Índice** ahora muestra el número de página de cada título, con puntos de relleno hasta el margen derecho.
- Los números cuentan con el espacio que ocupa el propio índice, así que coinciden con las páginas reales del documento.
- **Actualizar índice** vuelve a calcular los títulos y sus páginas después de cambiar el texto.
- Las entradas llevan su tabulador con puntos, así que el PDF y el Word las conservan con ese aspecto.

## 0.42.0 · Notas al pie

- Nueva opción **Nota al pie** en Insertar: escribes el texto y se pone un número pequeño en el cursor.
- La nota aparece al pie de la misma página donde está su número, bajo una línea separadora, con letra de 9 pt.
- Si el párrafo cae en otra página, la nota se va con él; si no queda sitio, el texto pasa a la página siguiente.
- Las notas se numeran solas, 1, 2, 3…, según su orden en el texto, y salen también en el PDF.
- Se pueden deshacer y rehacer como cualquier otra edición.

## 0.41.0 · Nombres propios

- Todos los comandos del editor (158) tienen ahora un nombre interno propio, en español, y ya no comparten el vocabulario de ningún otro proyecto.
- En Acerca de, el crédito a WordCraft dice con exactitud lo que es: una referencia de qué funciones existen; el código y los nombres son nuestros.
- No cambia nada de lo que ves ni de cómo se usa la app: botones, atajos y documentos funcionan igual.

## 0.40.0 · Figuras nítidas en Word

- Al guardar como Word, cada figura (rectángulo, óvalo, triángulo, línea, flecha…) se dibuja con las proporciones que tiene en ese momento: ya no sale estirada ni con el contorno deformado o más grueso de un lado.
- Si copiaste una figura y la pusiste con tamaños distintos, cada tamaño se guarda con su propio dibujo.
- Esto también vale para las figuras que están dentro de una tabla.

## 0.39.0 · Word muy grandes (sexta parte)

- Escribir en un documento enorme ya no vuelve a repartir todo el texto: solo se rehace la zona que tocas. En una prueba de 100 mil párrafos, repartir de nuevo tras una letra pasó de varios cientos de milisegundos a poco más de uno.
- Las páginas anteriores a tu cambio se reutilizan tal cual, y también las siguientes en cuanto una página nueva empieza igual que una de antes.
- El resultado es idéntico al de repartir todo el documento: se comprobó con miles de ediciones al azar (texto, párrafos nuevos o borrados, imágenes, tablas, saltos de página, varias secciones y pies de página).
- Si cambias algo que afecta a todo (estilos, listas numeradas, formato de la hoja), se reparte entero como antes, y cada cierto tiempo también, para que la memoria no crezca.

## 0.38.0 · Word muy grandes (quinta parte)

- Un documento con muchas imágenes se abre al momento: ya no se leen ni se decodifican todas al abrirlo, solo las que aparecen en pantalla.
- Mientras una imagen se prepara se ve un hueco y se pinta sola en cuanto está lista.
- Las imágenes ocupan como mucho 64 MB de memoria: las que llevas rato sin ver se sueltan y se vuelven a leer del documento al volver a ellas.
- Al exportar a PDF se leen las imágenes de una en una, sin cargarlas todas a la vez.

## 0.37.1 · Novedades legibles

- La pantalla de Novedades muestra cada punto completo, sin cortar el texto con «…» ni quedarse en la primera frase.
- Caben hasta 40 puntos por versión en lugar de 12.
- El aviso de actualización sigue mostrando un resumen corto.

## 0.37.0 · Word muy grandes (cuarta parte)

- Las tablas muy grandes se maquetan solo en lo que se ve: en una prueba de 100 mil filas (500 mil celdas) volver a maquetar pasó de unos 2 s a unos 40–70 ms.
- Amaranto recuerda la altura de cada fila de tabla mientras no cambies su contenido ni su estilo, así que escribir en un documento con una tabla enorme ya no vuelve a medir todas sus celdas.
- Buscar dónde está el cursor o un bloque ya no recorre todo el documento: va directo a las páginas implicadas.
- Los documentos sin listas numeradas se saltan por completo el cálculo de numeración.

## 0.36.0 · Word muy grandes (tercera parte)

- Un documento con muchas tablas ocupa mucha menos memoria: en una prueba de 260 mil párrafos pasó de 182 MB a 62 MB, casi dos tercios menos.
- El ahorro viene de guardar una sola vez los formatos, bordes y propiedades que son iguales en miles de celdas, en lugar de repetirlos en cada una. El contenido y el aspecto del documento no cambian.
- Pasa igual al importar un Word que al abrir un documento ya guardado en Amaranto.
- Cada párrafo reserva menos objetos internos, lo que también acelera abrir documentos grandes.

## 0.35.0 · Word muy grandes (segunda parte)

- Un documento grande se muestra en cuanto están listas sus primeras páginas, sin esperar a repartir todo el documento; el resto se calcula detrás y el número total de páginas se completa solo.
- La maquetación ocupa mucho menos memoria: de cada párrafo medido solo se guardan las líneas, y lo que pesa se vuelve a calcular únicamente al dibujar o mover el cursor en esa zona.
- Mientras solo está maquetado el principio, Amaranto no guarda un número de páginas incorrecto en la ficha del documento.

## 0.34.1 · Figuras libres y lista fluida

- Las figuras se redimensionan libres desde las esquinas: puedes hacerlas más anchas, más altas o más pequeñas por separado, con el punto opuesto quieto.
- La figura cambia de tamaño en vivo mientras arrastras, en lugar de mostrar un recuadro aparte y saltar al soltar.
- El contorno de las figuras se dibuja nítido al tamaño que tengan: ya no se estira, no se ve pixelado y el grosor se mantiene al alargarlas. También sale así en el PDF.
- Las esquinas de un rectángulo redondeado ya no se ovalan al estirarlo.
- Al agrandar una foto desde la esquina, el tamaño sigue al dedo de forma continua, sin saltos bruscos.
- La lista de Mis documentos ya no hace aparecer cada fila con un fundido escalonado: al volver a la pestaña o al bajar deprisa, los documentos se ven al instante en vez de dejar la pantalla vacía.

## 0.34.0 · Word muy grandes (primera parte)

- Los Word muy grandes ya no se rechazan por tener «demasiado contenido»: Amaranto los lee por partes, párrafo a párrafo y tabla a tabla, como hace Word, en vez de cargar todo el archivo de golpe.
- Ya no hay tope de cuántas tablas, filas o celdas puede tener un documento. Solo se rechaza un bloque suelto absurdamente complejo.
- El cuerpo del documento puede pesar hasta 400 MB al abrirse (antes 40 MB), y el archivo hasta 100 MB (antes 60 MB).
- Los documentos se guardan comprimidos en el teléfono: uno de decenas de miles de filas pasa de cientos de MB a unos pocos. Los que ya tenías se siguen abriendo.
- Se quita de Amaranto la conexión con Nwish (la hoja «Convertir con Nwish» al abrir un PDF). Amaranto vuelve a ocuparse solo de Word; la conexión se retomará cuando Nwish esté más madura.
- Amaranto pide al teléfono más memoria para trabajar con documentos grandes.

## 0.33.0 · PDF a Word con Nwish

- Ahora puedes elegir un PDF en «Abrir un archivo», o abrirlo con Amaranto desde otra app. Aparece una hoja: «Convertir con Nwish».
- Nwish es la app que convierte PDF a Word en tu teléfono, sin internet. Al terminar, el Word se abre aquí como cualquier otro documento.
- Si Nwish no está instalada, la hoja te lo dice y el botón «Abrir repositorio de Nwish» lleva a su página de descargas.
- Si la versión de Nwish es muy vieja, o está firmada con otra clave y Android no deja llamarla, la hoja explica qué hacer.
- Si Nwish no acepta encargos, el aviso indica dónde activarlos: Ajustes de Nwish › «Encargos de Amaranto».
- Amaranto ya puede leer los Word que le entrega Nwish: antes Android no dejaba ver su carpeta y fallaba con «No se pudo leer el archivo».
- Cuando un Word es demasiado grande para abrirlo, el aviso dice qué parte lo causa (por ejemplo, una imagen) y cuánto es el máximo.
- Cancelar la conversión en Nwish te devuelve a Amaranto sin avisos.

## 0.32.0 · Control de saltos de página

- Sección «Saltos de página» en Inicio, con cuatro interruptores para el párrafo donde estás:
  - «Con el siguiente»: el párrafo no se queda solo al pie de una hoja.
  - «Líneas juntas»: un párrafo que cabe en una hoja no se parte entre dos.
  - «Salto antes»: el párrafo empieza siempre en una hoja nueva.
  - «Viudas y huérfanas»: evita una sola línea suelta al principio o al final de la hoja; viene activo y se puede apagar.
- Los títulos siguen manteniéndose con el siguiente por defecto, y ahora puedes quitarlo.
- Todo se guarda en Amaranto y se exporta a Word; al abrir un .docx se leen estas cuatro opciones.

## 0.31.0 · Encabezados por página

- Primera página distinta: la portada puede llevar su propio encabezado y pie, o ninguno.
- Páginas pares e impares distintas: encabezado y pie propios para cada lado, como en un libro.
- Todo se edita desde «Encabezado y pie», con interruptores para cada variante.
- Se guardan en Amaranto y se exportan a Word; al abrir un .docx con estas variantes ya no se pierden.
- Cada sección empieza de nuevo su «primera página».

## 0.30.0 · Escritura inteligente

- Escritura inteligente, como en Word: las comillas rectas se vuelven curvas (“así”, ‘así’) y el apóstrofo queda en su sitio.
- Dos guiones seguidos pasan a una raya (—), tres puntos a puntos suspensivos (…), «(c)» a © y «(r)» a ®, y «->» a una flecha (→).
- Se activa o se apaga en Ajustes › Escritura, en «Escritura inteligente». Viene activada.

## 0.29.0 · Marco y fondo de párrafo

- Sombreado de párrafo con la paleta y tus colores propios.
- Marco alrededor del párrafo: fino, grueso, doble o de rayas, y «Sin marco» para quitarlo.
- «Todo en mayúsculas» como formato: el texto se ve en mayúsculas pero las letras escritas no cambian, y se puede quitar después.
- Todo se guarda en Amaranto y se exporta a Word; al abrir un .docx se leen el marco, el sombreado y las mayúsculas.

## 0.28.0 · Giro libre y capas

- Giro libre de figuras e imágenes de 15° en 15°, con el ángulo a la vista y un botón «Sin giro». Antes solo giraban un cuarto de vuelta.
- Capas finas: «Subir una capa» y «Bajar una capa» ordenan los objetos sueltos que se solapan, dentro de los que van delante y de los que van detrás del texto.
- La capa y el giro se guardan en Amaranto y se exportan a Word.

## 0.27.0 · Tablas con texto alrededor

- «Texto alrededor» en la pestaña «Tabla»: la tabla se coloca a la izquierda o a la derecha y el texto fluye a su lado, como con las imágenes.
- El texto se reacomoda al cambiar el ancho de la tabla o su posición.
- Se guarda en Amaranto y se exporta a Word como tabla flotante; al abrir un .docx con tablas flotantes se respeta el lado.
- Una tabla que ocupa casi todo el ancho de la columna o está centrada no flota; sigue como tabla normal.

## 0.26.0 · Tablas completas

- Alineación horizontal del texto de las celdas (izquierda, centro, derecha) desde la pestaña «Tabla», junto a la alineación vertical.
- Tamaño de celda: botones para subir y bajar el alto de la fila y el ancho de la columna de dos en dos milímetros, con el valor en centímetros. El alto «Auto» se ajusta al contenido.
- Borrar el contenido de las celdas seleccionadas sin quitar la tabla.

## 0.25.0 · Estilos de tabla

- Galería de estilos de tabla, como en Word: tres familias (con cuadrícula, de lista y sin líneas) en siete colores, con una muestra de cada una. Un toque cambia toda la tabla.
- Opciones de estilo en la pestaña «Tabla»: encabezado, totales, primera y última columna, filas alternas y columnas alternas.
- La tabla recuerda su estilo: al cambiar una opción o el color se conserva el resto.
- Cambiar de estilo reemplaza el color que hubieras puesto a mano en las celdas.

## 0.24.1 · La pestaña Tabla a la vista



## 0.24.0 · Pestaña Tabla

- Pestaña «Tabla»: aparece sola cuando el cursor está dentro de una tabla y reúne todo lo editable: filas y columnas, combinar y dividir, tamaño, estilo, bordes, alineación, posición, orden y ordenar.
- Color por partes: «Celda», «Fila», «Columna» o «Tabla» seleccionan esa parte y abren la paleta, donde también puedes crear un color propio con la rueda y guardarlo en «Mis colores».
- Al tocar una tabla con las herramientas abiertas, se pasa sola a la pestaña «Tabla».

## 0.23.1 · Las fotos se redimensionan



## 0.23.0 · Figuras a tu medida

- Pestaña «Figura»: aparece sola al seleccionar una figura o imagen y reúne forma, contorno, relleno, grosor, tamaño, orden, ajuste del texto, posición, brillo, contraste, estilo de color y giro.
- Cambiar la forma de una figura ya puesta (rectángulo, óvalo, flecha…) sin borrarla.
- Ancho y alto por separado, de 10 % en 10 %.
- Traer al frente y enviar atrás desde la pestaña.
- Selector de color con rueda, brillo, deslizadores de rojo, verde y azul, código hexadecimal y comparación «antes y ahora».
- «Mis colores»: toca uno para usarlo en el editor y quita los que no quieras uno por uno.
- Aviso de licencias de terceros (`THIRD-PARTY-NOTICES.md`).

## 0.22.1 · Marco de las figuras completo



## 0.22.0 · Objetos que se tocan y se mueven



## 0.21.0 · Registro de actividad



## 0.20.0 · Brillo, contraste y posición de imágenes



## 0.19.0 · Texto alrededor de las imágenes



## 0.18.0 · Colores propios, formas editables e iconos



## 0.17.0 · Formato de cuadros y formas



## 0.16.0 · Columnas, tabuladores y objetos



## 0.15.0 · Secciones y enlaces



## 0.14.0 · Índice, leyendas y ortografía



## 0.13.0 · Revisión: cambios y comentarios



## 0.12.0 · Paginación y alineación de imágenes



## 0.11.0 · Novedades dentro de la app



## 0.10.0 · Avisos de actualización



## 0.9.0 · Plantillas y texto



## 0.8.0 · Imágenes con asas



## 0.7.0 · Imágenes



## 0.6.0 · PDF



## 0.5.0 · Tablas con buen aspecto



## 0.4.0 · Tablas que cambian de forma



## 0.3.0 · Word y firma fija


