package br.unicamp.bandeco.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatacaoTest {

    @Test
    fun `formatarSaldo formata em reais pt-BR`() {
        assertEquals("R$ 12,00", formatarSaldo(12.0))
        assertEquals("R$ 45,50", formatarSaldo(45.5))
        assertEquals("R$ 0,00", formatarSaldo(0.0))
    }

    @Test
    fun `rotuloRefeicoes usa plural e singular corretos`() {
        assertEquals("Não dá para nenhuma refeição", rotuloRefeicoes(-1))
        assertEquals("Não dá para nenhuma refeição", rotuloRefeicoes(0))
        assertEquals("Dá para 1 refeição", rotuloRefeicoes(1))
        assertEquals("Dá para 5 refeições", rotuloRefeicoes(5))
    }
}
