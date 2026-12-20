# Cómo contribuir a Amaranto

¡Gracias por querer ayudar! Amaranto es un editor de documentos para Android, escrito en Kotlin y
Jetpack Compose, con licencia Apache 2.0.

## Antes de empezar

- Para errores y sugerencias abre una [incidencia](../../issues/new/choose).
- Para un cambio grande, abre primero una incidencia y cuenta qué quieres hacer.
- La estructura del código, la compilación y las pruebas están en [docs/DESARROLLO.md](docs/DESARROLLO.md).
- Lo planeado está en [docs/HOJA-DE-RUTA.md](docs/HOJA-DE-RUTA.md).

## Reglas del proyecto

- **Código propio.** Otros editores sirven de referencia para saber *qué* funciones existen, pero no
  se copia su código, sus nombres ni su estructura. Ver [docs/AUDITORIA-ORIGINALIDAD.md](docs/AUDITORIA-ORIGINALIDAD.md).
- **Español.** Textos de la interfaz, comentarios y documentación en español.
- **Diseño.** Nada de medidas sueltas: usa los valores de `GlassTokens`.
- **Botones reales.** Solo se añade un botón si ejecuta una orden real.
- **Pruebas.** La lógica de `core/` (Kotlin puro) debe llevar pruebas. Se corren con `./gradlew test`
  o con `tools/verificar.sh` sin Gradle.
- **Versión.** Si tu cambio se publica, añade `docs/versiones/<versión>.md`, sube `versionCode` y
  `versionName` en `app/build.gradle.kts`, marca la hoja de ruta y ejecuta
  `python3 tools/generar_changelog.py`.

## Proponer un cambio

La rama `main` la mantiene su autor: nadie sube directamente a ella. Cada cambio entra por un pull request, y solo cuando el autor lo revisa y lo acepta. Si quieres aportar algo, cuéntalo primero en una incidencia.

1. Haz un fork y crea una rama con un nombre claro.
2. Cambia lo necesario, con pruebas.
3. Abre un pull request y rellena la plantilla.

Al enviar un cambio aceptas que se entregue bajo la [licencia Apache 2.0](LICENSE) del proyecto.
