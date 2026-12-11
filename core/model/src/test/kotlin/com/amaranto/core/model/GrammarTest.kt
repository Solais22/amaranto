package com.amaranto.core.model

import com.amaranto.core.model.block.Paragraph
import com.amaranto.core.model.block.Run
import com.amaranto.core.model.review.Grammar
import com.amaranto.core.model.review.GrammarRule
import com.amaranto.core.model.page.Section
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GrammarTest {
    private fun rules(text: String) = Grammar.checkText(text).map { it.rule }

    /** Aplica la primera sugerencia de cada duda, de atrás hacia adelante. */
    private fun fixed(text: String): String {
        var result = text
        for (issue in Grammar.checkText(text).reversed()) {
            val suggestion = issue.suggestion ?: continue
            result = result.substring(0, issue.start) + suggestion + result.substring(issue.end)
        }
        return result
    }

    @Test
    fun `detecta palabras repetidas y respeta las que se repiten a proposito`() {
        assertEquals(listOf(GrammarRule.PALABRA_REPETIDA), rules("Vi el el parque"))
        assertEquals("Esto es es una prueba".let { fixed(it) }, "Esto es una prueba")
        assertTrue(rules("Dijo ja ja y se fue").isEmpty())
        assertTrue(rules("Es muy muy bonito").isEmpty())
        // Las repeticiones con otra palabra en medio, o dentro de una palabra, no cuentan.
        assertTrue(rules("Casa casas casa").isEmpty())
    }

    @Test
    fun `detecta espacios sobrantes y faltantes`() {
        assertEquals("Hola mundo", fixed("Hola   mundo"))
        assertEquals("Hola, mundo", fixed("Hola , mundo"))
        assertEquals("Hola, mundo", fixed("Hola,mundo"))
        assertEquals("Fin. Otra frase", fixed("Fin.Otra frase"))
        // La sangría al empezar y las direcciones no se tocan.
        assertTrue(rules("    sangría").isEmpty())
        assertTrue(rules("escribe a ana@correo.com,luis@correo.com").isEmpty())
        assertTrue(rules("mira www.ejemplo.com/a,b").isEmpty())
    }

    @Test
    fun `revisa los signos de interrogacion y exclamacion`() {
        assertTrue(rules("¿Qué hora es?").isEmpty())
        assertTrue(rules("¡Hola! ¿Cómo estás?").isEmpty())
        assertEquals(listOf(GrammarRule.SIGNO_SIN_APERTURA), rules("Qué hora es?"))
        assertEquals(listOf(GrammarRule.SIGNO_SIN_CIERRE), rules("¿Qué hora es"))
        assertEquals(listOf(GrammarRule.SIGNO_SIN_APERTURA), rules("Qué bien!"))
        // Las direcciones con parámetros no son preguntas.
        assertTrue(rules("entra a pagina.com/ver?id=4").isEmpty())
    }

    @Test
    fun `revisa parentesis y comillas angulares`() {
        assertTrue(rules("Texto (con nota) y «cita»").isEmpty())
        assertEquals(listOf(GrammarRule.PARENTESIS_SIN_PAREJA), rules("Texto (sin cerrar"))
        assertEquals(listOf(GrammarRule.PARENTESIS_SIN_PAREJA), rules("Texto sin abrir) más"))
        assertTrue(rules("1) Primer punto").isEmpty())
        assertTrue(rules("Qué bien :)").isEmpty())
        assertEquals(listOf(GrammarRule.PARENTESIS_SIN_PAREJA), rules("Dijo «hola"))
    }

    @Test
    fun `pide mayuscula despues de un punto salvo en abreviaturas`() {
        assertEquals("Llegó tarde. Ya no había nada", fixed("Llegó tarde. ya no había nada"))
        assertTrue(rules("Compré pan, leche, etc. y fruta").isEmpty())
        assertTrue(rules("Mira el pág. siguiente").isEmpty())
        assertTrue(rules("Vive en EE.UU. y trabaja ahí").isEmpty())
        assertTrue(rules("Mide 3.5 metros. Es largo").isEmpty())
    }

    @Test
    fun `corrige contracciones y expresiones frecuentes`() {
        assertEquals("Vengo del parque y voy al cine", fixed("Vengo de el parque y voy a el cine"))
        assertEquals("Del cielo", fixed("De el cielo"))
        // Un nombre propio con mayúscula no se contrae.
        assertTrue(rules("Lee El País").isEmpty())
        assertEquals("Espero que haya paz, por favor", fixed("Espero que haiga paz, porfavor"))
        assertEquals("Es mejor así", fixed("Es más mejor así"))
        assertEquals("Haya", fixed("Haiga"))
        assertEquals("Tú viniste", fixed("Tú vinistes"))
    }

    @Test
    fun `las posiciones van en puntos de codigo y los avisos no se pisan`() {
        val text = "😀 Hola  mundo"
        val issue = Grammar.checkText(text, block = 7).single()
        assertEquals(7, issue.block)
        // «😀 Hola» son 6 puntos de código; los dos espacios empiezan ahí.
        assertEquals(6, issue.start)
        assertEquals(8, issue.end)
        assertEquals(listOf(GrammarRule.PALABRA_REPETIDA, GrammarRule.ESPACIO_DOBLE), rules("el el  el"))
    }

    @Test
    fun `revisa el documento por parrafos y devuelve el bloque de cada duda`() {
        val document = Document(
            listOf(
                Section(
                    listOf(
                        Paragraph(listOf(Run("Todo bien"))),
                        Paragraph(listOf(Run("Hay  un error"))),
                        Paragraph(listOf(Run("   "))),
                        Paragraph(listOf(Run("Otro otro caso"))),
                    ),
                ),
            ),
        )
        val issues = Grammar.check(document)
        assertEquals(listOf(1, 3), issues.map { it.block })
    }

    @Test
    fun `un texto limpio no genera avisos`() {
        val text = "El día amaneció claro. Fui al mercado (como siempre) y compré pan; después, volví a casa. ¿Y tú? ¡Qué pereza!"
        assertTrue(rules(text).isEmpty(), Grammar.checkText(text).toString())
    }
}
