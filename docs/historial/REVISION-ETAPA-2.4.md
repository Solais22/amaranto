# Revisión de la etapa 2.4

La etapa se entrega en cuatro partes. Este documento se completa con cada una.

| Parte | Qué entra | Estado |
|---|---|---|
| 1. Guardado | Guardado real, estado a la vista, título editable, papelera, estados vacíos y de error | Hecha |
| 2. Word | Abrir y guardar `.docx` (`core:docx`) | Hecha, por confirmar en el teléfono |
| 3. PDF | Exportar, compartir, imprimir, propiedades | Pendiente |
| 4. Plantillas | Plantillas con contenido, imágenes, `.txt`, `.md` y `.html` | Pendiente |

## Parte 1: guardado

### Cómo funciona

- El índice de documentos (nombre, fecha, páginas, favorito, papelera) está en una base de datos
  Room 3.
- El contenido de cada documento va en un archivo propio, no dentro de la base de datos: Android no
  puede leer filas de más de unos 2 MB y un documento largo puede pasarlos. Las instrucciones
  pedían la instantánea en Room; esta es la diferencia.
- Cada archivo se escribe aparte y se cambia por el anterior de una vez, así un cierre a medias no
  deja un documento incompleto.
- Se guarda como mucho 1,5 segundos después de escribir, y al salir del documento o de la app.
- El formato del archivo es propio (`DocumentCodec`) y conserva todo el modelo. Si el modelo gana
  un campo, una prueba falla hasta que el formato lo incluya.
- Un archivo dañado se avisa al abrirlo y no se sobrescribe.
- Lo de la papelera se borra a los 30 días; la limpieza ocurre al abrir la Biblioteca.

### Comprobado

- 317 pruebas de lógica, entre ellas ida y vuelta del formato, archivos dañados, papelera,
  autoguardado y cambios simultáneos.
- En un emulador de Android 14 (`tools/probar_en_emulador.py`, en GitHub Actions): crear un
  documento, escribir, cerrar la app a la fuerza, reabrir, guardar al salir sin esperar, mandar a
  la papelera y restaurar. El mismo recorrido confirmó que las píldoras de la cinta muestran su
  rótulo.

### Sin comprobar

- En un teléfono real.
- La apariencia de las pantallas nuevas: la prueba lee textos, no mira la imagen.
- Una caída de la app justo mientras escribe, y un teléfono sin espacio.

### Pendiente de esta parte

- No hay «historial» de versiones ni «propiedades» del documento (van en la parte 3).
- No hay recuperación con aviso «Recuperar documento»: con el guardado continuo, lo último escrito
  está al reabrir, salvo el último segundo y medio si el sistema cierra la app de golpe.
- Los documentos de ejemplo ya no aparecen: la app empieza vacía.

## Parte 2: Word

### Cómo se usa

| Para | Dónde |
|---|---|
| Abrir un `.docx` | Inicio > Menú, o Biblioteca > «Nuevo documento» > «Abrir un archivo de Word» |
| Abrirlo desde otra app | «Abrir con» > Amaranto |
| Guardar como Word | Menú del documento en la Biblioteca, o «Más opciones» dentro del editor |

Abrir un archivo crea una **copia** dentro de Amaranto; el original no se modifica. Guardar como
Word crea un archivo nuevo en la carpeta que elijas. La app no pide permisos de almacenamiento.

### Qué se conserva

Texto, formato de letra y de párrafo, estilos, listas y numeración, tablas (también celdas
combinadas), tamaño de hoja, orientación, márgenes, color de página, encabezado, pie, números de
página, saltos, comentarios, control de cambios e imágenes.

### Qué no se conserva

Al abrir, la app dice qué encontró en el archivo y no pudo traer. Entre otras cosas:

- Notas al pie y finales, formas y cuadros de texto, destinos de los enlaces, tablas dentro de
  tablas y campos automáticos (salvo el número de página).
- Encabezados distintos en la primera página o en las pares, columnas y formato avanzado.
- La posición exacta de las imágenes flotantes: en otras apps pueden quedar encima del texto.
- Las partes del archivo que Amaranto no entiende no se guardan para devolverlas después.

Además:

- Las imágenes se guardan, pero en la hoja se ven como un recuadro (parte 4).
- Los archivos `.doc` antiguos y los protegidos con contraseña no se abren.
- Con letras que el teléfono no tiene (Times New Roman, Cambria…), las líneas se cortan distinto
  que en Word.
- Entre dos tablas seguidas, Word muestra un párrafo vacío.

### Archivos que vienen de fuera

Un archivo de Word se trata como contenido en el que no se confía: hay límites de tamaño (60 MB el
archivo, 160 MB descomprimido, 4000 entradas), se rechazan las declaraciones `DOCTYPE` y las
medidas absurdas se recortan. Un archivo dañado produce un aviso, no un cierre de la app.

### Comprobado

- 347 pruebas de lógica. De Word: ida y vuelta de un documento, XML escrito a mano al estilo de
  Word y archivos dañados o alterados al azar.
- Los archivos que genera Amaranto pasan la validación de esquemas de Office y LibreOffice los abre.
- Se leen archivos de prueba guardados por LibreOffice y por la biblioteca python-docx.
- En un emulador de Android 14: abrir un `.docx` con el selector, ver el aviso, guardarlo desde el
  editor y desde la Biblioteca, y abrirlo «desde fuera» con el editor abierto.

### Sin comprobar

- Con Microsoft Word.
- Con documentos reales hechos en Word: las pruebas usan archivos de muestra.
- En un teléfono real, y desde apps como WhatsApp, Drive o el correo.
- La apariencia de los botones y avisos nuevos.
