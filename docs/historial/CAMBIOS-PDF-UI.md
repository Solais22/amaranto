# Cambios pedidos en «Amaranto · Análisis de UI y prompt»

El 29 de noviembre de 2026 se recibieron un PDF de 14 páginas y dos videos con errores, funciones
que faltan y una propuesta visual. Aquí queda qué se hizo y en qué etapa entra lo demás. Las
etapas siguen siendo las de siempre; **el rediseño visual va al final**.

## Errores corregidos

Corregidos en el código; falta probarlos en un teléfono.

| Problema | Causa | Corrección |
|---|---|---|
| El gesto Atrás mostraba la pantalla anterior nada más empezar y la barra seguía en otra pestaña | El gesto recorre la transición según avanza el dedo, y los resortes hacen casi todo el camino al principio | Transición lineal para el gesto: la pantalla actual sigue visible, se encoge en proporción y solo se desvanece al final |
| «Continuar editando» tapaba las listas | La mini barra salía en las cuatro pestañas | Solo en Inicio; las demás reservan el hueco de la navegación |
| Saludo con «Nombre» | Era el valor por omisión del perfil | Sin nombre, se saluda sin él |
| Glass marcado como «Beta» y en segundo lugar | Texto de la primera entrega | Va primero, con «Predeterminado» |
| No se veía el porcentaje al hacer zoom | No había indicador | Aparece al pellizcar y 1,2 s después; al tocarlo alterna hoja completa y texto al ancho |

El hueco bajo la hoja en el video de zoom ocurre con un documento de **una sola página** más baja
que la pantalla. Con varias páginas el desplazamiento ya es continuo. Quitar el marco y llevar la
hoja de borde a borde se dejó primero para el rediseño visual; se adelantó al probar la etapa 2.3
(ver [REVISION-ETAPA-2.3.md](REVISION-ETAPA-2.3.md)).

La vuelta al cancelar el gesto la anima Navigation Compose de forma lineal, no con el resorte que
propone el PDF.

## Funciones que faltan, por etapa

La etapa 2.3 ya está programada. Qué entró y qué no de su fila está en
[REVISION-ETAPA-2.3.md](REVISION-ETAPA-2.3.md).

«Ya hay comando» significa que el motor sabe hacerlo y falta el botón.

| Etapa | Qué entra del PDF |
|---|---|
| 2.3 Cinta | Selector de pestañas y panel. Píldora sobre el teclado con dos páginas y «más», que sustituye a la barra B/I/U y a la hoja «Formato». Barra superior con buscar, ajustar al ancho y deshacer. Inicio: fuente, tamaño, color, resaltado, sub y superíndice, borrar formato (ya hay comando), sangrías, formato de párrafo, estilos, buscar y reemplazar; dirección del texto (nuevo). Disposición: márgenes predefinidos, orientación y tamaños, incluido JIS B4 (ya hay comando de página); columnas y saltos. Insertar: tabla con filas y columnas, imagen, salto de página, encabezado, pie y número de página (ya hay comando); página en blanco, vínculo. Vista: acercar, alejar, deslizador y rango de 25 % a 500 %; interruptor «Mostrar indicador de zoom» |
| 2.4 Archivos (el guardado, el título y la papelera ya están) | Guardado real con «Guardado / Guardando… / Sin guardar» (sustituye a «Se conserva hasta cerrar la app»), título editable, .docx, PDF, compartir, imprimir, historial, propiedades, papelera con confirmación y deshacer, estados vacíos, de carga y de error |
| 3.1 Revisar | Ortografía e idioma, leer en voz alta (nuevo), contar palabras, comentarios, control de cambios, modos de revisión, aceptar y rechazar |
| 3.2 Objetos y vistas | Formas, cuadros de texto, ajuste de imágenes, columnas, vista móvil y de impresión, panel de títulos. **Dibujar** (nuevo): dedo o lápiz, borrador, pluma, marcador, color y grosor |
| 3.3 | Además de lo ya previsto: escanear documento con la cámara (nuevo) |
| 3.4 Pulido | Contraste, TalkBack, áreas táctiles, 60 fps en desplazamiento y zoom |
| Ajustes (junto con la etapa que los use) | Unidad cm o pulgadas y tamaño de página predeterminado |
| **Rediseño visual (al final)** | Guinda y tema claro por defecto, la misma paleta ordenada en claro y oscuro, Material con superficies planas, «Hoja siempre blanca» y el aspecto de la píldora y la cinta |

El PDF propone empezar por el tema guinda; se deja para el final por decisión de quien dirige el
proyecto. La cinta y la píldora de la etapa 2.3 se harán con los tokens actuales, para cambiar
después solo el aspecto.
