package br.unicamp.bandeco.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

        val semHistoricoComZero = CurvaFila(
            restaurante = Restaurante.RU,
            diaSemana = 2,
            slots = listOf(SlotFila("12:00", mediaHistorica = 0, hojePessoas = 0, slotAtual = true)),
        )
        assertEquals("Agora: Na média", semHistoricoComZero.comparacaoAgora)

        val semHistoricoComFila = CurvaFila(
            restaurante = Restaurante.RU,
            diaSemana = 2,
            slots = listOf(SlotFila("12:00", mediaHistorica = 0, hojePessoas = 10, slotAtual = true)),
        )
        assertEquals("Agora: Acima da média", semHistoricoComFila.comparacaoAgora)

        val slotAtualSemLeitura = CurvaFila(
            restaurante = Restaurante.RU,
            diaSemana = 2,
            slots = listOf(
                SlotFila("11:45", mediaHistorica = 40, hojePessoas = 10, slotAtual = false),
                SlotFila("12:00", mediaHistorica = 40, hojePessoas = null, slotAtual = true),
            ),
        )
        assertEquals("Agora: Abaixo da média", slotAtualSemLeitura.comparacaoAgora)
    }

    @Test
    fun `horariosDoPeriodo retorna vazio para jantar de domingo mesmo com RS no mapa`() {
        val domingo = DiaCardapio(
            data = LocalDate.of(2026, 10, 18),
            refeicoes = emptyList(),
            restaurantesAbertos = setOf(Restaurante.RS),
        )
        val mapa = mapOf(
            Restaurante.RS to mapOf(
                PeriodoRefeicao.ALMOCO to "11:00–14:00",
                PeriodoRefeicao.JANTAR to "17:30–19:00",
            ),
        )
        assertTrue(horariosDoPeriodo(domingo, mapa, PeriodoRefeicao.JANTAR).isEmpty())
        assertEquals(listOf(Restaurante.RS to "11:00–14:00"), horariosDoPeriodo(domingo, mapa, PeriodoRefeicao.ALMOCO))
    }
}
