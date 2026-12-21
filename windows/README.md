# Amaranto para Windows

Versión de escritorio. Usa los mismos módulos `core:model`, `core:engine`, `core:layout` y
`core:docx` que la de Android.

## Versión 0.1.0

- Abrir, crear y guardar `.docx` (al sobrescribir deja una copia `.bak`).
- Hojas con texto, listas, tablas, imágenes, encabezados y pies.
- Escribir, seleccionar con ratón o teclado, copiar, pegar, deshacer y rehacer.
- Negrita, cursiva, subrayado, tachado, fuente, tamaño, alineación, viñetas y sangrías.
- Zoom de 40 % a 300 %.
- Atajos de Word (Ctrl+B, Ctrl+I, Ctrl+U, Ctrl+S, Ctrl+O, Ctrl+Z…).

## Todavía no

- Tabuladores propios, letra capital y texto ajustado al contorno.
- Las acentuadas con métodos de entrada (IME) para chino o japonés.
- Insertar imágenes o tablas, corrector, exportar a PDF.
- Copiar y pegar conservando el formato.

## Compilar (en Windows, con Java 17)

    gradlew -p windows packageExe

El instalador queda en `windows/build/compose/binaries/main/exe/`.
