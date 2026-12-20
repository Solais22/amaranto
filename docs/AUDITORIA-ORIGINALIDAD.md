# Auditoría de originalidad (0.52 y revisión 0.53–0.86)

Revisión hecha sobre el repositorio en la versión 0.52. Solo recoge lo que se pudo comprobar en los archivos.

## Código
- El código fuente de los módulos `core/*`, `feature/*`, `data` y `app` se escribió para este proyecto y se publica con Apache 2.0 (`LICENSE`, `NOTICE`).
- WordCraft (storytold) se usó solo como referencia de **qué funciones existen** en un procesador de textos. El crédito está en Acerca de (`AboutScreen.kt`) y en `THIRD-PARTY-NOTICES.md`. Desde la 0.41 los identificadores de comandos son propios y están en español (`docs/versiones/0.41.0.md`).
- Los lectores y escritores de .docx, .odt, .rtf y HTML son propios y trabajan sobre el modelo del documento de Amaranto (`core/docx` y `core/model`).
- La gramática usa reglas propias en español (`core/model/.../review/Grammar.kt`). El tesauro no se incluye hasta tener un diccionario con licencia compatible.

## Identificadores impuestos por los formatos
Los nombres de etiquetas y atributos de OOXML (`w:p`, `w:r`, `w:pStyle`…) y de ODF vienen de los estándares públicos (ECMA-376 / ISO 29500, OASIS ODF). Son parte del formato, no de ningún programa concreto, y se usan solo en los lectores y escritores.

## Bibliotecas de terceros
Las que declara `gradle/libs.versions.toml`: AndroidX y Jetpack Compose (Apache 2.0), Hilt/Dagger (Apache 2.0), Kotlin y kotlinx.coroutines (Apache 2.0), Haze (Apache 2.0). JUnit 4 se usa solo en pruebas. Listadas en `THIRD-PARTY-NOTICES.md`.

## Letras incluidas
Carlito, Arimo e Inter (`core/designsystem/src/main/res/font`). Los metadatos de cada archivo declaran SIL Open Font License 1.1 y los textos de la licencia están en `licencias/`.
- **Hallazgo corregido en la 0.52:** las tres familias no figuraban en `THIRD-PARTY-NOTICES.md` (sí en `NOTICE`). Ya están.

## Revisión de la 0.53 a la 0.86
Hecha sobre el repositorio en la 0.86.0. Solo recoge lo comprobado en los archivos.
- **Dependencias:** `gradle/libs.versions.toml` no cambió desde la 0.53. No entró ninguna biblioteca nueva.
- **Binarios:** el único `.jar` versionado es `gradle/wrapper/gradle-wrapper.jar` (Gradle, Apache 2.0). No hay `.aar` ni `.so`.
- **Recursos nuevos:** los iconos de lanzador por color son vectores XML propios del proyecto. No se añadieron letras, diccionarios ni imágenes externas.
- **Cabeceras y créditos:** ningún `.kt` ni `.kts` lleva cabecera de copyright o licencia de terceros. Las únicas menciones a WordCraft, Word o LibreOffice son el crédito de Acerca de y dos comentarios que dicen cómo se comporta el orden de apilado.
- **Formatos:** el .docx, .odt, .rtf y HTML siguen siendo lectores y escritores propios. La propiedad `AmarantoFondoHoja` (0.86) es un nombre propio dentro de `docProps/custom.xml`.

### Lo que sigue sin comprobarse
- No hay comparación automática del código contra otros proyectos. Hace falta una herramienta de detección de similitud y acceso al código de WordCraft, que esta sesión no pudo descargar.
- Sigue sin verificarse la licencia de las dependencias transitivas de Gradle.

## Límites de la auditoría original
- No se comparó el código línea a línea contra proyectos externos con una herramienta; se apoya en el historial del proyecto y en las notas de versión.
- No se verificó la licencia de las dependencias transitivas que Gradle trae de las bibliotecas anteriores.
- No es asesoramiento jurídico.

## Anexo 0.92 a 0.94: el icono
- El dibujo del icono (la A con la flor, la hoja y la pluma; en la 0.94, la versión minimalista de la A con una hoja) lo aportó el autor del proyecto como imagen. Esta sesión no puede comprobar con qué herramienta se creó ni su historial de derechos; el autor es quien responde por él.
- Los demás colores y las variantes oscuras se generan desde ese dibujo con `tools/generar_iconos.py` (giro de matiz y curva de luces); no se añadió ninguna imagen externa más.
