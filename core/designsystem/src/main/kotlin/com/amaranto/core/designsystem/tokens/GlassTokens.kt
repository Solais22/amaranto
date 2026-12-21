package com.amaranto.core.designsystem.tokens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Todos los valores visuales de la app. Si un componente necesita un valor nuevo,
 * se agrega aquí primero.
 */
object GlassTokens {

    object Colors {
        // Fondo oscuro: degradado diagonal lila → azul violeta.
        val DarkBackgroundTop = Color(0xFFA78BE8)
        val DarkBackgroundMiddle = Color(0xFF5B62D6)
        val DarkBackgroundBottom = Color(0xFF3B3BA8)

        // Fondo claro: los mismos tonos en pastel.
        val LightBackgroundTop = Color(0xFFEDE6FF)
        val LightBackgroundMiddle = Color(0xFFDCE0FF)
        val LightBackgroundBottom = Color(0xFFCFD6FA)

        // AMOLED: negro puro con manchas muy tenues.
        val AmoledBackground = Color(0xFF000000)

        val BlobPink = Color(0xFFD98BEA)
        val BlobSky = Color(0xFF5C8CE8)

        val OnDark = Color(0xFFFFFFFF)
        val OnLight = Color(0xFF1C1745)
        val GlassWhite = Color(0xFFFFFFFF)

        // Superficies opacas (hojas y estilo Material).
        val SheetDark = Color(0xFF3D3A8C)
        val SheetAmoled = Color(0xFF121218)
        val SheetLight = Color(0xFFF7F5FF)

        val Shadow = Color(0xFF0B0830)

        // Punto amarillo con que se ajustan las esquinas y puntas de una figura.
        val ShapeAdjust = Color(0xFFFFC107)

        // Hoja de papel de las miniaturas: siempre opaca.
        val Paper = Color(0xFFF9F8FD)
        val PaperLine = Color(0xFFCBCBE0)
        val PaperInk = Color(0xFF2A2A3D)

        // Subrayado ondulado de las dudas de gramática sobre la hoja.
        val GrammarWave = Color(0xFF2F6BFF)

        // Colores de etiqueta de las miniaturas.
        val DocBlue = Color(0xFF4FA8F0)
        val DocOrange = Color(0xFFFF9F55)
        val DocGreen = Color(0xFF55C995)
        val DocViolet = Color(0xFF7C6CFF)
        val DocPink = Color(0xFFEC6CC8)

        // Tarjeta destacada.
        val FeaturedStart = Color(0xFF6A4FD8)
        val FeaturedEnd = Color(0xFFEC7FD3)
    }

    object Alpha {
        const val FillMin = 0.08f
        const val FillMax = 0.18f
        const val LightFillMin = 0.45f
        const val LightFillMax = 0.72f
        const val Border = 0.30f
        const val LightBorder = 0.85f
        const val BorderBounceBoost = 0.25f
        const val Highlight = 0.35f
        const val ContentSecondary = 0.74f
        const val ContentTertiary = 0.56f
        const val SelectedGlow = 0.45f
        const val FaintChip = 0.10f
        const val Divider = 0.18f
        const val Shadow = 0.16f
        const val ShadowFloating = 0.24f
        const val BlobDark = 0.75f
        const val BlobLight = 0.45f
        const val BlobAmoled = 0.16f
        const val Scrim = 0.45f
        // Base oscura bajo las barras flotantes para conservar el contraste del texto.
        const val FloatingBaseMin = 0.28f
        const val FloatingBaseMax = 0.46f
        // Sin desenfoque (Android 11 o anterior) la barra es más opaca.
        const val FallbackBase = 0.86f
        const val SliderTrack = 0.28f
        const val Placeholder = 0.40f
        const val Disabled = 0.40f
        const val PaperGhost = 0.35f
        const val FeaturedHalo = 0.20f
        // Color de la hoja sobre el desenfoque: alto para leer sin esfuerzo.
        const val SheetTint = 0.92f
    }

    /** Proporciones sin unidad. */
    object Fraction {
        /** Parte de la pantalla que el panel de herramientas puede ocupar como máximo. */
        const val RibbonMaxHeight = 0.32f

        /** Hasta dónde se estira, como parte de la hoja, un objeto arrastrado fuera de ella. */
        const val ObjectStretch = 0.25f

        /** Parte de la pantalla que una hoja inferior puede ocupar como máximo. */
        const val SheetMaxHeight = 0.85f

        /** Cuánto se encoge el título grande mientras se contrae. */
        const val TitleShrink = 0.12f

        /** Parte de la contracción a partir de la cual aparece la barra con el título pequeño. */
        const val TitleCollapsedAt = 0.6f

        /** Punto de la altura donde termina el brillo del filo superior. */
        const val TopHighlightStop = 0.35f
    }

    object Radius {
        val Card = 28.dp
        val CardLarge = 32.dp
        val Bar = 26.dp
        val GroupOuter = 28.dp
        val GroupInner = 8.dp
        val Thumbnail = 6.dp
        val Sheet = 32.dp
        val PaperLine = 2.dp
    }

    object Space {
        val None = 0.dp
        val Xxs = 2.dp
        val Xs = 4.dp
        val S = 8.dp
        val M = 16.dp
        val L = 24.dp
        val Xl = 32.dp
    }

    object Blur {
        val Min = 16.dp
        val Max = 28.dp
        const val Noise = 0.04f
    }

    object Stroke {
        val Hairline = 1.dp
        val Icon = 1.8.dp
        val IconBold = 2.4.dp
        val SwatchRing = 3.dp
    }

    object Shadow {
        val Offset = 6.dp
        val Spread = 12.dp
        val OffsetFloating = 8.dp
        val SpreadFloating = 18.dp
        val Glow = 10.dp
        const val Layers = 6
    }

    object Size {
        // Alto de las vistas previas de componentes que ocupan toda la pantalla.
        val PreviewHeight = 360.dp
        val Touch = 48.dp
        val Icon = 24.dp
        val IconSmall = 20.dp
        val IconLarge = 28.dp
        val RoundButton = 48.dp
        val RoundButtonSmall = 40.dp
        val TemplateCircle = 60.dp
        val Avatar = 48.dp
        val AvatarLarge = 64.dp
        // El logo de Amaranto en «Acerca de».
        val AboutLogo = 72.dp
        val SearchHeight = 56.dp
        val ChipHeight = 40.dp
        val BadgeHeight = 24.dp
        val NavHeight = 68.dp
        val TopBar = 64.dp
        val FeaturedInnerRadius = 24.dp
        val TemplateItemWidth = 68.dp
        val NavItemHeight = 56.dp
        val MiniBarHeight = 64.dp
        val RowMinHeight = 72.dp
        val ThumbnailWidth = 40.dp
        val ThumbnailHeight = 52.dp
        val FeaturedMinHeight = 240.dp
        val FeaturedPaperWidth = 96.dp
        val FeaturedPaperHeight = 132.dp
        val FeaturedHalo = 128.dp
        val GridCell = 150.dp
        val GridPaperWidth = 84.dp
        val GridPaperHeight = 112.dp
        val SliderTrack = 8.dp
        val SliderThumb = 26.dp
        val ToggleWidth = 56.dp
        val ToggleHeight = 32.dp
        val ToggleKnob = 24.dp
        val Swatch = 40.dp
        /** Alto de la muestra grande del editor de color. */
        val ColorPreview = 72.dp
        /** Diámetro de la rueda de color del editor. */
        val ColorWheel = 220.dp
        /** Muestra de un estilo de tabla en la galería. */
        val LookThumbWidth = 64.dp
        val LookThumbHeight = 48.dp
        /** Diámetro del marcador sobre la rueda. */
        val WheelMarker = 20.dp
        /** Lado de cada cuadrito del fondo de ajedrez que deja ver la transparencia. */
        val Checker = 8.dp
        val SheetHandleWidth = 40.dp
        val SheetHandleHeight = 4.dp
        val SheetDismissDrag = 96.dp
        val MaxContentWidth = 640.dp
        /** Desde este ancho de pantalla (dp) se usa el diseño de tableta. */
        val TabletWidth = 600.dp
        /** Desde este ancho (dp) cabe el panel de navegación fijo junto a la hoja. */
        val WideWidth = 840.dp
        /** Ancho máximo del contenido y de las barras en una tableta. */
        val TabletContentWidth = 840.dp
        /** Ancho del panel de navegación fijo. */
        val NavPaneWidth = 300.dp
        /** Cuadro con la imagen de cada atajo en la lista de atajos. */
        val ShortcutTile = 72.dp
        /** Cuadro grande de la pantalla de detalle de un atajo. */
        val ShortcutHero = 160.dp
        /** Icono dentro del cuadro de la lista y del cuadro grande. */
        val ShortcutTileIcon = 36.dp
        val ShortcutHeroIcon = 76.dp
        /** Alto y ancho mínimo de una tecla dibujada. */
        val KeyCap = 36.dp
        val ProfileCircle = 56.dp
        val DialogMaxWidth = 400.dp
        val DialogIcon = 72.dp
        val DialogBullet = 8.dp
        val DialogProgress = 8.dp
    }

    object Type {
        // La Parte 1 pide ≈64; las imágenes de referencia muestran un título de ≈30 sp.
        val LargeTitle = 30.sp
        val LargeTitleLine = 36.sp
        val CollapsedTitle = 20.sp
        val Display = 32.sp
        val DisplayLine = 36.sp
        val Headline = 22.sp
        val HeadlineLine = 28.sp
        val Title = 18.sp
        val TitleLine = 24.sp
        val Body = 16.sp
        val BodyLine = 22.sp
        val Label = 14.sp
        val LabelLine = 18.sp
        val Caption = 12.sp
        val CaptionLine = 16.sp
    }

    /** Medidas del editor: la hoja, el cursor, las asas, la lupa y el menú. */
    object Editor {
        /** Alto del panel de herramientas en un teléfono en vertical: unas cuatro filas. */
        val RibbonMaxHeight = 232.dp
        /** Cuánto hay que deslizar la cinta para abrirla o recogerla. */
        val RibbonSwipe = 36.dp
        /** Ancho de la flecha del panel de la cinta, que apunta a la pestaña abierta. */
        val RibbonPointerWidth = 20.dp
        /** Alto de esa flecha. */
        val RibbonPointerHeight = 9.dp
        /** Alto máximo de la bandeja que se despliega sobre la píldora del teclado. */
        val TrayMaxHeight = 160.dp
        /** Lado de cada casilla de la cuadrícula de tabla y su esquina. */
        val TableCell = 28.dp
        val TableCellCorner = 6.dp
        /** Aire a los lados de la hoja ajustada: casi toca los bordes de la pantalla. */
        val PagePadding = 4.dp
        /** Aire a los lados cuando el zoom ajusta solo el texto. */
        val TextFitPadding = 12.dp
        /** Distancia mínima entre el cursor y los lados al seguirlo. */
        val RevealSide = 8.dp
        /** Hueco bajo la última hoja para que el indicador de página no tape el texto. */
        val PillSpace = 56.dp
        val PageCorner = 6.dp
        /** Distancia del borde de página al canto de la hoja, en puntos de la hoja. */
        const val PageBorderInset = 18f
        /** Tamaño máximo de la letra de la marca de agua, en puntos de la hoja. */
        const val WatermarkMaxSize = 160f
        /** Parte del ancho de la hoja que ocupa la marca de agua. */
        const val WatermarkWidthFraction = 0.78f
        /** Inclinación de la marca de agua, en grados. */
        const val WatermarkAngle = -45f
        /** Tamaño de la letra de los números de línea y su distancia al texto, en puntos de la hoja. */
        const val LineNumberSize = 9f
        const val LineNumberGap = 8f
        const val LineNumberAlpha = 0.6f
        val CaretWidth = 2.dp
        val ComposingStroke = 1.5.dp
        /** Grosor, largo de onda y altura del subrayado ondulado de gramática. */
        val GrammarStroke = 1.dp
        val GrammarWaveLength = 6.dp
        val GrammarAmplitude = 1.5.dp
        val HandleRadius = 9.dp
        val HandleTouch = 24.dp
        /** Distancia máxima entre toques seguidos para contarlos como doble o triple. */
        val MultiTapSlop = 40.dp
        /** Cuánto fuera de un párrafo sigue contando como tocar su texto. */
        val TextTouchSlack = 12.dp
        /** Cuánto invade la línea del cursor la zona táctil de su asa. */
        val HandleOverlap = 4.dp
        /** Franja junto al borde donde arrastrar una asa desplaza la hoja. */
        val AutoScrollEdge = 48.dp
        /** Avance máximo por cuadro al desplazar con una asa. */
        val AutoScrollStep = 12.dp
        /** Puntos para arrastrar columnas, filas y la tabla entera: tamaño y separación. */
        val TableDotRadius = 5.dp

        /** Puntos para cambiar el tamaño y recortar una imagen. */
        val ImageGripRadius = 6.dp
        val ImageGripTouch = 22.dp
        /** Franja, junto al borde de arriba o de abajo, donde un arrastre desplaza la hoja. */
        val DragScrollBand = 56.dp
        /** Cuánto se desplaza la hoja en cada paso de ese desplazamiento automático. */
        val DragScrollStep = 6.dp
        /** Grosor y opacidad de las líneas de la cuadrícula de la hoja. */
        val GridStroke = 0.5.dp
        const val GridAlpha = 0.12f
        val TableDotOffset = 12.dp
        val TableDotTouch = 18.dp
        /** Cuánto fuera de una línea de la tabla se puede tocar para arrastrarla. */
        val TableLineTouch = 12.dp
        val TableGuideStroke = 1.5.dp
        val TableGuideDash = 5.dp
        /** Cuánto crece el punto que se está arrastrando. */
        const val TableDotGrabbed = 1.4f
        val RevealMargin = 32.dp

        /** Lo que baja o sube la hoja cada muesca de la rueda del ratón. */
        val WheelStep = 56.dp
        val MagnifierWidth = 144.dp
        val MagnifierHeight = 56.dp
        val MagnifierLift = 64.dp
        val MagnifierElevation = 6.dp
        const val MagnifierZoom = 1.4f
        val MenuGap = 12.dp
        const val SelectionAlpha = 0.32f
        /** Cuánto se atenúa, en modo enfoque, todo menos el párrafo donde se escribe. */
        const val FocusDimAlpha = 0.62f
        /** Límites de cuánto crece o encoge el rótulo de un estilo en la galería según su tamaño. */
        const val StylePreviewMinScale = 0.9f
        const val StylePreviewMaxScale = 1.35f
        const val PlaceholderAlpha = 0.18f
        /** Opacidad de la marca de agua. */
        const val WatermarkAlpha = 0.16f
        /** Tamaño relativo de superíndices y subíndices. */
        const val ScriptScale = 0.65f
        const val SuperscriptShift = 0.38f
        const val SubscriptShift = 0.14f
    }

    /** Desplazamiento necesario para ocultar o mostrar las barras flotantes. */
    object Scroll {
        val HideDistance = 48.dp
        val ShowDistance = 24.dp
        val TitleCollapseDistance = 72.dp
    }
}
