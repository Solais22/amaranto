# Avisos de terceros

El código de Amaranto es propio y se publica con licencia Apache 2.0 (ver `LICENSE`).
La aplicación se compila con las siguientes bibliotecas de otros autores, cada una con su
licencia, todas compatibles con Apache 2.0. No se incluye código copiado de ellas.

| Biblioteca | Autor | Licencia |
|---|---|---|
| Jetpack Compose, Material 3, Activity, Navigation, Lifecycle, DataStore, Room, SQLite | Google / AOSP | Apache 2.0 |
| Hilt y Dagger | Google | Apache 2.0 |
| Kotlin y kotlinx.coroutines | JetBrains | Apache 2.0 |
| Haze (desenfoque de cristal) | Chris Banes | Apache 2.0 |
| Letras Carlito, Arimo e Inter (se distribuyen dentro de la app) | The Carlito / Arimo / Inter Project Authors | SIL Open Font License 1.1 (textos en `licencias/`) |

Las pruebas usan JUnit 4 (Eclipse Public License 1.0), que no se distribuye dentro de la app.

El formato de Word (.docx, OOXML) es un estándar público (ECMA-376 / ISO 29500); Amaranto lo lee
y lo escribe con código propio. WordCraft (storytold, Apache-2.0 o MIT) se consultó solo para saber qué funciones existen en un
procesador de textos; no se copió código, estructura ni nombres de comandos (desde la 0.41 los
identificadores de comandos son propios, en español).
