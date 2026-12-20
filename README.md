<p align="center">
  <img src="docs/portada/icono.png" alt="Icono de Amaranto" width="128">
</p>

<p align="center">
  <img src="docs/portada/banner.svg" alt="Amaranto, editor de documentos para Android" width="100%">
</p>

<p align="center">
  <a href="../../releases/latest"><img src="docs/portada/boton-descargar.svg" alt="Descargar el APK" height="36"></a>
  <a href="../../actions/workflows/compilar-apk.yml"><img src="https://github.com/Solais22/amaranto/actions/workflows/compilar-apk.yml/badge.svg" alt="Estado de la compilación" height="36"></a>
  <img src="docs/portada/etiqueta-android.svg" alt="Android 8.0 o posterior" height="36">
  <img src="docs/portada/etiqueta-kotlin.svg" alt="Kotlin y Jetpack Compose" height="36">
  <img src="docs/portada/etiqueta-idioma.svg" alt="En español" height="36">
  <a href="LICENSE"><img src="docs/portada/etiqueta-licencia.svg" alt="Licencia Apache 2.0" height="36"></a>
</p>

**Amaranto** es un editor de documentos para el teléfono, con hojas como las de un procesador de
textos de escritorio, una cinta de herramientas pensada para los dedos y una interfaz de vidrio.
Está en desarrollo: ya sirve para escribir y dar formato, y todavía le faltan funciones.

## Así se ve

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/capturas/portada-oscuro.png">
    <img src="docs/capturas/portada-claro.png" alt="Amaranto: inicio, plantillas, biblioteca y editor" width="100%">
  </picture>
</p>

<p align="center"><a href="docs/GALERIA.md"><b>Ver la galería completa</b></a>: cada pestaña de la cinta, el modo claro y el oscuro, y Ajustes.</p>

## Lo que ya hace

<table>
<tr>
<td width="50%" valign="top">
<img src="docs/portada/icono-escribir.svg" alt="" width="44"><br>
<b>Escribe en la hoja</b><br>
Páginas reales, zoom de 25 % a 500 %, selección con asas y teclado en pantalla o físico.
</td>
<td width="50%" valign="top">
<img src="docs/portada/icono-letra.svg" alt="" width="44"><br>
<b>Formato de letra</b><br>
Fuente, tamaño, color, resaltado, estilos, mayúsculas y copiar formato.
</td>
</tr>
<tr>
<td valign="top">
<img src="docs/portada/icono-parrafo.svg" alt="" width="44"><br>
<b>Párrafos y listas</b><br>
Alineación, sangrías, interlineado, espaciado, viñetas, números y letras.
</td>
<td valign="top">
<img src="docs/portada/icono-word.svg" alt="" width="44"><br>
<b>Archivos de Word</b><br>
Abre y guarda <code>.docx</code>, también con «Abrir con» desde otras apps. Avisa lo que no conserva.
</td>
</tr>
<tr>
<td valign="top">
<img src="docs/portada/icono-tabla.svg" alt="" width="44"><br>
<b>Tablas</b><br>
Cambia su forma arrastrando con el dedo, agrega filas y columnas, combina celdas; bordes, estilos, alineación, ordenar y encabezado repetido en cada página.
</td>
<td valign="top">
<img src="docs/portada/icono-pagina.svg" alt="" width="44"><br>
<b>La hoja a tu medida</b><br>
Tamaño, orientación, márgenes, color de página, encabezado, pie y número de página.
</td>
</tr>
<tr>
<td valign="top">
<img src="docs/portada/icono-buscar.svg" alt="" width="44"><br>
<b>Buscar y contar</b><br>
Buscar y reemplazar, y conteo de palabras, caracteres, párrafos y páginas.
</td>
<td valign="top">
<img src="docs/portada/icono-guardado.svg" alt="" width="44"><br>
<b>Guardado automático</b><br>
Biblioteca con favoritos y papelera, y deshacer y rehacer mientras escribes.
</td>
</tr>
<tr>
<td valign="top">
<img src="docs/portada/icono-apariencia.svg" alt="" width="44"><br>
<b>A tu gusto</b><br>
Vidrio o Material, claro u oscuro, color de acento, transparencia, velocidad y rebote.
</td>
<td valign="top">
<img src="docs/portada/icono-privacidad.svg" alt="" width="44"><br>
<b>Privada</b><br>
Tus documentos se quedan en el teléfono. Sin cuentas ni anuncios; solo consulta si hay versión nueva.
</td>
</tr>
<tr>
<td valign="top">
<img src="docs/portada/icono-buscar.svg" alt="" width="44"><br>
<b>Revisión</b><br>
Ortografía y gramática en español, comentarios, control de cambios, comparar documentos, comprobador de accesibilidad y restricción de edición.
</td>
<td valign="top">
<img src="docs/portada/icono-tabla.svg" alt="" width="44"><br>
<b>Referencias y tablas avanzadas</b><br>
Índice, índice de figuras y de tablas, leyendas, notas, marcadores; fórmulas en tablas, texto a tabla y filas que se parten entre páginas.
</td>
</tr>
</table>

## Estado

Lo que funciona, lo que funciona con límites y lo que todavía no está en [docs/FUNCIONES.md](docs/FUNCIONES.md). El resumen:

| | Funciona | Falta |
|---|---|---|
| **Texto** | formato, estilos, listas multinivel, letra capital, versalitas, autocorrección | conjuntos de estilos |
| **Tablas** | fórmulas, filas que se parten, texto a tabla | tablas anidadas, esquinas redondeadas |
| **Página** | marca de agua, bordes, columnas, números de línea | reglas y cuadrícula |
| **Referencias** | índices (también analítico), notas al pie, bibliografía | subentradas del índice analítico |
| **Revisión** | ortografía, gramática, cambios, comparar, accesibilidad | tesauro |
| **Archivos** | docx, odt, rtf, html, PDF, Markdown | `.doc` antiguo, PDF a Word |
| **App** | Vidrio o Material, claro u oscuro, tableta | más idiomas, versión de escritorio |

## Lo que viene

| Orden | Entrega |
|:---:|---|
| 1 | **Formatos y objetos de Word:** formas, tablas anidadas y ecuaciones |
| 2 | **Correspondencia:** combinar correo, sobres y etiquetas |

El detalle está en la [hoja de ruta](docs/HOJA-DE-RUTA.md) y lo ya hecho en el [historial de cambios](CHANGELOG.md).

## Instalar

1. Abre [la última versión](../../releases/latest) en el teléfono y descarga el archivo `.apk`.
2. Ábrelo. Android pedirá permiso para instalar apps de ese origen.
3. Para actualizar, instala el nuevo `.apk` encima: tus documentos se conservan.

## Preguntas frecuentes

<details>
<summary><b>¿Es Microsoft Word?</b></summary>

No. Es un proyecto independiente, sin relación con Microsoft. Word es una marca de Microsoft.

</details>

<details>
<summary><b>¿Mi archivo de Word se verá igual?</b></summary>

No siempre. El texto y gran parte del formato se conservan; las formas, las ecuaciones y otros
elementos todavía no. Al abrirlo, la app dice cuáles. Trabaja sobre una copia y el original no cambia.

</details>

<details>
<summary><b>¿Dónde se guardan mis documentos?</b></summary>

Dentro de la app, en tu teléfono. Si la desinstalas se borran: guarda antes una copia como Word.

</details>

<details>
<summary><b>Tengo una versión de prueba anterior y no deja actualizar.</b></summary>

Se firmaba con otra clave. Guarda tus documentos como Word, desinstálala e instala la nueva. Solo
pasa esa vez.

</details>

<details>
<summary><b>¿Puedo hacer mi propia versión?</b></summary>

Sí. Puedes usar, modificar y distribuir Amaranto, también con cambios propios, según la
[licencia Apache 2.0](LICENSE). Al distribuirlo, incluye la licencia, conserva los avisos de autoría
y de [NOTICE](NOTICE), e indica qué archivos cambiaste. La licencia no permite usar el nombre
Amaranto como marca propia. Firma tu versión con tu propia clave y cambia su identificador
(`applicationId`) para que no se confunda con esta.

</details>

<details>
<summary><b>¿Hay versión para computadora?</b></summary>

Todavía no. Primero va Android.

</details>

## Desarrollo

Escrito en Kotlin con Jetpack Compose. La estructura, la compilación, la firma y las pruebas están
en [docs/DESARROLLO.md](docs/DESARROLLO.md). Para colaborar, lee [CONTRIBUTING.md](CONTRIBUTING.md) y
el [código de conducta](CODE_OF_CONDUCT.md). Para avisar de una vulnerabilidad, [SECURITY.md](SECURITY.md).

Cada versión trae la huella SHA-256 de su APK en las notas, para comprobar la descarga.

## Colaboradores

Gracias a quienes han aportado a Amaranto.

<a href="https://github.com/Solais22/amaranto/graphs/contributors"><img src="https://contrib.rocks/image?repo=Solais22/amaranto" alt="Colaboradores de Amaranto"></a>

Si quieres ayudar con código, pruebas, ideas o errores encontrados, lee [CONTRIBUTING.md](CONTRIBUTING.md).

## Créditos

- Las funciones toman como referencia a [WordCraft](https://github.com/storytold/wordcraft). El
  código de Amaranto es propio.
- Letras [Carlito](https://github.com/googlefonts/carlito),
  [Arimo](https://github.com/googlefonts/arimo) e [Inter](https://github.com/rsms/inter), con la
  licencia SIL Open Font 1.1 ([textos](licencias)).

## Licencia

Copyright 2026 Solais22 y colaboradores de Amaranto. Código abierto con la
[licencia Apache 2.0](LICENSE). Quien proponga cambios para este proyecto los entrega bajo la misma
licencia, salvo que indique otra cosa.

## Aviso

- Amaranto es un proyecto independiente: no tiene relación con Microsoft ni con otros editores.
  Word es una marca de Microsoft.
- Es gratuito. Si alguien te lo cobra, no es la distribución oficial: descárgalo solo de
  [Releases](../../releases).
- Se ofrece tal cual, sin garantía. Guarda copias de tus documentos importantes.
- Para avisar de un problema de seguridad, usa [SECURITY.md](SECURITY.md).

> [!TIP]
> Si Amaranto te sirve, deja una estrella al repositorio: ayuda a que más gente lo encuentre.
