# Revisión de la etapa 2.2: editor táctil de texto

Hecha el 29 de noviembre de 2026. La app compila en GitHub Actions; **nada de lo que sigue se ha
visto funcionando en un teléfono**.

## Criterios de aceptación

| Criterio | Estado |
|---|---|
| Escribir, seleccionar y mover el cursor con fluidez en un documento de 50 páginas | Programado; hay un documento de 50 páginas ("Notas de lectura"). La fluidez hay que medirla en el teléfono |
| El teclado en pantalla (IME) funciona | Conexión propia programada; la lógica de composición, borrado y selección tiene pruebas. Falta probarla con Gboard |
| El zoom rebota en los límites | Programado (0,5× a 3×); las cuentas tienen pruebas. Falta sentirlo en el teléfono |

## Lo pedido para esta etapa

| Punto | Estado |
|---|---|
| Hoja dibujada en Canvas con `StaticLayout`, sin `TextField` | Hecho |
| `InputConnection` propio | Hecho; sin probar con teclados reales |
| Cursor, asas, lupa, dos y tres toques, menú al mantener presionado | Hecho; la lupa no existe antes de Android 9 |
| Barra sobre el teclado: B, I, U, listas, deshacer y ocultar | Hecho, con animación de resorte |
| Paginación en segundo plano con caché; dibujar páginas visibles ±1 | Hecho |
| Teclado físico y atajos | Hecho; sin probar con un teclado real |
| Zoom y desplazamiento con inercia y rebote; doble toque 100 % o ancho | Hecho; el doble toque que cambia el zoom es fuera del texto, porque sobre el texto selecciona la palabra |
| Probar con Gboard y teclado físico | **No cumplido**: aquí no hay teléfono ni emulador |

## Diferencias con la imagen de referencia

Comparación hecha leyendo el código contra la imagen del editor.

1. El subtítulo dice "Se conserva hasta cerrar la app" en lugar de "Guardado automático", porque
   todavía no se guarda en el teléfono.
2. No están las pestañas ni el panel de herramientas (etapa 2.3). El formato está en la barra del
   teclado y en "Formato…" del menú de selección.
3. Los botones redondos miden 48 dp (en la imagen, unos 40) para que se toquen bien.
4. El marco deja 16 dp a los lados y 16 dp alrededor de la hoja; en la imagen son algo mayores.
5. Las asas tienen 18 dp de diámetro, más grandes que en la imagen. Van como allí: la del final
   arriba y la del principio abajo.
6. El indicador de página queda en el borde inferior del marco.
7. El marco y la barra del teclado son translúcidos sin desenfoque; el menú de selección es casi
   opaco para que se lea sobre la hoja blanca.
8. El contenido de los documentos de ejemplo no es el de la imagen.

## API usadas

Compose queda fijado por el BOM 2026.11.01; el resto de versiones no cambió desde la entrega 1.

| API | De | Notas |
|---|---|---|
| `PlatformTextInputModifierNode`, `establishTextInputSession`, `PlatformTextInputMethodRequest` | Compose UI | Estables en esta versión; en versiones anteriores eran experimentales o tenían otra forma |
| `FocusEventModifierNode`, `FocusRequester`, `onKeyEvent`, `Layout`, `positionInWindow` | Compose UI | |
| `awaitEachGesture`, `calculateZoom`/`Pan`/`Centroid`, `VelocityTracker.addPointerInputChange` | Compose | |
| `Modifier.magnifier` | Compose foundation | Sin efecto antes de Android 9 |
| `Animatable`, `animateDecay`, `rememberSplineBasedDecay`, `AnimatedVisibility` | Compose animation | |
| `snapshotFlow`, `derivedStateOf`, `withFrameNanos` | Compose runtime | |
| `StaticLayout.Builder`, `LeadingMarginSpan`, `TabStopSpan`, `LineHeightSpan` | Android | El justificado se corrige a mano al situar el cursor porque cambia entre versiones: dudoso hasta probarlo |
| `BaseInputConnection`, `InputMethodManager` | Android | Cada teclado usa la conexión a su manera: es la parte con más riesgo |
| `getSurroundingText`, `takeSnapshot`, `replaceText` de `InputConnection` | Android 12, 13 y 14 | Solo las llama el sistema en esas versiones o posteriores |
| `ClipboardManager` | Android | Solo texto sin formato hacia otras apps |

## Compilación por módulos

GitHub Actions compila todos los módulos. Dependencias nuevas declaradas en Gradle:

- `core:layout` (nuevo) expone `core:model`.
- `data` expone `core:model`.
- `feature:editor` usa `core:model`, `core:engine`, `core:layout` y `activity-compose`.

## Pendiente conocido

Ver "Limitaciones actuales" en el README. Además:

- Las medidas de rendimiento (menos de 16 ms por tecla) y la cobertura de pruebas se piden más
  adelante y no se han medido.
- Las pruebas no cubren la parte de Android del editor (dibujo, gestos y conexión con el teclado).

## Cómo probar

La tabla "Qué probar en el teléfono" del README.

## Archivos de la etapa

`N` es nuevo y `M` modificado.

```
M  core/designsystem/src/main/kotlin/com/amaranto/core/designsystem/icons/AmarantoIcons.kt
M  core/designsystem/src/main/kotlin/com/amaranto/core/designsystem/tokens/GlassTokens.kt
M  core/designsystem/src/main/kotlin/com/amaranto/core/designsystem/tokens/MotionTokens.kt
M  core/engine/src/main/kotlin/com/amaranto/core/engine/command/CommandArgs.kt
N  core/engine/src/main/kotlin/com/amaranto/core/engine/input/EditorSession.kt
N  core/engine/src/main/kotlin/com/amaranto/core/engine/input/Keys.kt
N  core/engine/src/main/kotlin/com/amaranto/core/engine/input/TextIndex.kt
M  core/engine/src/main/kotlin/com/amaranto/core/engine/text/TextCommands.kt
N  core/engine/src/test/kotlin/com/amaranto/core/engine/EditorSessionTest.kt
N  core/engine/src/test/kotlin/com/amaranto/core/engine/KeysTest.kt
M  core/engine/src/test/kotlin/com/amaranto/core/engine/RandomEditingTest.kt
N  core/layout/build.gradle.kts
N  core/layout/src/main/kotlin/com/amaranto/core/layout/DocumentLayout.kt
N  core/layout/src/main/kotlin/com/amaranto/core/layout/LayoutEngine.kt
N  core/layout/src/main/kotlin/com/amaranto/core/layout/LayoutUnits.kt
N  core/layout/src/main/kotlin/com/amaranto/core/layout/Measure.kt
N  core/layout/src/main/kotlin/com/amaranto/core/layout/RequestBuilder.kt
N  core/layout/src/main/kotlin/com/amaranto/core/layout/ViewportMath.kt
N  core/layout/src/test/kotlin/com/amaranto/core/layout/DocumentLayoutTest.kt
N  core/layout/src/test/kotlin/com/amaranto/core/layout/Fixtures.kt
N  core/layout/src/test/kotlin/com/amaranto/core/layout/LayoutEngineTest.kt
N  core/layout/src/test/kotlin/com/amaranto/core/layout/ViewportMathTest.kt
M  data/build.gradle.kts
M  data/src/main/kotlin/com/amaranto/data/documents/DocumentRepository.kt
M  data/src/main/kotlin/com/amaranto/data/documents/InMemoryDocumentRepository.kt
N  data/src/main/kotlin/com/amaranto/data/documents/SampleContent.kt
M  data/src/main/kotlin/com/amaranto/data/documents/SampleDocuments.kt
M  data/src/test/kotlin/com/amaranto/data/documents/InMemoryDocumentRepositoryTest.kt
M  feature/editor/build.gradle.kts
M  feature/editor/src/main/kotlin/com/amaranto/feature/editor/EditorScreen.kt
M  feature/editor/src/main/kotlin/com/amaranto/feature/editor/EditorViewModel.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/canvas/CanvasContext.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/canvas/CanvasGestures.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/canvas/DocumentDrawing.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/canvas/ViewportState.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/input/DocumentInput.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/input/EditorInputConnection.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/input/HardwareKeys.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/input/InputController.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/input/SystemClipboard.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/text/AndroidParagraphMeasurer.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/CommandButton.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/ContextMenu.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/DocumentSheet.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/EditorBounds.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/EditorSheets.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/EditorTopBar.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/EditorUiState.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/FindBar.kt
N  feature/editor/src/main/kotlin/com/amaranto/feature/editor/ui/KeyboardBar.kt
M  settings.gradle.kts
M  tools/verificar.sh
M  .github/workflows/compilar-apk.yml
M  README.md
N  REVISION-ETAPA-2.2.md
```
