package com.amaranto.core.designsystem.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import com.amaranto.core.designsystem.tokens.GlassTokens

private const val Viewport = 24f

/** Iconos propios de trazo, dibujados sobre una cuadrícula de 24 × 24. */
object AmarantoIcons {

    val Home by lazy {
        icon("Home") {
            moveTo(3f, 11f); lineTo(12f, 3f); lineTo(21f, 11f)
            roundRect(7f, 13f, 10f, 8f, 2f)
        }
    }
    val Grid by lazy {
        icon("Grid") {
            roundRect(4f, 4f, 7f, 7f, 2.5f); roundRect(13f, 4f, 7f, 7f, 2.5f)
            roundRect(4f, 13f, 7f, 7f, 2.5f); roundRect(13f, 13f, 7f, 7f, 2.5f)
        }
    }
    val Document by lazy {
        icon("Document") {
            roundRect(5f, 3f, 14f, 18f, 3f)
            moveTo(9f, 8f); lineTo(15f, 8f)
            moveTo(9f, 12f); lineTo(15f, 12f)
            moveTo(9f, 16f); lineTo(15f, 16f)
        }
    }
    val Settings by lazy {
        icon("Settings") {
            circle(12f, 12f, 5f); circle(12f, 12f, 1.5f)
            moveTo(12f, 2.5f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(5f, 12f)
            moveTo(19f, 12f); lineTo(21.5f, 12f)
            moveTo(5.3f, 5.3f); lineTo(7f, 7f)
            moveTo(17f, 17f); lineTo(18.7f, 18.7f)
            moveTo(5.3f, 18.7f); lineTo(7f, 17f)
            moveTo(17f, 7f); lineTo(18.7f, 5.3f)
        }
    }
    val Menu by lazy {
        icon("Menu") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(6f, 12f); lineTo(18f, 12f)
            moveTo(4f, 18f); lineTo(20f, 18f)
        }
    }
    val Bell by lazy {
        icon("Bell") {
            moveTo(4f, 17f); lineTo(20f, 17f); lineTo(18f, 14f); lineTo(18f, 10f)
            curveTo(18f, 2f, 6f, 2f, 6f, 10f)
            lineTo(6f, 14f); close()
            moveTo(10f, 20.5f); curveTo(11f, 21.8f, 13f, 21.8f, 14f, 20.5f)
        }
    }
    val Search by lazy {
        icon("Search") {
            circle(10.5f, 10.5f, 6.5f)
            moveTo(15.5f, 15.5f); lineTo(21f, 21f)
        }
    }
    val Filter by lazy {
        icon("Filter") {
            moveTo(4f, 7f); lineTo(20f, 7f); circle(9f, 7f, 2f)
            moveTo(4f, 17f); lineTo(20f, 17f); circle(15f, 17f, 2f)
        }
    }
    val Edit by lazy {
        icon("Edit") {
            moveTo(4f, 20f); lineTo(5f, 15f); lineTo(16f, 4f); lineTo(20f, 8f)
            lineTo(9f, 19f); close()
            moveTo(14f, 6f); lineTo(18f, 10f)
        }
    }
    val Mail by lazy {
        icon("Mail") {
            roundRect(3f, 6f, 18f, 12f, 2f)
            moveTo(4f, 7.5f); lineTo(12f, 13f); lineTo(20f, 7.5f)
        }
    }
    val Person by lazy {
        icon("Person") {
            circle(12f, 8f, 4f)
            moveTo(4.5f, 20.5f); curveTo(5f, 13.5f, 19f, 13.5f, 19.5f, 20.5f)
        }
    }
    val Chart by lazy {
        icon("Chart") {
            roundRect(4f, 11f, 3.5f, 9f, 1.5f)
            roundRect(10.25f, 4f, 3.5f, 16f, 1.5f)
            roundRect(16.5f, 8f, 3.5f, 12f, 1.5f)
        }
    }
    val ArrowUpRight by lazy {
        icon("ArrowUpRight") {
            moveTo(7f, 17f); lineTo(17f, 7f)
            moveTo(9f, 7f); lineTo(17f, 7f); lineTo(17f, 15f)
        }
    }
    val Plus by lazy {
        icon("Plus") {
            moveTo(12f, 4f); lineTo(12f, 20f)
            moveTo(4f, 12f); lineTo(20f, 12f)
        }
    }
    val Back by lazy { icon("Back") { moveTo(15f, 4f); lineTo(7f, 12f); lineTo(15f, 20f) } }
    val ChevronRight by lazy { icon("ChevronRight") { moveTo(9f, 5f); lineTo(16f, 12f); lineTo(9f, 19f) } }
    val Check by lazy { icon("Check") { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f) } }
    val Close by lazy {
        icon("Close") {
            moveTo(6f, 6f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(6f, 18f)
        }
    }
    val More by lazy {
        icon("More") { circle(12f, 5f, 1.2f); circle(12f, 12f, 1.2f); circle(12f, 19f, 1.2f) }
    }
    val Star by lazy { icon("Star") { star() } }
    val StarFilled by lazy { icon("StarFilled", filled = true) { star() } }
    val Share by lazy {
        icon("Share") {
            circle(18f, 5f, 2.5f); circle(6f, 12f, 2.5f); circle(18f, 19f, 2.5f)
            moveTo(8.3f, 10.7f); lineTo(15.7f, 6.3f)
            moveTo(8.3f, 13.3f); lineTo(15.7f, 17.7f)
        }
    }
    val Trash by lazy {
        icon("Trash") {
            moveTo(4f, 6.5f); lineTo(20f, 6.5f)
            moveTo(9f, 6f); lineTo(10f, 3.5f); lineTo(14f, 3.5f); lineTo(15f, 6f)
            moveTo(6f, 7f); lineTo(7f, 20.5f); lineTo(17f, 20.5f); lineTo(18f, 7f)
        }
    }
    val Copy by lazy {
        icon("Copy") {
            roundRect(8f, 8f, 12f, 13f, 2.5f)
            moveTo(5f, 15f); lineTo(4f, 15f); lineTo(4f, 3f); lineTo(15f, 3f); lineTo(15f, 5f)
        }
    }
    val Palette by lazy {
        icon("Palette") {
            circle(12f, 12f, 9f)
            circle(8f, 10f, 1f); circle(12f, 7.5f, 1f); circle(16f, 10f, 1f); circle(14f, 16f, 1.5f)
        }
    }
    val Text by lazy {
        icon("Text") {
            moveTo(5f, 7f); lineTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 7f)
            moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(9f, 19f); lineTo(15f, 19f)
        }
    }
    val Save by lazy {
        icon("Save") {
            roundRect(4f, 4f, 16f, 16f, 2.5f)
            moveTo(8f, 4f); lineTo(8f, 9f); lineTo(15f, 9f); lineTo(15f, 4f)
            roundRect(8f, 13f, 8f, 7f, 1f)
        }
    }
    val Image by lazy {
        icon("Image") {
            roundRect(3f, 4f, 18f, 16f, 2.5f)
            circle(9f, 9.5f, 1.6f)
            moveTo(3.5f, 17.5f); lineTo(9f, 13f); lineTo(13f, 16f); lineTo(16f, 13.5f); lineTo(20.5f, 17.5f)
        }
    }
    val Download by lazy {
        icon("Download") {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(7f, 10.5f); lineTo(12f, 15.5f); lineTo(17f, 10.5f)
            moveTo(5f, 20f); lineTo(19f, 20f)
        }
    }
    val Print by lazy {
        icon("Print") {
            moveTo(7f, 9f); lineTo(7f, 3.5f); lineTo(17f, 3.5f); lineTo(17f, 9f)
            roundRect(3f, 9f, 18f, 8f, 2.5f)
            roundRect(7f, 14f, 10f, 6.5f, 1f)
        }
    }
    val FolderOpen by lazy {
        icon("FolderOpen") {
            moveTo(3f, 18f); lineTo(3f, 6f); lineTo(9f, 6f); lineTo(11f, 8.5f); lineTo(18f, 8.5f); lineTo(18f, 11f)
            moveTo(3f, 18f); lineTo(6f, 11f); lineTo(21.5f, 11f); lineTo(18.5f, 18f); close()
        }
    }
    val Cloud by lazy {
        icon("Cloud") {
            moveTo(7f, 19f); curveTo(1f, 19f, 2f, 10.5f, 7f, 11f)
            curveTo(8f, 3.5f, 17f, 4.5f, 17.5f, 11f)
            curveTo(23f, 11f, 23f, 19f, 17f, 19f); close()
        }
    }
    val Logs by lazy {
        icon("Logs") {
            circle(5f, 6f, 1f); circle(5f, 12f, 1f); circle(5f, 18f, 1f)
            moveTo(9f, 6f); lineTo(20f, 6f)
            moveTo(9f, 12f); lineTo(20f, 12f)
            moveTo(9f, 18f); lineTo(20f, 18f)
        }
    }
    val Info by lazy {
        icon("Info") {
            circle(12f, 12f, 9f)
            moveTo(12f, 11f); lineTo(12f, 16.5f)
            moveTo(12f, 7.5f); lineTo(12f, 7.7f)
        }
    }
    val Heart by lazy {
        icon("Heart") {
            moveTo(12f, 20f)
            curveTo(-1f, 11f, 6f, 0.5f, 12f, 7f)
            curveTo(18f, 0.5f, 25f, 11f, 12f, 20f)
            close()
        }
    }
    val Bold by lazy {
        icon("Bold") {
            moveTo(7f, 5f); lineTo(13f, 5f); curveTo(18f, 5f, 18f, 11.5f, 13f, 11.5f); lineTo(7f, 11.5f)
            moveTo(7f, 11.5f); lineTo(14f, 11.5f); curveTo(19.5f, 11.5f, 19.5f, 19f, 14f, 19f); lineTo(7f, 19f)
            moveTo(7f, 5f); lineTo(7f, 19f)
        }
    }
    val Italic by lazy {
        icon("Italic") {
            moveTo(10f, 5f); lineTo(18f, 5f)
            moveTo(6f, 19f); lineTo(14f, 19f)
            moveTo(14f, 5f); lineTo(10f, 19f)
        }
    }
    val Underline by lazy {
        icon("Underline") {
            moveTo(7f, 4f); lineTo(7f, 11f); curveTo(7f, 18f, 17f, 18f, 17f, 11f); lineTo(17f, 4f)
            moveTo(6f, 20.5f); lineTo(18f, 20.5f)
        }
    }
    val Strikethrough by lazy {
        icon("Strikethrough") {
            moveTo(17f, 7f); curveTo(15f, 3.5f, 7f, 4f, 7.5f, 8.5f)
            moveTo(16.5f, 15f); curveTo(17.5f, 20f, 9f, 21f, 7f, 17f)
            moveTo(4f, 12f); lineTo(20f, 12f)
        }
    }
    val BulletList by lazy {
        icon("BulletList") {
            circle(5f, 7f, 1.2f); circle(5f, 12f, 1.2f); circle(5f, 17f, 1.2f)
            moveTo(10f, 7f); lineTo(20f, 7f)
            moveTo(10f, 12f); lineTo(20f, 12f)
            moveTo(10f, 17f); lineTo(20f, 17f)
        }
    }
    val NumberedList by lazy {
        icon("NumberedList") {
            moveTo(4f, 5.5f); lineTo(5.5f, 4.5f); lineTo(5.5f, 9f)
            moveTo(4f, 15f); curveTo(5f, 13.5f, 7.5f, 14.5f, 6f, 16.5f); lineTo(4f, 19f); lineTo(7f, 19f)
            moveTo(11f, 7f); lineTo(20f, 7f)
            moveTo(11f, 17f); lineTo(20f, 17f)
        }
    }
    val AlignStart by lazy {
        icon("AlignStart") {
            moveTo(4f, 6f); lineTo(20f, 6f); moveTo(4f, 10f); lineTo(14f, 10f)
            moveTo(4f, 14f); lineTo(20f, 14f); moveTo(4f, 18f); lineTo(14f, 18f)
        }
    }
    val AlignCenter by lazy {
        icon("AlignCenter") {
            moveTo(4f, 6f); lineTo(20f, 6f); moveTo(7f, 10f); lineTo(17f, 10f)
            moveTo(4f, 14f); lineTo(20f, 14f); moveTo(7f, 18f); lineTo(17f, 18f)
        }
    }
    val AlignEnd by lazy {
        icon("AlignEnd") {
            moveTo(4f, 6f); lineTo(20f, 6f); moveTo(10f, 10f); lineTo(20f, 10f)
            moveTo(4f, 14f); lineTo(20f, 14f); moveTo(10f, 18f); lineTo(20f, 18f)
        }
    }
    val Justify by lazy {
        icon("Justify") {
            moveTo(4f, 6f); lineTo(20f, 6f); moveTo(4f, 10f); lineTo(20f, 10f)
            moveTo(4f, 14f); lineTo(20f, 14f); moveTo(4f, 18f); lineTo(20f, 18f)
        }
    }
    val Undo by lazy {
        icon("Undo") {
            moveTo(9f, 5f); lineTo(4f, 10f); lineTo(9f, 15f)
            moveTo(4f, 10f); lineTo(14f, 10f); curveTo(22f, 10f, 22f, 19f, 14f, 19f); lineTo(11f, 19f)
        }
    }
    val Redo by lazy {
        icon("Redo") {
            moveTo(15f, 5f); lineTo(20f, 10f); lineTo(15f, 15f)
            moveTo(20f, 10f); lineTo(10f, 10f); curveTo(2f, 10f, 2f, 19f, 10f, 19f); lineTo(13f, 19f)
        }
    }
    val KeyboardHide by lazy {
        icon("KeyboardHide") {
            roundRect(3f, 4f, 18f, 11f, 2.5f)
            moveTo(7f, 8f); lineTo(7.2f, 8f); moveTo(12f, 8f); lineTo(12.2f, 8f); moveTo(17f, 8f); lineTo(17.2f, 8f)
            moveTo(8f, 11.5f); lineTo(16f, 11.5f)
            moveTo(9f, 18f); lineTo(12f, 21f); lineTo(15f, 18f)
        }
    }
    val ChevronUp by lazy { icon("ChevronUp") { moveTo(5f, 15f); lineTo(12f, 8f); lineTo(19f, 15f) } }
    val ChevronDown by lazy { icon("ChevronDown") { moveTo(5f, 9f); lineTo(12f, 16f); lineTo(19f, 9f) } }
    val Cut by lazy {
        icon("Cut") {
            circle(6f, 18f, 2.5f); circle(18f, 18f, 2.5f)
            moveTo(7.5f, 16f); lineTo(17f, 4f)
            moveTo(16.5f, 16f); lineTo(7f, 4f)
        }
    }
    val Paste by lazy {
        icon("Paste") {
            roundRect(5f, 5f, 14f, 16f, 2.5f)
            roundRect(9f, 3f, 6f, 4f, 1f)
            moveTo(9f, 12f); lineTo(15f, 12f); moveTo(9f, 16f); lineTo(15f, 16f)
        }
    }
    val SelectAll by lazy {
        icon("SelectAll") {
            moveTo(4f, 8f); lineTo(4f, 4f); lineTo(8f, 4f); moveTo(16f, 4f); lineTo(20f, 4f); lineTo(20f, 8f)
            moveTo(20f, 16f); lineTo(20f, 20f); lineTo(16f, 20f); moveTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f)
            roundRect(8f, 8f, 8f, 8f, 1.5f)
        }
    }
    val FitWidth by lazy {
        icon("FitWidth") {
            moveTo(3f, 5f); lineTo(3f, 19f); moveTo(21f, 5f); lineTo(21f, 19f)
            moveTo(7f, 12f); lineTo(17f, 12f)
            moveTo(9.5f, 9f); lineTo(6.5f, 12f); lineTo(9.5f, 15f)
            moveTo(14.5f, 9f); lineTo(17.5f, 12f); lineTo(14.5f, 15f)
        }
    }
    val ActualSize by lazy {
        icon("ActualSize") {
            roundRect(3f, 5f, 18f, 14f, 3f)
            moveTo(7.5f, 10f); lineTo(9f, 9f); lineTo(9f, 15f)
            moveTo(15f, 10f); lineTo(16.5f, 9f); lineTo(16.5f, 15f)
            moveTo(12f, 10.5f); lineTo(12f, 10.6f); moveTo(12f, 13.5f); lineTo(12f, 13.6f)
        }
    }
    val Minus by lazy { icon("Minus") { moveTo(5f, 12f); lineTo(19f, 12f) } }
    val Superscript by lazy {
        icon("Superscript") {
            moveTo(4f, 8f); lineTo(13f, 19f); moveTo(13f, 8f); lineTo(4f, 19f)
            moveTo(16f, 5f); curveTo(17f, 3f, 21f, 4f, 19.5f, 6.5f); lineTo(16f, 10f); lineTo(20.5f, 10f)
        }
    }
    val Subscript by lazy {
        icon("Subscript") {
            moveTo(4f, 5f); lineTo(13f, 16f); moveTo(13f, 5f); lineTo(4f, 16f)
            moveTo(16f, 15f); curveTo(17f, 13f, 21f, 14f, 19.5f, 16.5f); lineTo(16f, 20f); lineTo(20.5f, 20f)
        }
    }
    val Uppercase by lazy {
        icon("Uppercase") {
            moveTo(2.5f, 18f); lineTo(6.25f, 6f); lineTo(10f, 18f); moveTo(3.9f, 13.5f); lineTo(8.6f, 13.5f)
            moveTo(14f, 18f); lineTo(17.75f, 6f); lineTo(21.5f, 18f); moveTo(15.4f, 13.5f); lineTo(20.1f, 13.5f)
        }
    }
    val Lowercase by lazy {
        icon("Lowercase") {
            circle(6.25f, 14.5f, 3.5f); moveTo(9.75f, 11f); lineTo(9.75f, 18f)
            circle(17.25f, 14.5f, 3.5f); moveTo(20.75f, 11f); lineTo(20.75f, 18f)
        }
    }
    val Capitalize by lazy {
        icon("Capitalize") {
            moveTo(2.5f, 18f); lineTo(7.25f, 6f); lineTo(12f, 18f); moveTo(4.4f, 13.5f); lineTo(10.1f, 13.5f)
            circle(17.75f, 14.5f, 3.5f); moveTo(21.25f, 11f); lineTo(21.25f, 18f)
        }
    }
    val TextColor by lazy {
        icon("TextColor") {
            moveTo(6.5f, 16f); lineTo(12f, 3.5f); lineTo(17.5f, 16f)
            moveTo(8.5f, 11.5f); lineTo(15.5f, 11.5f)
        }
    }
    val Pen by lazy {
        icon("Pen") {
            moveTo(4f, 20f); lineTo(5.2f, 15.5f); lineTo(16f, 4.7f); lineTo(19.3f, 8f); lineTo(8.5f, 18.8f); close()
            moveTo(13.5f, 7.2f); lineTo(16.8f, 10.5f)
        }
    }
    val Eraser by lazy {
        icon("Eraser") {
            moveTo(8f, 19f); lineTo(3.5f, 14.5f); lineTo(13.5f, 4.5f); lineTo(20.5f, 11.5f); lineTo(13f, 19f); close()
            moveTo(8.5f, 9.5f); lineTo(15.5f, 16.5f)
            moveTo(8f, 19f); lineTo(20f, 19f)
        }
    }
    val Highlighter by lazy {
        icon("Highlighter") {
            moveTo(9f, 13f); lineTo(16f, 3.5f); lineTo(20f, 6.5f); lineTo(13f, 16f); close()
            moveTo(9f, 13f); lineTo(7f, 16.5f); lineTo(11f, 16.5f); lineTo(13f, 16f)
        }
    }
    val LetterList by lazy {
        icon("LetterList") {
            moveTo(3.5f, 9f); lineTo(5.5f, 4.5f); lineTo(7.5f, 9f); moveTo(4.4f, 7.4f); lineTo(6.6f, 7.4f)
            moveTo(4f, 14.5f); lineTo(4f, 19.5f); lineTo(6f, 19.5f)
            curveTo(8f, 19.5f, 8f, 17f, 6f, 17f); lineTo(4f, 17f)
            moveTo(4f, 14.5f); lineTo(5.5f, 14.5f); curveTo(7.5f, 14.5f, 7.5f, 17f, 5.5f, 17f)
            moveTo(11f, 7f); lineTo(20f, 7f)
            moveTo(11f, 17f); lineTo(20f, 17f)
        }
    }
    val Restart by lazy {
        icon("Restart") {
            moveTo(6f, 9f); curveTo(9f, 3f, 20f, 4.5f, 20f, 12.5f); curveTo(20f, 21f, 8f, 23f, 5f, 15.5f)
            moveTo(5f, 4f); lineTo(6f, 9.5f); lineTo(11.5f, 8.5f)
        }
    }
    val IndentIncrease by lazy {
        icon("IndentIncrease") {
            moveTo(4f, 5f); lineTo(20f, 5f); moveTo(12f, 10f); lineTo(20f, 10f)
            moveTo(12f, 14f); lineTo(20f, 14f); moveTo(4f, 19f); lineTo(20f, 19f)
            moveTo(4f, 9f); lineTo(7.5f, 12f); lineTo(4f, 15f)
        }
    }
    val IndentDecrease by lazy {
        icon("IndentDecrease") {
            moveTo(4f, 5f); lineTo(20f, 5f); moveTo(12f, 10f); lineTo(20f, 10f)
            moveTo(12f, 14f); lineTo(20f, 14f); moveTo(4f, 19f); lineTo(20f, 19f)
            moveTo(7.5f, 9f); lineTo(4f, 12f); lineTo(7.5f, 15f)
        }
    }
    val FormatCopy by lazy {
        icon("FormatCopy") {
            roundRect(4f, 3.5f, 14f, 6f, 1.5f)
            moveTo(18f, 6.5f); lineTo(20.5f, 6.5f); lineTo(20.5f, 12f); lineTo(11f, 12f); lineTo(11f, 15f)
            roundRect(9.5f, 15f, 3f, 6f, 1f)
        }
    }
    val FormatPaste by lazy {
        icon("FormatPaste") {
            roundRect(4f, 3.5f, 14f, 6f, 1.5f)
            moveTo(18f, 6.5f); lineTo(20.5f, 6.5f); lineTo(20.5f, 12f); lineTo(11f, 12f); lineTo(11f, 15f)
            moveTo(11f, 15f); lineTo(11f, 21f); moveTo(8f, 18f); lineTo(11f, 21f); lineTo(14f, 18f)
        }
    }
    val FormatClear by lazy {
        icon("FormatClear") {
            moveTo(4f, 7f); lineTo(4f, 5f); lineTo(16f, 5f); lineTo(16f, 7f)
            moveTo(10f, 5f); lineTo(10f, 19f); moveTo(7.5f, 19f); lineTo(12.5f, 19f)
            moveTo(15f, 14f); lineTo(21f, 20f); moveTo(21f, 14f); lineTo(15f, 20f)
        }
    }
    val Styles by lazy {
        icon("Styles") {
            moveTo(3f, 18f); lineTo(8f, 5f); lineTo(13f, 18f); moveTo(5f, 13.5f); lineTo(11f, 13.5f)
            circle(18f, 15f, 3f); moveTo(21f, 12f); lineTo(21f, 18f)
        }
    }
    val Table by lazy {
        icon("Table") {
            roundRect(3f, 4f, 18f, 16f, 2.5f)
            moveTo(3f, 9.5f); lineTo(21f, 9.5f); moveTo(3f, 15f); lineTo(21f, 15f)
            moveTo(9f, 4f); lineTo(9f, 20f); moveTo(15f, 4f); lineTo(15f, 20f)
        }
    }
    val TableRowAbove by lazy {
        icon("TableRowAbove") {
            roundRect(3f, 11f, 18f, 10f, 2f); moveTo(3f, 16f); lineTo(21f, 16f); moveTo(12f, 11f); lineTo(12f, 21f)
            plus(12f, 5f)
        }
    }
    val TableRowBelow by lazy {
        icon("TableRowBelow") {
            roundRect(3f, 3f, 18f, 10f, 2f); moveTo(3f, 8f); lineTo(21f, 8f); moveTo(12f, 3f); lineTo(12f, 13f)
            plus(12f, 19f)
        }
    }
    val TableColumnLeft by lazy {
        icon("TableColumnLeft") {
            roundRect(11f, 3f, 10f, 18f, 2f); moveTo(16f, 3f); lineTo(16f, 21f); moveTo(11f, 12f); lineTo(21f, 12f)
            plus(5f, 12f)
        }
    }
    val TableColumnRight by lazy {
        icon("TableColumnRight") {
            roundRect(3f, 3f, 10f, 18f, 2f); moveTo(8f, 3f); lineTo(8f, 21f); moveTo(3f, 12f); lineTo(13f, 12f)
            plus(19f, 12f)
        }
    }
    val TableDeleteRow by lazy {
        icon("TableDeleteRow") {
            roundRect(3f, 3f, 18f, 10f, 2f); moveTo(3f, 8f); lineTo(21f, 8f); moveTo(12f, 3f); lineTo(12f, 13f)
            cross(12f, 19f)
        }
    }
    val TableDeleteColumn by lazy {
        icon("TableDeleteColumn") {
            roundRect(3f, 3f, 10f, 18f, 2f); moveTo(8f, 3f); lineTo(8f, 21f); moveTo(3f, 12f); lineTo(13f, 12f)
            cross(19f, 12f)
        }
    }
    val MergeCells by lazy {
        icon("MergeCells") {
            roundRect(2.5f, 5f, 19f, 14f, 2.5f)
            moveTo(5.5f, 12f); lineTo(10f, 12f); moveTo(8f, 9.5f); lineTo(10.5f, 12f); lineTo(8f, 14.5f)
            moveTo(18.5f, 12f); lineTo(14f, 12f); moveTo(16f, 9.5f); lineTo(13.5f, 12f); lineTo(16f, 14.5f)
        }
    }
    val SplitCell by lazy {
        icon("SplitCell") {
            roundRect(2.5f, 5f, 19f, 14f, 2.5f); moveTo(12f, 5f); lineTo(12f, 19f)
            moveTo(9.5f, 12f); lineTo(5.5f, 12f); moveTo(7.5f, 9.5f); lineTo(5f, 12f); lineTo(7.5f, 14.5f)
            moveTo(14.5f, 12f); lineTo(18.5f, 12f); moveTo(16.5f, 9.5f); lineTo(19f, 12f); lineTo(16.5f, 14.5f)
        }
    }
    val PageBreak by lazy {
        icon("PageBreak") {
            moveTo(5f, 8f); lineTo(5f, 3.5f); lineTo(19f, 3.5f); lineTo(19f, 8f)
            moveTo(5f, 16f); lineTo(5f, 20.5f); lineTo(19f, 20.5f); lineTo(19f, 16f)
            moveTo(3f, 12f); lineTo(6f, 12f); moveTo(10f, 12f); lineTo(14f, 12f); moveTo(18f, 12f); lineTo(21f, 12f)
        }
    }
    val BlankPage by lazy {
        icon("BlankPage") {
            moveTo(14f, 3f); lineTo(5f, 3f); lineTo(5f, 21f); lineTo(19f, 21f); lineTo(19f, 8f); close()
            moveTo(14f, 3f); lineTo(14f, 8f); lineTo(19f, 8f)
        }
    }
    val Header by lazy {
        icon("Header") {
            roundRect(5f, 3f, 14f, 18f, 2.5f)
            moveTo(5f, 8f); lineTo(19f, 8f); moveTo(5f, 16f); lineTo(19f, 16f)
        }
    }
    val PageNumber by lazy {
        icon("PageNumber") {
            roundRect(5f, 3f, 14f, 18f, 2.5f)
            moveTo(10f, 13.5f); lineTo(14.5f, 13.5f); moveTo(9.5f, 16.5f); lineTo(14f, 16.5f)
            moveTo(11.5f, 12f); lineTo(10.5f, 18f); moveTo(14f, 12f); lineTo(13f, 18f)
        }
    }
    val Symbol by lazy {
        icon("Symbol") {
            moveTo(4f, 20f); lineTo(9f, 20f); lineTo(9f, 17.5f)
            curveTo(1.5f, 13f, 4f, 4f, 12f, 4f); curveTo(20f, 4f, 22.5f, 13f, 15f, 17.5f)
            lineTo(15f, 20f); lineTo(20f, 20f)
        }
    }
    val Calendar by lazy {
        icon("Calendar") {
            roundRect(4f, 5f, 16f, 16f, 2.5f)
            moveTo(4f, 10f); lineTo(20f, 10f); moveTo(8f, 3f); lineTo(8f, 7f); moveTo(16f, 3f); lineTo(16f, 7f)
        }
    }
    val Portrait by lazy { icon("Portrait") { roundRect(6f, 3f, 12f, 18f, 2.5f) } }
    val Landscape by lazy { icon("Landscape") { roundRect(3f, 6f, 18f, 12f, 2.5f) } }
    // --- Formas: contornos propios, con una marca de esquina que las distingue de los iconos de Office ---
    val ShapeRectangle by lazy {
        icon("ShapeRectangle") {
            roundRect(3.5f, 6f, 17f, 12f, 1f)
            moveTo(3.5f, 6f); lineTo(6.5f, 3f)
        }
    }
    val ShapeRounded by lazy {
        icon("ShapeRounded") {
            roundRect(3f, 6f, 18f, 12f, 6f)
            circle(12f, 12f, 1.2f)
        }
    }
    val ShapeOval by lazy {
        icon("ShapeOval") {
            moveTo(3f, 12f)
            arcToRelative(9f, 6f, 0f, true, true, 18f, 0f)
            arcToRelative(9f, 6f, 0f, true, true, -18f, 0f)
            close()
            moveTo(9f, 12f); lineTo(15f, 12f)
        }
    }
    val ShapeTriangle by lazy {
        icon("ShapeTriangle") {
            moveTo(12f, 4f); lineTo(21f, 19f); lineTo(3f, 19f); close()
            moveTo(12f, 10f); lineTo(12f, 14f)
        }
    }
    val ShapeLine by lazy {
        icon("ShapeLine") {
            moveTo(4f, 18f); lineTo(20f, 6f)
            circle(4f, 18f, 1.4f); circle(20f, 6f, 1.4f)
        }
    }
    val ShapeArrow by lazy {
        icon("ShapeArrow") {
            moveTo(4f, 12f); lineTo(19f, 12f)
            moveTo(14f, 6f); lineTo(20f, 12f); lineTo(14f, 18f)
            moveTo(4f, 9f); lineTo(4f, 15f)
        }
    }
    val ShapeDoubleArrow by lazy {
        icon("ShapeDoubleArrow") {
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(9f, 7f); lineTo(4f, 12f); lineTo(9f, 17f)
            moveTo(15f, 7f); lineTo(20f, 12f); lineTo(15f, 17f)
        }
    }
    val ShapeDiamond by lazy {
        icon("ShapeDiamond") {
            moveTo(12f, 3f); lineTo(21f, 12f); lineTo(12f, 21f); lineTo(3f, 12f); close()
            moveTo(12f, 9f); lineTo(12f, 15f)
        }
    }
    val ShapePentagon by lazy {
        icon("ShapePentagon") {
            moveTo(12f, 3f); lineTo(21f, 10f); lineTo(17.5f, 20.5f); lineTo(6.5f, 20.5f); lineTo(3f, 10f); close()
            moveTo(12f, 9f); lineTo(12f, 14f)
        }
    }
    val ShapeHexagon by lazy {
        icon("ShapeHexagon") {
            moveTo(7f, 4f); lineTo(17f, 4f); lineTo(22f, 12f); lineTo(17f, 20f); lineTo(7f, 20f); lineTo(2f, 12f); close()
            moveTo(9f, 12f); lineTo(15f, 12f)
        }
    }
    val ShapeStar by lazy { icon("ShapeStar") { star() } }
    val ShapeCross by lazy {
        icon("ShapeCross") {
            moveTo(9f, 3f); lineTo(15f, 3f); lineTo(15f, 9f); lineTo(21f, 9f); lineTo(21f, 15f); lineTo(15f, 15f)
            lineTo(15f, 21f); lineTo(9f, 21f); lineTo(9f, 15f); lineTo(3f, 15f); lineTo(3f, 9f); lineTo(9f, 9f); close()
        }
    }
    val Watermark by lazy {
        icon("Watermark") {
            roundRect(5f, 3f, 14f, 18f, 1.5f); moveTo(8f, 17f); lineTo(16f, 8f); moveTo(8f, 11f); lineTo(11f, 8f)
        }
    }
    val Hyphen by lazy {
        icon("Hyphen") {
            moveTo(3f, 7f); lineTo(21f, 7f); moveTo(3f, 12f); lineTo(13f, 12f); moveTo(15f, 12f); lineTo(19f, 12f); moveTo(3f, 17f); lineTo(21f, 17f)
        }
    }
    val LineNumbers by lazy {
        icon("LineNumbers") {
            moveTo(4f, 7f); lineTo(6f, 7f); moveTo(9f, 7f); lineTo(21f, 7f); moveTo(4f, 12f); lineTo(6f, 12f); moveTo(9f, 12f); lineTo(21f, 12f); moveTo(4f, 17f); lineTo(6f, 17f); moveTo(9f, 17f); lineTo(21f, 17f)
        }
    }
    val VTop by lazy {
        icon("VTop") {
            roundRect(3.5f, 3f, 17f, 18f, 2f); moveTo(8f, 7f); lineTo(16f, 7f); moveTo(8f, 10f); lineTo(14f, 10f)
        }
    }
    val VCenter by lazy {
        icon("VCenter") {
            roundRect(3.5f, 3f, 17f, 18f, 2f); moveTo(8f, 10.5f); lineTo(16f, 10.5f); moveTo(8f, 13.5f); lineTo(14f, 13.5f)
        }
    }
    val VBottom by lazy {
        icon("VBottom") {
            roundRect(3.5f, 3f, 17f, 18f, 2f); moveTo(8f, 14f); lineTo(16f, 14f); moveTo(8f, 17f); lineTo(14f, 17f)
        }
    }
    val BorderNone by lazy {
        icon("BorderNone") {
            moveTo(5f, 8f); lineTo(5f, 5f); lineTo(8f, 5f); moveTo(16f, 5f); lineTo(19f, 5f); lineTo(19f, 8f); moveTo(19f, 16f); lineTo(19f, 19f); lineTo(16f, 19f); moveTo(8f, 19f); lineTo(5f, 19f); lineTo(5f, 16f)
        }
    }
    val BorderThin by lazy {
        icon("BorderThin") {
            moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(5f, 19f); close()
        }
    }
    val BorderMedium by lazy {
        icon("BorderMedium") {
            moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(5f, 19f); close(); moveTo(7.5f, 7.5f); lineTo(16.5f, 7.5f); lineTo(16.5f, 16.5f); lineTo(7.5f, 16.5f); close()
        }
    }
    val BorderThick by lazy {
        icon("BorderThick") {
            moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(5f, 19f); close(); moveTo(7f, 7f); lineTo(17f, 7f); lineTo(17f, 17f); lineTo(7f, 17f); close(); moveTo(9f, 9f); lineTo(15f, 9f); lineTo(15f, 15f); lineTo(9f, 15f); close()
        }
    }
    val BorderAll by lazy {
        icon("BorderAll") {
            moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(5f, 19f); close(); moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }
    val BorderOuter by lazy {
        icon("BorderOuter") {
            moveTo(5f, 5f); lineTo(19f, 5f); lineTo(19f, 19f); lineTo(5f, 19f); close()
        }
    }
    val BorderInner by lazy {
        icon("BorderInner") {
            moveTo(5f, 8f); lineTo(5f, 5f); lineTo(8f, 5f); moveTo(16f, 5f); lineTo(19f, 5f); lineTo(19f, 8f); moveTo(19f, 16f); lineTo(19f, 19f); lineTo(16f, 19f); moveTo(8f, 19f); lineTo(5f, 19f); lineTo(5f, 16f); moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f)
        }
    }
    val BorderTop by lazy {
        icon("BorderTop") {
            moveTo(5f, 8f); lineTo(5f, 5f); lineTo(8f, 5f); moveTo(16f, 5f); lineTo(19f, 5f); lineTo(19f, 8f); moveTo(19f, 16f); lineTo(19f, 19f); lineTo(16f, 19f); moveTo(8f, 19f); lineTo(5f, 19f); lineTo(5f, 16f); moveTo(5f, 5f); lineTo(19f, 5f)
        }
    }
    val BorderBottom by lazy {
        icon("BorderBottom") {
            moveTo(5f, 8f); lineTo(5f, 5f); lineTo(8f, 5f); moveTo(16f, 5f); lineTo(19f, 5f); lineTo(19f, 8f); moveTo(19f, 16f); lineTo(19f, 19f); lineTo(16f, 19f); moveTo(8f, 19f); lineTo(5f, 19f); lineTo(5f, 16f); moveTo(5f, 19f); lineTo(19f, 19f)
        }
    }
    val BorderLeft by lazy {
        icon("BorderLeft") {
            moveTo(5f, 8f); lineTo(5f, 5f); lineTo(8f, 5f); moveTo(16f, 5f); lineTo(19f, 5f); lineTo(19f, 8f); moveTo(19f, 16f); lineTo(19f, 19f); lineTo(16f, 19f); moveTo(8f, 19f); lineTo(5f, 19f); lineTo(5f, 16f); moveTo(5f, 5f); lineTo(5f, 19f)
        }
    }
    val BorderRight by lazy {
        icon("BorderRight") {
            moveTo(5f, 8f); lineTo(5f, 5f); lineTo(8f, 5f); moveTo(16f, 5f); lineTo(19f, 5f); lineTo(19f, 8f); moveTo(19f, 16f); lineTo(19f, 19f); lineTo(16f, 19f); moveTo(8f, 19f); lineTo(5f, 19f); lineTo(5f, 16f); moveTo(19f, 5f); lineTo(19f, 19f)
        }
    }
    val SpacingNone by lazy {
        icon("SpacingNone") {
            moveTo(4.0f, 5.5f); lineTo(20.0f, 5.5f)
            moveTo(4.0f, 8f); lineTo(20.0f, 8f)
            moveTo(4.0f, 10.5f); lineTo(20.0f, 10.5f)
            moveTo(4.0f, 13f); lineTo(20.0f, 13f)
            moveTo(4.0f, 15.5f); lineTo(20.0f, 15.5f)
            moveTo(4.0f, 18f); lineTo(20.0f, 18f)
        }
    }
    val SpacingCompact by lazy {
        icon("SpacingCompact") {
            moveTo(4.0f, 5f); lineTo(20.0f, 5f)
            moveTo(4.0f, 9.5f); lineTo(20.0f, 9.5f)
            moveTo(4.0f, 14f); lineTo(20.0f, 14f)
            moveTo(4.0f, 18.5f); lineTo(20.0f, 18.5f)
        }
    }
    val SpacingDefault by lazy {
        icon("SpacingDefault") {
            moveTo(4.0f, 4.5f); lineTo(20.0f, 4.5f)
            moveTo(4.0f, 9.5f); lineTo(20.0f, 9.5f)
            moveTo(4.0f, 14.5f); lineTo(20.0f, 14.5f)
            moveTo(4.0f, 19.5f); lineTo(20.0f, 19.5f)
        }
    }
    val SpacingOpen by lazy {
        icon("SpacingOpen") {
            moveTo(4.0f, 6f); lineTo(20.0f, 6f)
            moveTo(4.0f, 12f); lineTo(20.0f, 12f)
            moveTo(4.0f, 18f); lineTo(20.0f, 18f)
        }
    }
    val SpacingRelaxed by lazy {
        icon("SpacingRelaxed") {
            moveTo(4.0f, 4.5f); lineTo(20.0f, 4.5f)
            moveTo(4.0f, 12f); lineTo(20.0f, 12f)
            moveTo(4.0f, 19.5f); lineTo(20.0f, 19.5f)
        }
    }
    val SpacingDouble by lazy {
        icon("SpacingDouble") {
            moveTo(4.0f, 7f); lineTo(20.0f, 7f)
            moveTo(4.0f, 17f); lineTo(20.0f, 17f)
        }
    }
    val PadNone by lazy {
        icon("PadNone") {
            roundRect(3f, 3f, 13.5f, 13.5f, 2f); moveTo(3.5f, 9f); lineTo(20.5f, 9f); moveTo(3.5f, 12f); lineTo(20.5f, 12f); moveTo(3.5f, 15f); lineTo(20.5f, 15f)
        }
    }
    val PadNarrow by lazy {
        icon("PadNarrow") {
            roundRect(3f, 3f, 18f, 18f, 2f); roundRect(5.5f, 5.5f, 13f, 13f, 0.5f)
        }
    }
    val PadNormal by lazy {
        icon("PadNormal") {
            roundRect(3f, 3f, 18f, 18f, 2f); roundRect(7f, 7f, 10f, 10f, 0.5f)
        }
    }
    val PadWide by lazy {
        icon("PadWide") {
            roundRect(3f, 3f, 18f, 18f, 2f); roundRect(9f, 9f, 6f, 6f, 0.5f)
        }
    }
    val TocFigures by lazy {
        icon("TocFigures") {
            roundRect(3f, 4f, 7f, 6f, 1f); moveTo(13f, 6f); lineTo(21f, 6f); moveTo(13f, 9f); lineTo(19f, 9f); moveTo(3f, 15f); lineTo(21f, 15f); moveTo(3f, 19f); lineTo(21f, 19f)
        }
    }
    val TocTables by lazy {
        icon("TocTables") {
            roundRect(3f, 4f, 7f, 6f, 0.5f); moveTo(3f, 7f); lineTo(10f, 7f); moveTo(6.5f, 4f); lineTo(6.5f, 10f); moveTo(13f, 6f); lineTo(21f, 6f); moveTo(13f, 9f); lineTo(19f, 9f); moveTo(3f, 15f); lineTo(21f, 15f); moveTo(3f, 19f); lineTo(21f, 19f)
        }
    }
    val IndexMark by lazy {
        icon("IndexMark") {
            moveTo(4f, 12f); lineTo(11f, 5f); lineTo(20f, 5f); lineTo(20f, 14f); lineTo(13f, 21f); close(); moveTo(16f, 9f); lineTo(16.2f, 9f)
        }
    }
    val Bookmark by lazy {
        icon("Bookmark") {
            moveTo(6f, 3f); lineTo(18f, 3f); lineTo(18f, 21f); lineTo(12f, 16f); lineTo(6f, 21f); close()
        }
    }
    val CrossRef by lazy {
        icon("CrossRef") {
            moveTo(10f, 14f); lineTo(14f, 10f); moveTo(8f, 12f); lineTo(5.5f, 14.5f); curveTo(3.5f, 16.5f, 6.5f, 19.5f, 8.5f, 17.5f); lineTo(10f, 16f); moveTo(16f, 12f); lineTo(18.5f, 9.5f); curveTo(20.5f, 7.5f, 17.5f, 4.5f, 15.5f, 6.5f); lineTo(14f, 8f)
        }
    }
    val NavPane by lazy {
        icon("NavPane") {
            roundRect(3f, 4f, 18f, 16f, 2f); moveTo(9f, 4f); lineTo(9f, 20f); moveTo(5.5f, 8f); lineTo(7f, 8f); moveTo(5.5f, 11f); lineTo(7f, 11f); moveTo(5.5f, 14f); lineTo(7f, 14f)
        }
    }
    val SelectionPane by lazy {
        icon("SelectionPane") {
            roundRect(3f, 4f, 11f, 9f, 1.5f); roundRect(10f, 11f, 11f, 9f, 1.5f)
        }
    }
    val Footnote by lazy {
        icon("Footnote") {
            moveTo(4f, 7f); lineTo(16f, 7f); moveTo(4f, 11f); lineTo(14f, 11f); moveTo(4f, 16f); lineTo(10f, 16f); moveTo(4f, 20f); lineTo(14f, 20f); moveTo(17f, 4f); lineTo(18.5f, 3f); lineTo(18.5f, 8f)
        }
    }
    val Citation by lazy {
        icon("Citation") {
            moveTo(4f, 11f); curveTo(4f, 6f, 7f, 6f, 8f, 5f); moveTo(4f, 11f); lineTo(9f, 11f); lineTo(9f, 17f); lineTo(4f, 17f); close(); moveTo(13f, 11f); curveTo(13f, 6f, 16f, 6f, 17f, 5f); moveTo(13f, 11f); lineTo(18f, 11f); lineTo(18f, 17f); lineTo(13f, 17f); close()
        }
    }
    val Today by lazy {
        icon("Today") {
            roundRect(3f, 5f, 18f, 16f, 2.5f); moveTo(3f, 10f); lineTo(21f, 10f); moveTo(8f, 3f); lineTo(8f, 7f); moveTo(16f, 3f); lineTo(16f, 7f); circle(12f, 15.5f, 2f)
        }
    }
    val Scan by lazy {
        icon("Scan") {
            moveTo(4f, 8f); lineTo(4f, 4f); lineTo(8f, 4f); moveTo(16f, 4f); lineTo(20f, 4f); lineTo(20f, 8f); moveTo(20f, 16f); lineTo(20f, 20f); lineTo(16f, 20f); moveTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f); moveTo(4f, 12f); lineTo(20f, 12f)
        }
    }
    val Compare by lazy {
        icon("Compare") {
            roundRect(3f, 4f, 8f, 16f, 1.5f); roundRect(13f, 4f, 8f, 16f, 1.5f); moveTo(11f, 12f); lineTo(13f, 12f)
        }
    }
    val Reading by lazy {
        icon("Reading") {
            moveTo(12f, 6f); curveTo(9f, 4f, 6f, 4f, 3f, 5f); lineTo(3f, 19f); curveTo(6f, 18f, 9f, 18f, 12f, 20f); curveTo(15f, 18f, 18f, 18f, 21f, 19f); lineTo(21f, 5f); curveTo(18f, 4f, 15f, 4f, 12f, 6f); moveTo(12f, 6f); lineTo(12f, 20f)
        }
    }
    val Lock by lazy {
        icon("Lock") {
            roundRect(5f, 10f, 14f, 10f, 2f); moveTo(8f, 10f); lineTo(8f, 7f); curveTo(8f, 2f, 16f, 2f, 16f, 7f); lineTo(16f, 10f); moveTo(12f, 14f); lineTo(12f, 16f)
        }
    }
    val Unlock by lazy {
        icon("Unlock") {
            roundRect(5f, 10f, 14f, 10f, 2f); moveTo(8f, 10f); lineTo(8f, 7f); curveTo(8f, 2f, 16f, 2f, 16f, 5f); moveTo(12f, 14f); lineTo(12f, 16f)
        }
    }
    val Accessibility by lazy {
        icon("Accessibility") {
            circle(12f, 5f, 2f); moveTo(4f, 9f); lineTo(20f, 9f); moveTo(12f, 9f); lineTo(12f, 15f); moveTo(12f, 15f); lineTo(8f, 21f); moveTo(12f, 15f); lineTo(16f, 21f)
        }
    }
    val NoMarkup by lazy {
        icon("NoMarkup") {
            roundRect(4f, 3f, 16f, 18f, 2f); moveTo(8f, 12f); lineTo(11f, 15f); lineTo(16f, 9f)
        }
    }
    val OriginalDoc by lazy {
        icon("OriginalDoc") {
            roundRect(4f, 3f, 16f, 18f, 2f); moveTo(11f, 8f); lineTo(8f, 11f); lineTo(11f, 14f); moveTo(8f, 11f); lineTo(14f, 11f); curveTo(17f, 11f, 17f, 16f, 14f, 16f)
        }
    }
    val Speaker by lazy {
        icon("Speaker") {
            moveTo(4f, 9f); lineTo(8f, 9f); lineTo(13f, 5f); lineTo(13f, 19f); lineTo(8f, 15f); lineTo(4f, 15f); close(); moveTo(16f, 9f); curveTo(18f, 11f, 18f, 13f, 16f, 15f); moveTo(18.5f, 6.5f); curveTo(22f, 10f, 22f, 14f, 18.5f, 17.5f)
        }
    }
    val MirrorMargins by lazy {
        icon("MirrorMargins") {
            roundRect(3f, 4f, 8f, 16f, 1.5f); roundRect(13f, 4f, 8f, 16f, 1.5f); moveTo(9f, 8f); lineTo(9f, 16f); moveTo(15f, 8f); lineTo(15f, 16f)
        }
    }
    val StrokeColor by lazy {
        icon("StrokeColor") {
            circle(12f, 12f, 8f); circle(12f, 12f, 4.5f)
        }
    }
    val Forward by lazy {
        icon("Forward") {
            roundRect(3f, 10f, 11f, 11f, 1.5f); roundRect(10f, 3f, 11f, 11f, 1.5f); moveTo(15.5f, 9f); lineTo(15.5f, 6f); moveTo(14f, 7.5f); lineTo(15.5f, 6f); lineTo(17f, 7.5f)
        }
    }
    val Backward by lazy {
        icon("Backward") {
            roundRect(10f, 3f, 11f, 11f, 1.5f); roundRect(3f, 10f, 11f, 11f, 1.5f); moveTo(8.5f, 15f); lineTo(8.5f, 18f); moveTo(7f, 16.5f); lineTo(8.5f, 18f); lineTo(10f, 16.5f)
        }
    }
    val Keyboard by lazy {
        icon("Keyboard") {
            roundRect(2f, 6f, 20f, 12f, 2.5f)
            circle(6f, 10f, 0.5f); circle(10f, 10f, 0.5f); circle(14f, 10f, 0.5f); circle(18f, 10f, 0.5f)
            moveTo(7f, 14.5f); lineTo(17f, 14.5f)
        }
    }
    val Mouse by lazy {
        icon("Mouse") {
            roundRect(7f, 3f, 10f, 18f, 5f); moveTo(12f, 3f); lineTo(12f, 9.5f); moveTo(7f, 9.5f); lineTo(17f, 9.5f)
        }
    }
    val PaperPlain by lazy { icon("PaperPlain") { roundRect(5f, 3f, 14f, 18f, 1.5f) } }
    val PaperRuled by lazy {
        icon("PaperRuled") {
            roundRect(5f, 3f, 14f, 18f, 1.5f); moveTo(8f, 8f); lineTo(16f, 8f); moveTo(8f, 12f); lineTo(16f, 12f); moveTo(8f, 16f); lineTo(16f, 16f)
        }
    }
    val PaperGridIcon by lazy {
        icon("PaperGridIcon") {
            roundRect(5f, 3f, 14f, 18f, 1.5f); moveTo(5f, 9f); lineTo(19f, 9f); moveTo(5f, 15f); lineTo(19f, 15f); moveTo(12f, 3f); lineTo(12f, 21f)
        }
    }
    val PaperDots by lazy {
        icon("PaperDots") {
            roundRect(5f, 3f, 14f, 18f, 1.5f)
            circle(9f, 8f, 0.6f); circle(15f, 8f, 0.6f); circle(9f, 12f, 0.6f); circle(15f, 12f, 0.6f); circle(9f, 16f, 0.6f); circle(15f, 16f, 0.6f)
        }
    }
    val PaperMillimeter by lazy {
        icon("PaperMillimeter") {
            roundRect(5f, 3f, 14f, 18f, 1.5f); moveTo(5f, 7f); lineTo(8f, 7f); moveTo(5f, 11f); lineTo(8f, 11f); moveTo(5f, 15f); lineTo(8f, 15f)
            moveTo(9f, 3f); lineTo(9f, 6f); moveTo(13f, 3f); lineTo(13f, 6f); moveTo(17f, 3f); lineTo(17f, 6f)
        }
    }
    val SwapSides by lazy {
        icon("SwapSides") {
            moveTo(4f, 8f); lineTo(20f, 8f); moveTo(16f, 4.5f); lineTo(20f, 8f); lineTo(16f, 11.5f)
            moveTo(20f, 16f); lineTo(4f, 16f); moveTo(8f, 12.5f); lineTo(4f, 16f); lineTo(8f, 19.5f)
        }
    }
    val Equation by lazy {
        icon("Equation") {
            moveTo(5f, 8f); lineTo(19f, 8f); moveTo(9f, 8f); lineTo(8f, 18f); moveTo(15f, 8f); curveTo(15f, 14f, 15f, 17f, 17.5f, 18f)
        }
    }
    val AltText by lazy {
        icon("AltText") {
            roundRect(3f, 4f, 18f, 11f, 1.5f); moveTo(3f, 12f); lineTo(8f, 8f); lineTo(12f, 11f); lineTo(16f, 7f); lineTo(21f, 12f); moveTo(5f, 19f); lineTo(19f, 19f)
        }
    }
    val RotateReset by lazy {
        icon("RotateReset") {
            circle(12f, 12f, 8f); moveTo(12f, 12f); lineTo(12f, 6.5f)
        }
    }
    val LetterTight by lazy {
        icon("LetterTight") {
            moveTo(8f, 5f); lineTo(8f, 19f); moveTo(11f, 5f); lineTo(11f, 19f); moveTo(14f, 5f); lineTo(14f, 19f)
        }
    }
    val LetterNormal by lazy {
        icon("LetterNormal") {
            moveTo(7f, 5f); lineTo(7f, 19f); moveTo(12f, 5f); lineTo(12f, 19f); moveTo(17f, 5f); lineTo(17f, 19f)
        }
    }
    val LetterWide by lazy {
        icon("LetterWide") {
            moveTo(5f, 5f); lineTo(5f, 19f); moveTo(12f, 5f); lineTo(12f, 19f); moveTo(19f, 5f); lineTo(19f, 19f)
        }
    }
    val LetterWider by lazy {
        icon("LetterWider") {
            moveTo(3.5f, 5f); lineTo(3.5f, 19f); moveTo(12f, 5f); lineTo(12f, 19f); moveTo(20.5f, 5f); lineTo(20.5f, 19f); moveTo(6f, 12f); lineTo(9.5f, 12f); moveTo(14.5f, 12f); lineTo(18f, 12f)
        }
    }
    val Lines2 by lazy {
        icon("Lines2") {
            moveTo(4f, 9f); lineTo(20f, 9f); moveTo(4f, 15f); lineTo(20f, 15f)
        }
    }
    val Lines3 by lazy {
        icon("Lines3") {
            moveTo(4f, 6f); lineTo(20f, 6f); moveTo(4f, 12f); lineTo(20f, 12f); moveTo(4f, 18f); lineTo(20f, 18f)
        }
    }
    val Lines4 by lazy {
        icon("Lines4") {
            moveTo(4f, 5f); lineTo(20f, 5f); moveTo(4f, 9.5f); lineTo(20f, 9.5f); moveTo(4f, 14.5f); lineTo(20f, 14.5f); moveTo(4f, 19f); lineTo(20f, 19f)
        }
    }
    val SepSemicolon by lazy {
        icon("SepSemicolon") {
            circle(12f, 8f, 1f); circle(12f, 16f, 1f); moveTo(12f, 17.5f); lineTo(11f, 20f)
        }
    }
    val SepComma by lazy {
        icon("SepComma") {
            circle(12f, 16f, 1f); moveTo(12f, 17.5f); lineTo(11f, 20f)
        }
    }
    val Swatch by lazy { icon("Swatch", filled = true) { circle(12f, 12f, 7f) } }

    // --- Objetos ---
    val TextBox by lazy {
        icon("TextBox") {
            roundRect(3f, 5f, 18f, 14f, 3f)
            moveTo(8f, 10f); lineTo(16f, 10f)
            moveTo(12f, 10f); lineTo(12f, 16f)
            moveTo(3f, 5f); lineTo(1.5f, 3.5f)
        }
    }
    val EndNote by lazy {
        icon("EndNote") {
            moveTo(5f, 4f); lineTo(13f, 4f)
            moveTo(5f, 8f); lineTo(11f, 8f)
            moveTo(5f, 12f); lineTo(19f, 12f)
            moveTo(5f, 15.5f); lineTo(5f, 20f)
            moveTo(8f, 18f); lineTo(19f, 18f)
            moveTo(13f, 3f); lineTo(15f, 3f)
            moveTo(14f, 3f); lineTo(14f, 8f)
        }
    }
    val Toc by lazy {
        icon("Toc") {
            moveTo(4f, 6f); lineTo(11f, 6f)
            moveTo(14f, 6f); lineTo(20f, 6f)
            moveTo(7f, 12f); lineTo(12f, 12f)
            moveTo(15f, 12f); lineTo(20f, 12f)
            moveTo(4f, 18f); lineTo(10f, 18f)
            moveTo(13f, 18f); lineTo(20f, 18f)
            circle(12.5f, 6f, 0.3f); circle(13.5f, 12f, 0.3f); circle(11.5f, 18f, 0.3f)
        }
    }
    val TocUpdate by lazy {
        icon("TocUpdate") {
            moveTo(4f, 7f); lineTo(14f, 7f)
            moveTo(4f, 12f); lineTo(10f, 12f)
            moveTo(4f, 17f); lineTo(9f, 17f)
            moveTo(20f, 11f)
            arcToRelative(4.5f, 4.5f, 0f, true, false, -1.3f, 3.2f)
            moveTo(20f, 8f); lineTo(20f, 11f); lineTo(17f, 11f)
        }
    }
    val CaptionFigure by lazy {
        icon("CaptionFigure") {
            roundRect(4f, 4f, 16f, 10f, 2f)
            moveTo(4f, 11f); lineTo(9f, 8f); lineTo(13f, 11f); lineTo(16f, 9.5f); lineTo(20f, 12f)
            moveTo(7f, 18f); lineTo(17f, 18f)
            moveTo(9f, 21f); lineTo(15f, 21f)
        }
    }
    val CaptionTable by lazy {
        icon("CaptionTable") {
            roundRect(4f, 3.5f, 16f, 11f, 2f)
            moveTo(4f, 9f); lineTo(20f, 9f)
            moveTo(10f, 3.5f); lineTo(10f, 14.5f)
            moveTo(7f, 18f); lineTo(17f, 18f)
            moveTo(9f, 21f); lineTo(15f, 21f)
        }
    }

    // --- Enlaces ---
    val Link by lazy {
        icon("Link") {
            moveTo(10f, 14f); lineTo(14f, 10f)
            moveTo(8f, 11f); lineTo(6.5f, 12.5f)
            arcToRelative(3.2f, 3.2f, 0f, false, false, 4.5f, 4.5f)
            lineTo(12.5f, 15.5f)
            moveTo(16f, 13f); lineTo(17.5f, 11.5f)
            arcToRelative(3.2f, 3.2f, 0f, false, false, -4.5f, -4.5f)
            lineTo(11.5f, 8.5f)
        }
    }
    val LinkOpen by lazy {
        icon("LinkOpen") {
            moveTo(10f, 5f); lineTo(6f, 5f)
            arcToRelative(2f, 2f, 0f, false, false, -2f, 2f)
            lineTo(4f, 18f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, 2f)
            lineTo(17f, 20f)
            arcToRelative(2f, 2f, 0f, false, false, 2f, -2f)
            lineTo(19f, 14f)
            moveTo(13f, 4f); lineTo(20f, 4f); lineTo(20f, 11f)
            moveTo(20f, 4f); lineTo(11f, 13f)
        }
    }
    val LinkRemove by lazy {
        icon("LinkRemove") {
            moveTo(9f, 15f); lineTo(15f, 9f)
            moveTo(8f, 11f); lineTo(6.5f, 12.5f)
            arcToRelative(3.2f, 3.2f, 0f, false, false, 4.5f, 4.5f)
            moveTo(16f, 13f); lineTo(17.5f, 11.5f)
            arcToRelative(3.2f, 3.2f, 0f, false, false, -4.5f, -4.5f)
            moveTo(3f, 3f); lineTo(21f, 21f)
        }
    }

    // --- Párrafo y página ---
    val TabStops by lazy {
        icon("TabStops") {
            moveTo(3f, 18f); lineTo(21f, 18f)
            moveTo(7f, 18f); lineTo(7f, 14f)
            moveTo(12f, 18f); lineTo(12f, 14f)
            moveTo(17f, 18f); lineTo(17f, 14f)
            moveTo(4f, 7f); lineTo(9f, 7f); lineTo(7.5f, 5.5f)
            moveTo(9f, 7f); lineTo(7.5f, 8.5f)
            moveTo(13f, 7f); lineTo(20f, 7f)
        }
    }
    val TabInsert by lazy {
        icon("TabInsert") {
            moveTo(4f, 12f); lineTo(16f, 12f)
            moveTo(12f, 8f); lineTo(16f, 12f); lineTo(12f, 16f)
            moveTo(20f, 7f); lineTo(20f, 17f)
        }
    }
    val Columns1 by lazy {
        icon("Columns1") {
            roundRect(5f, 3f, 14f, 18f, 2f)
            moveTo(8f, 8f); lineTo(16f, 8f)
            moveTo(8f, 12f); lineTo(16f, 12f)
            moveTo(8f, 16f); lineTo(16f, 16f)
        }
    }
    val Columns2 by lazy {
        icon("Columns2") {
            roundRect(4f, 3f, 16f, 18f, 2f)
            moveTo(12f, 6f); lineTo(12f, 18f)
            moveTo(6.5f, 8f); lineTo(10f, 8f)
            moveTo(6.5f, 12f); lineTo(10f, 12f)
            moveTo(14f, 8f); lineTo(17.5f, 8f)
            moveTo(14f, 12f); lineTo(17.5f, 12f)
        }
    }
    val Columns3 by lazy {
        icon("Columns3") {
            roundRect(3f, 3f, 18f, 18f, 2f)
            moveTo(9f, 6f); lineTo(9f, 18f)
            moveTo(15f, 6f); lineTo(15f, 18f)
            moveTo(5f, 9f); lineTo(7.5f, 9f)
            moveTo(10.5f, 9f); lineTo(13.5f, 9f)
            moveTo(16.5f, 9f); lineTo(19f, 9f)
        }
    }
    val SectionBreak by lazy {
        icon("SectionBreak") {
            moveTo(5f, 4f); lineTo(19f, 4f); lineTo(19f, 9f); lineTo(5f, 9f); close()
            moveTo(3f, 12f); lineTo(6f, 12f)
            moveTo(9f, 12f); lineTo(12f, 12f)
            moveTo(15f, 12f); lineTo(18f, 12f)
            moveTo(21f, 12f); lineTo(21f, 12f)
            moveTo(5f, 15f); lineTo(19f, 15f); lineTo(19f, 20f); lineTo(5f, 20f); close()
        }
    }

    // --- Ajuste del texto alrededor de una imagen ---
    val WrapInline by lazy {
        icon("WrapInline") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            roundRect(8f, 9f, 8f, 6f, 1f)
            moveTo(4f, 18f); lineTo(20f, 18f)
        }
    }
    val WrapSquare by lazy {
        icon("WrapSquare") {
            roundRect(4f, 5f, 7f, 7f, 1f)
            moveTo(14f, 6f); lineTo(20f, 6f); moveTo(14f, 10f); lineTo(20f, 10f)
            moveTo(4f, 15f); lineTo(20f, 15f); moveTo(4f, 19f); lineTo(20f, 19f)
        }
    }
    val WrapTopBottom by lazy {
        icon("WrapTopBottom") {
            moveTo(4f, 5f); lineTo(20f, 5f)
            roundRect(8f, 8f, 8f, 8f, 1f)
            moveTo(4f, 19f); lineTo(20f, 19f)
        }
    }
    val WrapBehind by lazy {
        icon("WrapBehind") {
            roundRect(7f, 6f, 10f, 12f, 1f)
            moveTo(4f, 9f); lineTo(20f, 9f); moveTo(4f, 15f); lineTo(20f, 15f)
        }
    }
    val WrapFront by lazy {
        icon("WrapFront") {
            moveTo(4f, 8f); lineTo(20f, 8f); moveTo(4f, 12f); lineTo(20f, 12f); moveTo(4f, 16f); lineTo(20f, 16f)
            roundRect(8f, 6f, 8f, 12f, 1f)
        }
    }
    val ClipboardImage by lazy {
        icon("ClipboardImage") {
            roundRect(5f, 5f, 14f, 16f, 2f)
            roundRect(9f, 3f, 6f, 4f, 1f)
            moveTo(8f, 17f); lineTo(11f, 13f); lineTo(13f, 15f); lineTo(15f, 12f); lineTo(16f, 17f)
        }
    }

    // --- Ajustes de imagen y posición ---
    val BrightnessUp by lazy {
        icon("BrightnessUp") {
            circle(12f, 12f, 3.5f)
            moveTo(12f, 3f); lineTo(12f, 5.5f); moveTo(12f, 18.5f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(5.5f, 12f); moveTo(18.5f, 12f); lineTo(21f, 12f)
        }
    }
    val BrightnessDown by lazy {
        icon("BrightnessDown") {
            circle(12f, 12f, 3.5f)
            moveTo(6f, 6f); lineTo(7.5f, 7.5f); moveTo(16.5f, 16.5f); lineTo(18f, 18f)
            moveTo(18f, 6f); lineTo(16.5f, 7.5f); moveTo(7.5f, 16.5f); lineTo(6f, 18f)
        }
    }
    val ContrastUp by lazy {
        icon("ContrastUp") { circle(12f, 12f, 8f); moveTo(12f, 4f); lineTo(12f, 20f); moveTo(8f, 9f); lineTo(8f, 15f) }
    }
    val ContrastDown by lazy {
        icon("ContrastDown") { circle(12f, 12f, 8f); moveTo(12f, 4f); lineTo(12f, 20f); moveTo(16f, 12f); lineTo(18f, 12f) }
    }
    val ToneNormal by lazy { icon("ToneNormal") { roundRect(4f, 5f, 16f, 14f, 2f); circle(9f, 10f, 1.5f); moveTo(5f, 17f); lineTo(10f, 13f); lineTo(14f, 16f); lineTo(19f, 11f) } }
    val ToneGray by lazy { icon("ToneGray") { roundRect(4f, 5f, 16f, 14f, 2f); moveTo(12f, 5f); lineTo(12f, 19f); moveTo(4f, 12f); lineTo(20f, 12f) } }
    val ToneSepia by lazy { icon("ToneSepia") { roundRect(4f, 5f, 16f, 14f, 2f); moveTo(4f, 15f); lineTo(8f, 11f); lineTo(12f, 15f); lineTo(16f, 10f); lineTo(20f, 14f) } }
    val ToneInvert by lazy { icon("ToneInvert", filled = true) { roundRect(4f, 5f, 16f, 14f, 2f) } }
    val MoveUp by lazy { icon("MoveUp") { moveTo(12f, 19f); lineTo(12f, 6f); moveTo(7f, 11f); lineTo(12f, 6f); lineTo(17f, 11f) } }
    val MoveDown by lazy { icon("MoveDown") { moveTo(12f, 5f); lineTo(12f, 18f); moveTo(7f, 13f); lineTo(12f, 18f); lineTo(17f, 13f) } }
    val MoveLeft by lazy { icon("MoveLeft") { moveTo(19f, 12f); lineTo(6f, 12f); moveTo(11f, 7f); lineTo(6f, 12f); lineTo(11f, 17f) } }
    val MoveRight by lazy { icon("MoveRight") { moveTo(5f, 12f); lineTo(18f, 12f); moveTo(13f, 7f); lineTo(18f, 12f); lineTo(13f, 17f) } }

    // --- Menú del objeto ---
    val MoveFree by lazy {
        icon("MoveFree") {
            moveTo(12f, 3f); lineTo(12f, 21f); moveTo(3f, 12f); lineTo(21f, 12f)
            moveTo(9f, 6f); lineTo(12f, 3f); lineTo(15f, 6f); moveTo(9f, 18f); lineTo(12f, 21f); lineTo(15f, 18f)
            moveTo(6f, 9f); lineTo(3f, 12f); lineTo(6f, 15f); moveTo(18f, 9f); lineTo(21f, 12f); lineTo(18f, 15f)
        }
    }
    val BringFront by lazy { icon("BringFront") { roundRect(4f, 4f, 11f, 11f, 1.5f); roundRect(9f, 9f, 11f, 11f, 1.5f) } }
    val Ruler by lazy {
        icon("Ruler") {
            moveTo(3f, 9f); lineTo(21f, 9f); lineTo(21f, 15f); lineTo(3f, 15f); lineTo(3f, 9f)
            moveTo(7f, 9f); lineTo(7f, 12f); moveTo(11f, 9f); lineTo(11f, 13f)
            moveTo(15f, 9f); lineTo(15f, 12f); moveTo(19f, 9f); lineTo(19f, 13f)
        }
    }
    val CropTool by lazy { icon("CropTool") { moveTo(7f, 3f); lineTo(7f, 17f); lineTo(21f, 17f); moveTo(3f, 7f); lineTo(17f, 7f); lineTo(17f, 21f) } }
    val SendBack by lazy { icon("SendBack") { roundRect(9f, 9f, 11f, 11f, 1.5f); roundRect(4f, 4f, 11f, 11f, 1.5f) } }
    val AlignTop by lazy { icon("AlignTop") { moveTo(4f, 5f); lineTo(20f, 5f); roundRect(7f, 8f, 4f, 10f, 1f); roundRect(13f, 8f, 4f, 6f, 1f) } }
    val AlignMiddle by lazy { icon("AlignMiddle") { moveTo(4f, 12f); lineTo(20f, 12f); roundRect(7f, 6f, 4f, 12f, 1f); roundRect(13f, 8f, 4f, 8f, 1f) } }
    val AlignBottom by lazy { icon("AlignBottom") { moveTo(4f, 19f); lineTo(20f, 19f); roundRect(7f, 6f, 4f, 10f, 1f); roundRect(13f, 10f, 4f, 6f, 1f) } }
    val ObjectAlign by lazy { icon("ObjectAlign") { moveTo(4f, 4f); lineTo(4f, 20f); roundRect(7f, 6f, 12f, 4f, 1f); roundRect(7f, 14f, 8f, 4f, 1f) } }

    // --- Formato del cuadro de texto ---
    val BoxFrame by lazy { icon("BoxFrame") { roundRect(4f, 6f, 16f, 12f, 2f); roundRect(7f, 9f, 10f, 6f, 1f) } }
    val BoxPlain by lazy {
        icon("BoxPlain") {
            moveTo(4f, 6f); lineTo(6f, 6f); moveTo(9f, 6f); lineTo(11f, 6f); moveTo(14f, 6f); lineTo(16f, 6f); moveTo(19f, 6f); lineTo(20f, 6f)
            moveTo(4f, 18f); lineTo(6f, 18f); moveTo(9f, 18f); lineTo(11f, 18f); moveTo(14f, 18f); lineTo(16f, 18f); moveTo(19f, 18f); lineTo(20f, 18f)
            moveTo(9f, 12f); lineTo(15f, 12f)
        }
    }
    val BoxNote by lazy {
        icon("BoxNote") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 14f); lineTo(14f, 20f); lineTo(4f, 20f); close()
            moveTo(14f, 20f); lineTo(14f, 14f); lineTo(20f, 14f)
        }
    }
    val BoxQuote by lazy {
        icon("BoxQuote") {
            moveTo(5f, 4f); lineTo(5f, 20f)
            moveTo(9f, 8f); lineTo(19f, 8f)
            moveTo(9f, 12f); lineTo(17f, 12f)
            moveTo(9f, 16f); lineTo(14f, 16f)
        }
    }
    val BoxHighlight by lazy {
        icon("BoxHighlight") {
            roundRect(4f, 6f, 16f, 12f, 2f)
            moveTo(8f, 10f); lineTo(16f, 10f)
            moveTo(8f, 14f); lineTo(13f, 14f)
            moveTo(18.5f, 2.5f); lineTo(18.5f, 4.5f); moveTo(17.5f, 3.5f); lineTo(19.5f, 3.5f)
        }
    }
    val LineNone by lazy {
        icon("LineNone") { moveTo(4f, 12f); lineTo(20f, 12f); moveTo(5f, 5f); lineTo(19f, 19f) }
    }
    val LineSingle by lazy { icon("LineSingle") { moveTo(4f, 12f); lineTo(20f, 12f) } }
    val LineDouble by lazy { icon("LineDouble") { moveTo(4f, 9f); lineTo(20f, 9f); moveTo(4f, 15f); lineTo(20f, 15f) } }
    val LineDashed by lazy {
        icon("LineDashed") {
            moveTo(3f, 12f); lineTo(7f, 12f); moveTo(10f, 12f); lineTo(14f, 12f); moveTo(17f, 12f); lineTo(21f, 12f)
        }
    }
    val WidthMore by lazy {
        icon("WidthMore") {
            moveTo(3f, 12f); lineTo(21f, 12f)
            moveTo(7f, 8f); lineTo(3f, 12f); lineTo(7f, 16f)
            moveTo(17f, 8f); lineTo(21f, 12f); lineTo(17f, 16f)
        }
    }
    val WidthLess by lazy {
        icon("WidthLess") {
            moveTo(3f, 12f); lineTo(8f, 12f); moveTo(16f, 12f); lineTo(21f, 12f)
            moveTo(5f, 8f); lineTo(9f, 12f); lineTo(5f, 16f)
            moveTo(19f, 8f); lineTo(15f, 12f); lineTo(19f, 16f)
        }
    }

    // --- Revisión ---
    val Accept by lazy { icon("Accept") { circle(12f, 12f, 9f); moveTo(8f, 12.5f); lineTo(11f, 15.5f); lineTo(16.5f, 9f) } }
    val Reject by lazy { icon("Reject") { circle(12f, 12f, 9f); moveTo(8.5f, 8.5f); lineTo(15.5f, 15.5f); moveTo(15.5f, 8.5f); lineTo(8.5f, 15.5f) } }
    val Comment by lazy {
        icon("Comment") {
            moveTo(4f, 5f); lineTo(20f, 5f); lineTo(20f, 16f); lineTo(11f, 16f); lineTo(6f, 20f); lineTo(6f, 16f); lineTo(4f, 16f); close()
            moveTo(8f, 9f); lineTo(16f, 9f); moveTo(8f, 12f); lineTo(13f, 12f)
        }
    }
    val Reply by lazy {
        icon("Reply") {
            moveTo(10f, 6f); lineTo(4f, 11f); lineTo(10f, 16f)
            moveTo(4f, 11f); lineTo(14f, 11f)
            arcToRelative(5f, 5f, 0f, false, true, 5f, 5f)
            lineTo(19f, 19f)
        }
    }
    val Reopen by lazy {
        icon("Reopen") {
            moveTo(19f, 12f)
            arcToRelative(7f, 7f, 0f, true, true, -2.2f, -5.1f)
            moveTo(19f, 4f); lineTo(19f, 8f); lineTo(15f, 8f)
        }
    }
    val TrackChanges by lazy {
        icon("TrackChanges") {
            moveTo(4f, 20f); lineTo(5f, 15f); lineTo(16f, 4f); lineTo(20f, 8f); lineTo(9f, 19f); close()
            moveTo(14f, 6f); lineTo(18f, 10f)
            moveTo(4f, 20f); lineTo(9f, 19f)
            moveTo(12f, 21f); lineTo(21f, 21f)
        }
    }
    val SpellCheck by lazy {
        icon("SpellCheck") {
            moveTo(3f, 15f); lineTo(7.5f, 4f); lineTo(12f, 15f)
            moveTo(4.8f, 11f); lineTo(10.2f, 11f)
            moveTo(13f, 17.5f); lineTo(16.5f, 21f); lineTo(21f, 13f)
        }
    }
    val Skip by lazy {
        icon("Skip") { moveTo(5f, 12f); lineTo(16f, 12f); moveTo(12f, 7f); lineTo(17f, 12f); lineTo(12f, 17f); moveTo(20f, 6f); lineTo(20f, 18f) }
    }
    val AddWord by lazy {
        icon("AddWord") {
            moveTo(5f, 4f); lineTo(15f, 4f); lineTo(15f, 14f)
            moveTo(5f, 4f); lineTo(5f, 20f); lineTo(12f, 20f)
            moveTo(5f, 17f); lineTo(10f, 17f)
            moveTo(18f, 15f); lineTo(18f, 21f); moveTo(15f, 18f); lineTo(21f, 18f)
        }
    }

    // --- Imagen y tabla ---
    val RotateLeft by lazy {
        icon("RotateLeft") {
            moveTo(5f, 12f)
            arcToRelative(7f, 7f, 0f, true, false, 2.2f, -5.1f)
            moveTo(5f, 4f); lineTo(5f, 8f); lineTo(9f, 8f)
        }
    }
    val RotateRight by lazy {
        icon("RotateRight") {
            moveTo(19f, 12f)
            arcToRelative(7f, 7f, 0f, true, true, -2.2f, -5.1f)
            moveTo(19f, 4f); lineTo(19f, 8f); lineTo(15f, 8f)
        }
    }
    val FitContent by lazy {
        icon("FitContent") {
            roundRect(3f, 6f, 18f, 12f, 2f)
            moveTo(7f, 12f); lineTo(10f, 12f); moveTo(8.5f, 10.5f); lineTo(10f, 12f); lineTo(8.5f, 13.5f)
            moveTo(17f, 12f); lineTo(14f, 12f); moveTo(15.5f, 10.5f); lineTo(14f, 12f); lineTo(15.5f, 13.5f)
        }
    }
    val EqualRows by lazy {
        icon("EqualRows") {
            roundRect(4f, 3f, 16f, 18f, 2f)
            moveTo(4f, 9f); lineTo(20f, 9f); moveTo(4f, 15f); lineTo(20f, 15f)
            moveTo(12f, 5.5f); lineTo(12f, 7.5f); moveTo(12f, 16.5f); lineTo(12f, 18.5f)
        }
    }
    val HeaderRow by lazy {
        icon("HeaderRow") {
            roundRect(4f, 4f, 16f, 16f, 2f)
            moveTo(4f, 9f); lineTo(20f, 9f); moveTo(4f, 14.5f); lineTo(20f, 14.5f); moveTo(12f, 9f); lineTo(12f, 20f)
            moveTo(7f, 6.5f); lineTo(17f, 6.5f)
        }
    }
    val VerticalAlign by lazy {
        icon("VerticalAlign") {
            roundRect(4f, 3f, 16f, 18f, 2f)
            moveTo(8f, 9f); lineTo(16f, 9f); moveTo(8f, 12f); lineTo(16f, 12f); moveTo(8f, 15f); lineTo(13f, 15f)
        }
    }
    val TableLook by lazy {
        icon("TableLook") {
            roundRect(3f, 4f, 18f, 16f, 2f)
            moveTo(3f, 9f); lineTo(21f, 9f); moveTo(9f, 9f); lineTo(9f, 20f)
            moveTo(15f, 4f); lineTo(15f, 9f)
        }
    }
    val BorderPreset by lazy {
        icon("BorderPreset") {
            moveTo(4f, 4f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(4f, 20f); close()
            moveTo(12f, 4f); lineTo(12f, 20f); moveTo(4f, 12f); lineTo(20f, 12f)
        }
    }

    // --- Párrafo y página ---
    val LineSpacing by lazy {
        icon("LineSpacing") {
            moveTo(10f, 6f); lineTo(20f, 6f); moveTo(10f, 12f); lineTo(20f, 12f); moveTo(10f, 18f); lineTo(20f, 18f)
            moveTo(5f, 5f); lineTo(5f, 19f); moveTo(3f, 7f); lineTo(5f, 5f); lineTo(7f, 7f); moveTo(3f, 17f); lineTo(5f, 19f); lineTo(7f, 17f)
        }
    }
    val ParagraphSpacing by lazy {
        icon("ParagraphSpacing") {
            moveTo(5f, 4f); lineTo(19f, 4f); moveTo(5f, 8f); lineTo(14f, 8f)
            moveTo(5f, 16f); lineTo(19f, 16f); moveTo(5f, 20f); lineTo(14f, 20f)
            moveTo(12f, 10.5f); lineTo(12f, 13.5f); moveTo(10.5f, 12f); lineTo(13.5f, 12f)
        }
    }
    val IndentSpecial by lazy {
        icon("IndentSpecial") {
            moveTo(9f, 6f); lineTo(20f, 6f); moveTo(5f, 11f); lineTo(20f, 11f); moveTo(5f, 16f); lineTo(20f, 16f)
            moveTo(4f, 4f); lineTo(4f, 8f)
        }
    }
    val StyleSet by lazy {
        icon("StyleSet") {
            roundRect(3f, 4f, 11f, 7f, 2f); roundRect(10f, 13f, 11f, 7f, 2f)
            moveTo(6f, 7.5f); lineTo(11f, 7.5f); moveTo(13f, 16.5f); lineTo(18f, 16.5f)
        }
    }
    val Margins by lazy {
        icon("Margins") {
            roundRect(4f, 3f, 16f, 18f, 2f)
            moveTo(7.5f, 3f); lineTo(7.5f, 21f); moveTo(16.5f, 3f); lineTo(16.5f, 21f)
            moveTo(4f, 7.5f); lineTo(20f, 7.5f); moveTo(4f, 16.5f); lineTo(20f, 16.5f)
        }
    }
    val PageSize by lazy {
        icon("PageSize") {
            roundRect(6f, 3f, 12f, 18f, 2f)
            moveTo(3f, 6f); lineTo(3f, 18f); moveTo(21f, 6f); lineTo(21f, 18f)
            moveTo(2f, 8f); lineTo(3f, 6f); lineTo(4f, 8f); moveTo(20f, 16f); lineTo(21f, 18f); lineTo(22f, 16f)
        }
    }
    val Zoom by lazy {
        icon("Zoom") {
            circle(10.5f, 10.5f, 6.5f); moveTo(15.5f, 15.5f); lineTo(21f, 21f)
            moveTo(8f, 10.5f); lineTo(13f, 10.5f); moveTo(10.5f, 8f); lineTo(10.5f, 13f)
        }
    }
    val Dash by lazy { icon("Dash") { moveTo(4f, 12f); lineTo(7f, 12f); moveTo(10.5f, 12f); lineTo(13.5f, 12f); moveTo(17f, 12f); lineTo(20f, 12f) } }

    // Apartados y opciones con icono propio
    val ColorTheme by lazy {
        icon("ColorTheme") {
            circle(9f, 9f, 5f)
            circle(15f, 9f, 5f)
            circle(12f, 15f, 5f)
        }
    }
    val MarginsMirror by lazy {
        icon("MarginsMirror") {
            roundRect(2.5f, 5f, 8f, 14f, 1.5f)
            roundRect(13.5f, 5f, 8f, 14f, 1.5f)
            moveTo(8f, 7f); lineTo(8f, 17f)
            moveTo(16f, 7f); lineTo(16f, 17f)
        }
    }
    val SheetAdd by lazy {
        icon("SheetAdd") {
            roundRect(4f, 3f, 12f, 16f, 2f)
            moveTo(18f, 15f); lineTo(18f, 21f)
            moveTo(15f, 18f); lineTo(21f, 18f)
        }
    }
    val SheetReorder by lazy {
        icon("SheetReorder") {
            roundRect(3f, 4f, 10f, 16f, 2f)
            moveTo(18f, 4f); lineTo(18f, 20f)
            moveTo(15.5f, 6.5f); lineTo(18f, 4f); lineTo(20.5f, 6.5f)
            moveTo(15.5f, 17.5f); lineTo(18f, 20f); lineTo(20.5f, 17.5f)
        }
    }
    val SheetSetup by lazy {
        icon("SheetSetup") {
            roundRect(4f, 3f, 11f, 16f, 2f)
            circle(17f, 17f, 3f)
            moveTo(17f, 12.5f); lineTo(17f, 14f)
            moveTo(17f, 20f); lineTo(17f, 21.5f)
            moveTo(12.5f, 17f); lineTo(14f, 17f)
            moveTo(20f, 17f); lineTo(21.5f, 17f)
        }
    }
    val SelectionCount by lazy {
        icon("SelectionCount") {
            moveTo(5f, 4f); lineTo(9f, 4f)
            moveTo(7f, 4f); lineTo(7f, 20f)
            moveTo(5f, 20f); lineTo(9f, 20f)
            moveTo(12f, 9f); lineTo(20f, 9f)
            moveTo(12f, 15f); lineTo(18f, 15f)
        }
    }
    val DocumentCount by lazy {
        icon("DocumentCount") {
            roundRect(5f, 3f, 14f, 18f, 3f)
            moveTo(10f, 8f); lineTo(9f, 16f)
            moveTo(15f, 8f); lineTo(14f, 16f)
            moveTo(8f, 10.5f); lineTo(16.5f, 10.5f)
            moveTo(7.5f, 13.5f); lineTo(16f, 13.5f)
        }
    }
    val ChangeNav by lazy {
        icon("ChangeNav") {
            moveTo(4f, 7f); lineTo(13f, 7f)
            moveTo(4f, 12f); lineTo(11f, 12f)
            moveTo(4f, 17f); lineTo(13f, 17f)
            moveTo(15.5f, 9f); lineTo(18f, 6f); lineTo(20.5f, 9f)
            moveTo(15.5f, 15f); lineTo(18f, 18f); lineTo(20.5f, 15f)
        }
    }
    val MarkupView by lazy {
        icon("MarkupView") {
            moveTo(2.5f, 12f); curveTo(7f, 4f, 17f, 4f, 21.5f, 12f)
            moveTo(21.5f, 12f); curveTo(17f, 20f, 7f, 20f, 2.5f, 12f)
            circle(12f, 12f, 3f)
        }
    }
    val ChangeList by lazy {
        icon("ChangeList") {
            roundRect(5f, 3f, 14f, 18f, 3f)
            moveTo(8f, 8f); lineTo(10f, 10f); lineTo(13f, 6.5f)
            moveTo(8f, 14f); lineTo(16f, 14f)
            moveTo(8f, 17f); lineTo(13f, 17f)
        }
    }
    val Comments by lazy {
        icon("Comments") {
            moveTo(3f, 4f); lineTo(16f, 4f); lineTo(16f, 13f); lineTo(8f, 13f); lineTo(5f, 16f); lineTo(5f, 13f); lineTo(3f, 13f); close()
            moveTo(19f, 8f); lineTo(21f, 8f); lineTo(21f, 17f); lineTo(19f, 17f); lineTo(19f, 20f); lineTo(16f, 17f); lineTo(11f, 17f)
        }
    }
    val Spelling by lazy {
        icon("Spelling") {
            moveTo(3f, 11.0f); lineTo(6.5f, 4f); lineTo(10.0f, 11.0f); moveTo(4.4f, 8.55f); lineTo(8.600000000000001f, 8.55f)
            moveTo(12f, 16f); lineTo(15f, 19f); lineTo(21f, 12f)
        }
    }
    val GrammarCheck by lazy {
        icon("GrammarCheck") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(4f, 11f); lineTo(14f, 11f)
            moveTo(4f, 17f); curveTo(6f, 14f, 8f, 20f, 10f, 17f)
            moveTo(10f, 17f); curveTo(12f, 14f, 14f, 20f, 16f, 17f)
            moveTo(16f, 17f); curveTo(17.5f, 15f, 19f, 16f, 20f, 17f)
        }
    }
    val Accessibility2 by lazy {
        icon("Accessibility2") {
            circle(12f, 5f, 2f)
            moveTo(4f, 9f); lineTo(12f, 10f); lineTo(20f, 9f)
            moveTo(12f, 10f); lineTo(12f, 14f)
            moveTo(8f, 21f); lineTo(12f, 14f); lineTo(16f, 21f)
        }
    }
    val ReadAloud by lazy {
        icon("ReadAloud") {
            moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 5f); lineTo(12f, 19f); lineTo(7f, 15f); lineTo(3f, 15f); close()
            moveTo(15f, 9f); curveTo(17f, 10.5f, 17f, 13.5f, 15f, 15f)
            moveTo(18f, 6f); curveTo(22f, 9f, 22f, 15f, 18f, 18f)
        }
    }
    val ShapeForm by lazy {
        icon("ShapeForm") {
            circle(8f, 8f, 5f)
            roundRect(11f, 11f, 10f, 10f, 1.5f)
        }
    }
    val Shapes by lazy {
        icon("Shapes") {
            moveTo(7f, 3f); lineTo(12f, 11f); lineTo(2f, 11f); close()
            circle(17f, 7f, 4f)
            roundRect(7f, 14f, 10f, 7f, 1.5f)
        }
    }
    val Rotation by lazy {
        icon("Rotation") {
            moveTo(19f, 9f); curveTo(16f, 2f, 5f, 3f, 5f, 12f)
            moveTo(5f, 12f); curveTo(5f, 21f, 17f, 22f, 19f, 15f)
            moveTo(19f, 4f); lineTo(19f, 9f); lineTo(14f, 9f)
        }
    }
    val LayerOrder by lazy {
        icon("LayerOrder") {
            moveTo(12f, 3f); lineTo(21f, 8f); lineTo(12f, 13f); lineTo(3f, 8f); close()
            moveTo(3f, 12f); lineTo(12f, 17f); lineTo(21f, 12f)
            moveTo(3f, 16f); lineTo(12f, 21f); lineTo(21f, 16f)
        }
    }
    val CellPadding by lazy {
        icon("CellPadding") {
            roundRect(3f, 3f, 18f, 18f, 2f)
            roundRect(8f, 8f, 8f, 8f, 1f)
        }
    }
    val RoundCorner by lazy {
        icon("RoundCorner") {
            moveTo(4f, 20f); curveTo(4f, 20f, 4f, 12f, 4f, 12f); curveTo(4f, 7f, 7f, 4f, 12f, 4f); lineTo(20f, 4f)
            circle(16f, 16f, 2f)
        }
    }
    val Formula by lazy {
        icon("Formula") {
            moveTo(11f, 4f); curveTo(8f, 3f, 8f, 6f, 8f, 9f); lineTo(8f, 20f)
            moveTo(5f, 10f); lineTo(11f, 10f)
            moveTo(13f, 11f); lineTo(20f, 19f)
            moveTo(20f, 11f); lineTo(13f, 19f)
        }
    }
    val TableToText by lazy {
        icon("TableToText") {
            roundRect(3f, 3f, 11f, 9f, 1f)
            moveTo(8.5f, 3f); lineTo(8.5f, 12f)
            moveTo(3f, 7.5f); lineTo(14f, 7.5f)
            moveTo(17f, 7f); lineTo(20f, 10f); lineTo(17f, 13f)
            moveTo(3f, 17f); lineTo(21f, 17f)
            moveTo(3f, 21f); lineTo(15f, 21f)
        }
    }
    val PaintBucket by lazy {
        icon("PaintBucket") {
            moveTo(4f, 11f); lineTo(11f, 4f); lineTo(18f, 11f); lineTo(11f, 18f); close()
            moveTo(4f, 11f); lineTo(18f, 11f)
            moveTo(9f, 2f); lineTo(11f, 4f)
            moveTo(20f, 15f); curveTo(23f, 19f, 22f, 21f, 20f, 21f); curveTo(18f, 21f, 17f, 19f, 20f, 15f)
        }
    }
    val ViewModes by lazy {
        icon("ViewModes") {
            moveTo(12f, 6f); curveTo(9f, 3f, 5f, 4f, 3f, 5f); lineTo(3f, 19f); curveTo(6f, 18f, 9f, 18f, 12f, 20f); curveTo(15f, 18f, 18f, 18f, 21f, 19f); lineTo(21f, 5f); curveTo(19f, 4f, 15f, 3f, 12f, 6f); lineTo(12f, 20f)
        }
    }
    val Focus by lazy {
        icon("Focus") {
            moveTo(3f, 8f); lineTo(3f, 3f); lineTo(8f, 3f)
            moveTo(16f, 3f); lineTo(21f, 3f); lineTo(21f, 8f)
            moveTo(21f, 16f); lineTo(21f, 21f); lineTo(16f, 21f)
            moveTo(8f, 21f); lineTo(3f, 21f); lineTo(3f, 16f)
            circle(12f, 12f, 3f)
        }
    }
    val TextColumns by lazy {
        icon("TextColumns") {
            moveTo(3f, 5f); lineTo(10f, 5f)
            moveTo(3f, 10f); lineTo(10f, 10f)
            moveTo(3f, 15f); lineTo(10f, 15f)
            moveTo(3f, 20f); lineTo(8f, 20f)
            moveTo(14f, 5f); lineTo(21f, 5f)
            moveTo(14f, 10f); lineTo(21f, 10f)
            moveTo(14f, 15f); lineTo(21f, 15f)
            moveTo(14f, 20f); lineTo(19f, 20f)
        }
    }
    val AllCaps by lazy {
        icon("AllCaps") {
            moveTo(2f, 15.0f); lineTo(6.5f, 6f); lineTo(11.0f, 15.0f); moveTo(3.8f, 11.850000000000001f); lineTo(9.2f, 11.850000000000001f)
            moveTo(13f, 15.0f); lineTo(17.5f, 6f); lineTo(22.0f, 15.0f); moveTo(14.8f, 11.850000000000001f); lineTo(20.2f, 11.850000000000001f)
            moveTo(2f, 19f); lineTo(22f, 19f)
        }
    }
    val SmallCaps by lazy {
        icon("SmallCaps") {
            moveTo(2f, 17f); lineTo(8f, 5f); lineTo(14f, 17f); moveTo(4.4f, 12.8f); lineTo(11.600000000000001f, 12.8f)
            moveTo(15f, 17f); lineTo(18f, 11f); lineTo(21f, 17f); moveTo(16.2f, 14.9f); lineTo(19.8f, 14.9f)
        }
    }
    val Multilevel by lazy {
        icon("Multilevel") {
            circle(4f, 5f, 1f)
            moveTo(8f, 5f); lineTo(21f, 5f)
            circle(8f, 12f, 1f)
            moveTo(12f, 12f); lineTo(21f, 12f)
            circle(12f, 19f, 1f)
            moveTo(16f, 19f); lineTo(21f, 19f)
        }
    }
    val ListFormat by lazy {
        icon("ListFormat") {
            circle(4f, 6f, 1f)
            moveTo(8f, 6f); lineTo(20f, 6f)
            circle(4f, 12f, 1f)
            moveTo(8f, 12f); lineTo(13f, 12f)
            moveTo(12f, 21f); lineTo(13f, 17f); lineTo(19f, 11f); lineTo(22f, 14f); lineTo(16f, 20f); lineTo(12f, 21f)
        }
    }
    val SubjectIndex by lazy {
        icon("SubjectIndex") {
            moveTo(3f, 9f); lineTo(6f, 3f); lineTo(9f, 9f); moveTo(4.2f, 6.9f); lineTo(7.800000000000001f, 6.9f)
            moveTo(13f, 6f); lineTo(21f, 6f)
            moveTo(3f, 13f); lineTo(9f, 13f); lineTo(3f, 20f); lineTo(9f, 20f)
            moveTo(13f, 17f); lineTo(21f, 17f)
        }
    }
    val SectionRemove by lazy {
        icon("SectionRemove") {
            moveTo(3f, 8f); lineTo(21f, 8f)
            moveTo(3f, 12f); lineTo(7f, 12f)
            moveTo(10f, 12f); lineTo(14f, 12f)
            moveTo(17f, 12f); lineTo(21f, 12f)
            moveTo(9f, 15f); lineTo(15f, 21f)
            moveTo(15f, 15f); lineTo(9f, 21f)
        }
    }
    val PageOfTotal by lazy {
        icon("PageOfTotal") {
            roundRect(5f, 3f, 14f, 18f, 3f)
            moveTo(8.5f, 8f); lineTo(10f, 7f); lineTo(10f, 11f)
            moveTo(15f, 8f); lineTo(9f, 16f)
            moveTo(13.5f, 14f); curveTo(14f, 12.5f, 17f, 13f, 15.5f, 15f); lineTo(13.5f, 17f); lineTo(16.5f, 17f)
        }
    }
    val Gradient by lazy {
        icon("Gradient") {
            roundRect(3f, 3f, 18f, 18f, 3f)
            moveTo(3f, 13f); lineTo(13f, 3f)
            moveTo(3f, 19f); lineTo(19f, 3f)
            moveTo(9f, 21f); lineTo(21f, 9f)
        }
    }
    val AllPages by lazy {
        icon("AllPages") {
            roundRect(8f, 3f, 12f, 15f, 2f)
            moveTo(5f, 6f); lineTo(5f, 21f); lineTo(16f, 21f)
            moveTo(11f, 8f); lineTo(17f, 8f)
            moveTo(11f, 12f); lineTo(17f, 12f)
        }
    }

}

private fun icon(name: String, filled: Boolean = false, draw: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = GlassTokens.Size.Icon,
        defaultHeight = GlassTokens.Size.Icon,
        viewportWidth = Viewport,
        viewportHeight = Viewport,
    ).path(
        fill = if (filled) SolidColor(Color.Black) else null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = GlassTokens.Stroke.Icon.value,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = draw,
    ).build()

private fun PathBuilder.plus(cx: Float, cy: Float) {
    moveTo(cx - 2.5f, cy); lineTo(cx + 2.5f, cy)
    moveTo(cx, cy - 2.5f); lineTo(cx, cy + 2.5f)
}

private fun PathBuilder.cross(cx: Float, cy: Float) {
    moveTo(cx - 2.2f, cy - 2.2f); lineTo(cx + 2.2f, cy + 2.2f)
    moveTo(cx + 2.2f, cy - 2.2f); lineTo(cx - 2.2f, cy + 2.2f)
}

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcToRelative(r, r, 0f, true, true, r * 2f, 0f)
    arcToRelative(r, r, 0f, true, true, -r * 2f, 0f)
    close()
}

private fun PathBuilder.roundRect(x: Float, y: Float, width: Float, height: Float, r: Float) {
    moveTo(x + r, y)
    lineTo(x + width - r, y)
    arcToRelative(r, r, 0f, false, true, r, r)
    lineTo(x + width, y + height - r)
    arcToRelative(r, r, 0f, false, true, -r, r)
    lineTo(x + r, y + height)
    arcToRelative(r, r, 0f, false, true, -r, -r)
    lineTo(x, y + r)
    arcToRelative(r, r, 0f, false, true, r, -r)
    close()
}

private fun PathBuilder.star() {
    moveTo(12f, 3f); lineTo(14.7f, 8.8f); lineTo(21f, 9.6f); lineTo(16.4f, 14f)
    lineTo(17.6f, 20.3f); lineTo(12f, 17.2f); lineTo(6.4f, 20.3f); lineTo(7.6f, 14f)
    lineTo(3f, 9.6f); lineTo(9.3f, 8.8f); close()
}
