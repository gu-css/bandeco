package br.unicamp.bandeco.domain.rating

import br.unicamp.bandeco.core.util.ZONA_UNICAMP
import br.unicamp.bandeco.domain.model.DiaCardapio
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.TipoRefeicao
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VotoJanelaTest {

    private val data = LocalDate.of(2026, 10, 13)

    private fun refeicao(tipo: TipoRefeicao) = Refeicao(
        data = data,
        tipo = tipo,
        pratoPrincipal = "Prato",
        acompanhamento = "",
        guarnicao = "",
        salada = "",
        sobremesa = "",
        bebida = "",
        obs = "",
    )

    private val horarios = mapOf(
        Restaurante.RU to mapOf(
            PeriodoRefeicao.ALMOCO to "10:30–14:00",
            PeriodoRefeicao.JANTAR to "17:30–19:45",
        ),
        Restaurante.RA to mapOf(
            PeriodoRefeicao.ALMOCO to "11:15–14:00",
            PeriodoRefeicao.JANTAR to "17:30–19:00",
        ),
    )

    private fun dia(vararg tipos: TipoRefeicao) = DiaCardapio(
        data = data,
        refeicoes = tipos.map(::refeicao),
        restaurantesAbertos = setOf(Restaurante.RU, Restaurante.RA),
        horariosDoObs = emptyMap(),
    )

    @Test
    fun `janela vai da menor abertura ate maior fechamento mais 30 min`() {
        val almoco = VotoJanela.janelaDoPeriodo(
            dia(TipoRefeicao.ALMOCO, TipoRefeicao.ALMOCO_VEGANO),
            horarios,
            PeriodoRefeicao.ALMOCO,
        )!!
        assertEquals(LocalTime.of(10, 30), almoco.inicio)
        assertEquals(LocalTime.of(14, 30), almoco.fim)

        val jantar = VotoJanela.janelaDoPeriodo(
            dia(TipoRefeicao.JANTAR, TipoRefeicao.JANTAR_VEGANO),
            horarios,
            PeriodoRefeicao.JANTAR,
        )!!
        assertEquals(LocalTime.of(17, 30), jantar.inicio)
        assertEquals(LocalTime.of(20, 15), jantar.fim)
    }

    @Test
    fun `abertaAgora respeita janela aberta e domingo sem jantar`() {
        val diaComum = dia(
            TipoRefeicao.ALMOCO,
            TipoRefeicao.ALMOCO_VEGANO,
            TipoRefeicao.JANTAR,
            TipoRefeicao.JANTAR_VEGANO,
        )
        assertFalse(VotoJanela.abertaAgora(LocalTime.of(10, 29), diaComum, horarios))
        assertTrue(VotoJanela.abertaAgora(LocalTime.of(10, 30), diaComum, horarios))
        assertTrue(VotoJanela.abertaAgora(LocalTime.of(14, 30), diaComum, horarios))
        assertFalse(VotoJanela.abertaAgora(LocalTime.of(14, 31), diaComum, horarios))
        assertTrue(VotoJanela.abertaAgora(LocalTime.of(20, 15), diaComum, horarios))
        assertFalse(VotoJanela.abertaAgora(LocalTime.of(20, 16), diaComum, horarios))

        val domingo = dia(TipoRefeicao.ALMOCO, TipoRefeicao.ALMOCO_VEGANO)
        assertNull(VotoJanela.janelaDoPeriodo(domingo, horarios, PeriodoRefeicao.JANTAR))
        assertFalse(VotoJanela.abertaAgora(LocalTime.of(18, 0), domingo, horarios))
    }

    @Test
    fun `mealId segue formato canonico data pipe periodo`() {
        assertEquals("2026-10-13|ALMOCO", VotoJanela.mealId(data, PeriodoRefeicao.ALMOCO))
        assertEquals("2026-10-13|JANTAR", VotoJanela.mealId(data, PeriodoRefeicao.JANTAR))
    }

    @Test
    fun `janelaDoPeriodo ignora refeicao em branco e fechaEmMs usa zona Unicamp`() {
        val diaEmBranco = DiaCardapio(
            data = data,
            refeicoes = listOf(refeicao(TipoRefeicao.ALMOCO).copy(pratoPrincipal = "   ")),
            restaurantesAbertos = setOf(Restaurante.RU),
            horariosDoObs = emptyMap(),
        )
        assertNull(VotoJanela.janelaDoPeriodo(diaEmBranco, horarios, PeriodoRefeicao.ALMOCO))

        val janela = VotoJanela.janelaDoPeriodo(
            dia(TipoRefeicao.ALMOCO),
            horarios,
            PeriodoRefeicao.ALMOCO,
        )!!
        val esperadoMs = data.atTime(janela.fim).atZone(ZONA_UNICAMP).toInstant().toEpochMilli()
        assertEquals(esperadoMs, VotoJanela.fechaEmMs(data, janela))
    }
}
