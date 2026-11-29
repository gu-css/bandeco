package br.unicamp.bandeco.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DomainModelsTest {

    @Test
    fun `Restaurante fromSigla resolves canonical names in-insensitively`() {
        assertEquals(Restaurante.RU, Restaurante.fromSigla("ru"))
        assertEquals(Restaurante.RA, Restaurante.fromSigla(" RA "))
        assertEquals(Restaurante.RS, Restaurante.fromSigla("RS"))
        assertNull(Restaurante.fromSigla("RX"))
    }

    @Test
    fun `CurvaFila comparacaoAgora classifies current load against historical average`() {
        val abaixo = CurvaFila(
            restaurante = Restaurante.RU,
            diaSemana = 2,
            slots = listOf(SlotFila("11:45", mediaHistorica = 40, hojePessoas = 20, slotAtual = true)),
        )
        assertEquals("Agora: Abaixo da média", abaixo.comparacaoAgora)

        val acima = CurvaFila(
            restaurante = Restaurante.RU,
            diaSemana = 2,
            slots = listOf(SlotFila("12:00", mediaHistorica = 30, hojePessoas = 45, slotAtual = true)),
        )
        assertEquals("Agora: Acima da média", acima.comparacaoAgora)
    }
}
