# Amaranto en computadora: cuánto código se puede reutilizar

Análisis estático de la versión 0.96.0 (commit 15613e7). No se compiló nada para escritorio;
las cifras son líneas de `src/main` clasificadas por sus `import`, así que son una estimación.

## Resumen

| Grupo | Líneas | % | Qué pasa en escritorio |
|---|---:|---:|---|
| Kotlin sin dependencias de Android | 25 395 | 48 % | Se reutiliza casi directo |
| Solo Jetpack Compose | 18 168 | 34 % | Compose Multiplatform; hay que probar y ajustar |
| Atado a Android (APIs, Hilt, recursos `R`) | 9 378 | 18 % | Adaptar o reescribir |
| Total | 52 941 | 100 % | |

**Conclusión:** seguir en Kotlin. No hace falta pasar el proyecto a Rust.

## Se reutiliza casi directo

| Módulo | Líneas | Contenido |
|---|---:|---|
| `core:model` | 9 455 | Modelo del documento |
| `core:docx` | 5 983 | Formatos de archivo |
| `core:engine` | 4 810 | Motor de edición |
| `core:layout` | 2 979 | Maquetación |

Los cuatro son ya módulos Kotlin/JVM y usan `java.*`, disponible en escritorio con JVM.
Los 2 168 restantes del 48 % son archivos sueltos sin imports de Android dentro de módulos Android.

## Lo que hay que hacer

1. **Medición de texto:** escribir una versión de escritorio de `AndroidParagraphMeasurer`
   (implementa la interfaz de `core/layout/Measure.kt`). Es la pieza más delicada: de ella
   depende que las páginas se corten igual en teléfono y computadora.
2. **Dibujo del lienzo:** `DocumentDrawing.kt` y `CanvasContext.kt` (`android.graphics`).
3. **Teclado e IME:** la entrada de texto usa `android.view.inputmethod`.
4. **Exportar e imprimir:** `PdfExporter.kt` y `android.print`.
5. **Archivos e imágenes:** `Uri`, `Context` y permisos.
6. **Inyección de dependencias:** Hilt es solo Android; usar otra opción o cableado a mano.
7. **Ortografía:** el servicio `android.view.textservice` no existe en escritorio.
8. **Datos:** Room y DataStore tienen variantes multiplataforma; revisar versión por versión.

## Orden propuesto

1. Módulo `:desktop` que abra un `.docx` con los cuatro módulos puros.
2. Medidor de texto de escritorio y comparación de saltos de página con Android.
3. Lienzo de solo lectura con zoom.
4. Escritura, selección, ratón y atajos.
5. Guardar y exportar a PDF.
6. Interfaz Glass con barra acoplable (primero derecha e inferior).
