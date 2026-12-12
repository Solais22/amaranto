# Auditoría de originalidad (0.52)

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

## Límites de esta auditoría
- No se comparó el código línea a línea contra proyectos externos con una herramienta; se apoya en el historial del proyecto y en las notas de versión.
- No se verificó la licencia de las dependencias transitivas que Gradle trae de las bibliotecas anteriores.
- No es asesoramiento jurídico.
