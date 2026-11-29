package br.unicamp.bandeco.ui.sheets

import br.unicamp.bandeco.core.util.NivelLotacao
import br.unicamp.bandeco.domain.model.CurvaFila
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.SlotFila
import br.unicamp.bandeco.ui.home.RestaurantQueueCardUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueUiStateTest {

    @Test
    fun `ordenarCardsCanonico always outputs RU RA RS order and fills missing entries`() {
        val input = listOf(
            RestaurantQueueCardUi(Restaurante.RS, NivelLotacao.TRANQUILO, pessoas = 8),
            RestaurantQueueCardUi(Restaurante.RU, NivelLotacao.MODERADO, pessoas = 22),
        )
        val ordered = QueueUiHelpers.ordenarCardsCanonico(input)

        assertEquals(listOf(Restaurante.RU, Restaurante.RA, Restaurante.RS), ordered.map { it.restaurante })
        assertEquals(NivelLotacao.MODERADO, ordered[0].nivel)
        assertEquals(NivelLotacao.INDISPONIVEL, ordered[1].nivel)
        assertEquals(NivelLotacao.TRANQUILO, ordered[2].nivel)
    }

    @Test
    fun `hasMultipleCameras is true only for RU`() {
        assertTrue(QueueUiHelpers.hasMultipleCameras(Restaurante.RU))
        assertFalse(QueueUiHelpers.hasMultipleCameras(Restaurante.RA))
        assertFalse(QueueUiHelpers.hasMultipleCameras(Restaurante.RS))
    }

    @Test
    fun `formatStaleMessage formats HH MM timestamp or fallback`() {
        assertEquals("Imagem parada às 11:42", QueueUiHelpers.formatStaleMessage("11:42"))
        assertEquals("Imagem parada", QueueUiHelpers.formatStaleMessage(null))
        assertEquals("Imagem parada", QueueUiHelpers.formatStaleMessage("   "))
    }

    @Test
    fun `chartMaxValor and slotDestaqueAtual handle curve slots correctly`() {
        val curva = CurvaFila(
            restaurante = Restaurante.RU,
            diaSemana = 2,
            slots = listOf(
                SlotFila("11:30", mediaHistorica = 25, hojePessoas = 18, slotAtual = false),
                SlotFila("11:45", mediaHistorica = 40, hojePessoas = 30, slotAtual = true),
                SlotFila("12:00", mediaHistorica = 55, hojePessoas = null, slotAtual = false),
            ),
        )

        assertEquals(55, QueueUiHelpers.chartMaxValor(curva))
        assertEquals("11:45", QueueUiHelpers.slotDestaqueAtual(curva)?.horario)

        val emptyCurva = CurvaFila(restaurante = Restaurante.RA, diaSemana = 2, slots = emptyList())
        assertEquals(10, QueueUiHelpers.chartMaxValor(emptyCurva))
        assertNull(QueueUiHelpers.slotDestaqueAtual(emptyCurva))
    }
}
