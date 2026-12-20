# Texto para presentar Amaranto en un grupo

Texto listo para copiar y pegar. Adjunta 4 a 6 capturas: Inicio en dos o tres colores, el editor con una plantilla, el menú de Opciones con la exportación y Combinar correspondencia.

---

🌸 **Amaranto: un editor de documentos tipo Word, hecho para el celular (gratis y de código abierto)**

Hola a todos 👋 Quiero compartirles un proyecto en el que llevo trabajando: **Amaranto**, un editor de documentos para Android con hojas como las de un procesador de textos de escritorio, una cinta de herramientas pensada para los dedos y una interfaz de vidrio, con varios colores y modo claro y oscuro. Hasta el icono cambia con el color y el modo que elijas.

**🤔 ¿Por qué lo hice?**
Quería poder escribir, dar formato y entregar documentos serios desde el teléfono, sin pagar suscripciones y sin que se vea como un editor de notas.

**✨ Lo que ya hace**
📄 Edición con páginas, estilos, tablas e imágenes
🎨 8 temas de color y varios estilos de documento
🔷 Más de 100 formas con medidas reales (ej. un círculo de 4 cm de diámetro), degradados, sombra y texto dentro
✉️ Combinar correspondencia desde CSV o Excel, con etiquetas y sobres
📥 Abre .docx, .doc, .odt, .rtf, .html, .md y .txt
📤 Exporta a DOCX, PDF, TXT, MD, HTML, RTF, ODT, PNG o ZIP de páginas
📚 Biblioteca de documentos, modo lectura y modo enfoque
🛡️ Si abres un archivo desde otra app, el original queda protegido y trabajas sobre una copia
🔄 Se actualiza desde las versiones publicadas en GitHub

**🧱 ¿Cómo está hecho?**
Está hecho con Kotlin y Jetpack Compose, y dividido en módulos: el modelo del documento, el motor de edición, el cálculo de páginas y los lectores y escritores de formatos. Los módulos centrales no dependen de Android, así que se prueban de forma automática (más de 800 pruebas). Cada versión se compila y se prueba en un emulador antes de publicarse.

**🛠️ Motores propios, sin depender de librerías de documentos**
Una decisión del proyecto fue depender lo menos posible de código ajeno. Por eso hicimos nosotros mismos:
⚙️ El motor de edición y el cálculo de páginas
📄 Los lectores y escritores de DOCX, ODT, RTF, HTML y Markdown
📜 El lector de .doc antiguos (el formato binario de Word)
📊 El lector de Excel (.xlsx) para combinar correspondencia
🔷 Las más de 100 formas y su geometría
🖨️ La exportación a PDF y a imagen
De terceros solo usamos lo básico de Android (Compose, base de datos, inyección de dependencias) y una librería pequeña para el efecto de desenfoque del vidrio.

**🤖 ¿Es código original? (con honestidad)**
Lo estoy construyendo con ayuda de una IA (Claude Code), y no lo escondo. Lo que puedo decir:
✅ El código se escribe desde cero, no se copia de otros proyectos.
✅ Los motores de arriba son propios y tienen pruebas.
✅ Hice una revisión interna de originalidad y está en el repositorio.
⚠️ El estilo visual de vidrio se inspiró en otra app. Es una inspiración de estética, no código copiado.
⚠️ Todavía no hice una comparación con una herramienta automática contra otros proyectos. Es algo que quiero hacer, así que no digo "100% verificado".

**🚧 Ojo: es una versión en desarrollo**
Ya sirve para escribir y dar formato, pero todavía no tiene todo lo de Word. Puede haber errores, y algunos documentos complejos pueden verse distintos al abrirlos o exportarlos.

**🔜 Lo que viene**
📊 Gráficos
📝 Formularios
🔒 Contraseña y cifrado de documentos
🌐 Más idiomas de interfaz
♿ Mejor accesibilidad (TalkBack)
🔷 Ajustar puntos de las formas y degradados de más colores
📃 Mejor lectura de .doc (listas, imágenes y encabezados)

**📲 Descárgala y pruébala**
👉 https://github.com/Solais22/amaranto
Entra al enlace, toca "Descargar" y se instala el APK (Android 8.0 o superior). Se instala encima de la versión anterior y tus documentos se conservan.

**💬 Me ayuda mucho su opinión**
¿Qué le falta? ¿Qué se rompe? ¿Qué función les gustaría primero? Cuéntenme en los comentarios o abran un "issue" en GitHub. Y si les gusta, una ⭐ en el repositorio me ayuda un montón. ¡Gracias por leer! 🙌
