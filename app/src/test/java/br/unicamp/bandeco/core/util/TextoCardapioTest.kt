package br.unicamp.bandeco.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TextoCardapioTest {

    @Test
    fun `converte caixa alta em caixa de frase`() {
        assertEquals("Strogonoff de frango", TextoCardapio.paraCaixaNormal("STROGONOFF DE FRANGO"))
        assertEquals("Arroz e feijão", TextoCardapio.paraCaixaNormal("ARROZ E FEIJÃO"))
    }

    @Test
    fun `preserva acronimos RU RA RS PTS e codigos`() {
        assertEquals("Strogonoff de PTS", TextoCardapio.paraCaixaNormal("STROGONOFF DE PTS"))
        assertEquals("Servido no RU, RA e RS", TextoCardapio.paraCaixaNormal("SERVIDO NO RU, RA E RS"))
        assertEquals("Turma MC322", TextoCardapio.paraCaixaNormal("TURMA MC322"))
    }

    @Test
    fun `separa variantes por pipe com marcadores quando houver mais de uma`() {
        val bruto = "TORTA DE GRÃO DE BICO (RU, RA)|torta de grão de bico com brócolis (RS)"
        assertEquals(
            "Torta de grão de bico (RU, RA)\nTorta de grão de bico com brócolis (RS)",
            TextoCardapio.paraCaixaNormal(bruto),
        )
        assertEquals(
            "• Torta de grão de bico (RU, RA)\n• Torta de grão de bico com brócolis (RS)",
            TextoCardapio.paraMarcadores(bruto),
        )
        assertEquals("Strogonoff de frango", TextoCardapio.paraMarcadores("STROGONOFF DE FRANGO"))
    }

    @Test
    fun `limparAviso remove locais copo e horarios mantendo alergenicos`() {
        val obs = "As refeições serão servidas no RS.\n" +
            "TODOS OS DIAS SÃO SEM COPO.\n" +
            "DESJEJUM: 7h-8h30. ALMOÇO: 11h-14h.\n" +
            "JANTAR: 17h30-19h.\n" +
            "CONTÉM GLÚTEN NO PÃO."
        assertEquals(
            "Contém glúten no pão.",
            TextoCardapio.paraCaixaNormal(TextoCardapio.limparAviso(obs)),
        )
    }

    @Test
    fun `texto vazio ou nulo continua vazio`() {
        assertEquals("", TextoCardapio.paraCaixaNormal(null))
        assertEquals("", TextoCardapio.paraCaixaNormal(""))
        assertEquals("", TextoCardapio.paraMarcadores(null))
    }
}
