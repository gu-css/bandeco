package br.unicamp.bandeco.ui.sheets

import br.unicamp.bandeco.core.util.NivelLotacao
import br.unicamp.bandeco.domain.model.CurvaFila
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.SlotFila
import br.unicamp.bandeco.ui.home.QueueSheetUiState
import br.unicamp.bandeco.ui.home.RestaurantQueueCardUi

object QueueUiHelpers {

    val RU_CAMERA_LABELS = listOf(
        "1. Entrada externa",
        "2. Fila interna",
    )

    fun hasMultipleCameras(restaurante: Restaurante): Boolean =
        restaurante == Restaurante.RU

    fun ordenarCardsCanonico(
        cards: List<RestaurantQueueCardUi>,
    ): List<RestaurantQueueCardUi> =
        Restaurante.entries.map { rest ->
            cards.firstOrNull { it.restaurante == rest }
                ?: RestaurantQueueCardUi(
                    restaurante = rest,
                    nivel = NivelLotacao.INDISPONIVEL,
                )
        }

    fun formatStaleMessage(lastUpdateLabel: String?): String {
        val hora = lastUpdateLabel?.trim().orEmpty()
        return if (hora.isEmpty()) {
            "Imagem parada"
        } else {
            "Imagem parada às $hora"
        }
    }

    fun chartMaxValor(curva: CurvaFila): Int {
        val maxSlot = curva.slots.maxOfOrNull { slot ->
            maxOf(slot.mediaHistorica, slot.hojePessoas ?: 0)
        } ?: 0
        return maxOf(maxSlot, 10)
    }

    fun slotDestaqueAtual(curva: CurvaFila): SlotFila? =
        curva.slots.firstOrNull { it.slotAtual }
            ?: curva.slots.lastOrNull { it.hojePessoas != null }

    fun selectedCard(state: QueueSheetUiState): RestaurantQueueCardUi? =
        ordenarCardsCanonico(state.restaurants)
            .firstOrNull { it.restaurante == state.selectedRestaurante }
}
