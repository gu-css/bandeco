package br.unicamp.bandeco.domain.menu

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

class FocoRefeicaoTest {

    private val horarios = mapOf(
        Restaurante.RU to mapOf(
            PeriodoRefeicao.ALMOCO to "10:30–14:00",
            PeriodoRefeicao.JANTAR to "17:30–19:45",
        ),
        Restaurante.RA to mapOf(
            PeriodoRefeicao.ALMOCO to "11:15–14:00",
            PeriodoRefeicao.JANTAR to "17:30–19:00",
        ),
        Restaurante.RS to mapOf(
            PeriodoRefeicao.ALMOCO to "11:00–14:00",
            PeriodoRefeicao.JANTAR to "17:30–19:00",
        ),
    )

    private val qui = LocalDate.of(2026, 10, 8)
    private val sex = LocalDate.of(2026, 10, 9)
    private val dom = LocalDate.of(2026, 10, 11)
    private val seg = LocalDate.of(2026, 10, 12)

    private fun refeicao(data: LocalDate, tipo: TipoRefeicao, prato: String) =
        Refeicao(data, tipo, prato, "", "", "", "", "", "")

    private fun dia(data: LocalDate, tipos: List<TipoRefeicao>) = DiaCardapio(
        data = data,
        refeicoes = tipos.map { refeicao(data, it, "Prato $it") },
        restaurantesAbertos = setOf(Restaurante.RU, Restaurante.RA, Restaurante.RS),
        horariosDoObs = emptyMap(),
    )

    @Test
    fun `aberto no almoco de hoje as 11h30`() {
        val foco = focarRefeicao(
            dias = listOf(dia(qui, TipoRefeicao.entries)),
            horariosPorRestaurante = horarios,
            dataAtual = qui,
            horaAtual = LocalTime.of(11, 30),
        )!!

        assertTrue(foco.aberto)
        assertEquals(PeriodoRefeicao.ALMOCO, foco.periodo)
        assertFalse(foco.amanha)
        assertEquals("Prato ALMOCO", foco.tradicional?.pratoPrincipal)
    }

    @Test
    fun `apos fechamento do almoco avanca foco para jantar`() {
        val foco = focarRefeicao(
            dias = listOf(dia(qui, TipoRefeicao.entries)),
            horariosPorRestaurante = horarios,
            dataAtual = qui,
            horaAtual = LocalTime.of(14, 15),
        )!!

        assertFalse(foco.aberto)
        assertEquals(PeriodoRefeicao.JANTAR, foco.periodo)
        assertEquals(LocalTime.of(17, 30), foco.abreEm)
    }

    @Test
    fun `antes da abertura mostra abreEm`() {
        val foco = focarRefeicao(
            dias = listOf(dia(qui, TipoRefeicao.entries)),
            horariosPorRestaurante = horarios,
            dataAtual = qui,
            horaAtual = LocalTime.of(9, 0),
        )!!

        assertFalse(foco.aberto)
        assertEquals(PeriodoRefeicao.ALMOCO, foco.periodo)
        assertEquals(LocalTime.of(10, 30), foco.abreEm)
    }

    @Test
    fun `depois da janta foca almoco de amanha`() {
        val foco = focarRefeicao(
            dias = listOf(dia(qui, TipoRefeicao.entries), dia(sex, TipoRefeicao.entries)),
            horariosPorRestaurante = horarios,
            dataAtual = qui,
            horaAtual = LocalTime.of(21, 0),
        )!!

        assertTrue(foco.amanha)
        assertEquals(sex, foco.data)
        assertEquals(PeriodoRefeicao.ALMOCO, foco.periodo)
        assertEquals(LocalTime.of(10, 30), foco.abreEm)
    }

    @Test
    fun `domingo sem jantar pula para segunda`() {
        val dias = listOf(
            dia(dom, listOf(TipoRefeicao.ALMOCO, TipoRefeicao.ALMOCO_VEGANO)),
            dia(seg, TipoRefeicao.entries),
        )
        val foco = focarRefeicao(dias, horarios, dataAtual = dom, horaAtual = LocalTime.of(15, 0))!!

        assertTrue(foco.amanha)
        assertEquals(seg, foco.data)
        assertEquals(PeriodoRefeicao.ALMOCO, foco.periodo)
    }

    @Test
    fun `sem cardapio devolve null`() {
        assertNull(focarRefeicao(emptyList(), horarios, dataAtual = qui, horaAtual = LocalTime.of(12, 0)))
    }
}
