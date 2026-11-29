package br.unicamp.bandeco.ui.home

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.CurvaFila
import br.unicamp.bandeco.domain.model.DiaCardapio
import br.unicamp.bandeco.domain.model.MediaVoto
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.ui.theme.StatusBusyBgDark
import br.unicamp.bandeco.ui.theme.StatusBusyBgLight
import br.unicamp.bandeco.ui.theme.StatusBusyDark
import br.unicamp.bandeco.ui.theme.StatusBusyLight
import br.unicamp.bandeco.ui.theme.StatusGoodBgDark
import br.unicamp.bandeco.ui.theme.StatusGoodBgLight
import br.unicamp.bandeco.ui.theme.StatusGoodDark
import br.unicamp.bandeco.ui.theme.StatusGoodLight
import br.unicamp.bandeco.ui.theme.StatusWarnBgDark
import br.unicamp.bandeco.ui.theme.StatusWarnBgLight
import br.unicamp.bandeco.ui.theme.StatusWarnDark
import br.unicamp.bandeco.ui.theme.StatusWarnLight
import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale

enum class NivelLotacao(
    val shortLabel: String,
    val fullLabel: String,
) {
    VAZIO("Vazio", "Vazio"),
    TRANQUILO("Tranq.", "Tranquilo"),
    MODERADO("Mod.", "Moderado"),
    CHEIO("Cheio", "Cheio"),
    LOTADO("Lotado", "Lotado"),
    FECHADO("Fechado", "Fechado"),
    INDISPONIVEL("--", "Indisponível"),
}

@Composable
fun NivelLotacao.dotColor(): Color {
    val dark = isSystemInDarkTheme()
    return when (this) {
        NivelLotacao.VAZIO, NivelLotacao.TRANQUILO -> if (dark) StatusGoodDark else StatusGoodLight
        NivelLotacao.MODERADO -> if (dark) StatusWarnDark else StatusWarnLight
        NivelLotacao.CHEIO, NivelLotacao.LOTADO -> if (dark) StatusBusyDark else StatusBusyLight
        NivelLotacao.FECHADO, NivelLotacao.INDISPONIVEL -> MaterialTheme.colorScheme.outline
    }
}

@Composable
fun NivelLotacao.containerColor(): Color {
    val dark = isSystemInDarkTheme()
    return when (this) {
        NivelLotacao.VAZIO, NivelLotacao.TRANQUILO -> if (dark) StatusGoodBgDark else StatusGoodBgLight
        NivelLotacao.MODERADO -> if (dark) StatusWarnBgDark else StatusWarnBgLight
        NivelLotacao.CHEIO, NivelLotacao.LOTADO -> if (dark) StatusBusyBgDark else StatusBusyBgLight
        NivelLotacao.FECHADO, NivelLotacao.INDISPONIVEL -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
}

data class RestaurantQueueSummary(
    val restaurante: Restaurante,
    val nivel: NivelLotacao,
    val pessoas: Int? = null,
    val fechado: Boolean = false,
)

data class DayChipUi(
    val data: LocalDate,
    val titulo: String,
    val isHoje: Boolean = false,
)

sealed interface CartaoPillState {
    data object Desconectado : CartaoPillState
    data object Bolsista : CartaoPillState
    data class Saldo(
        val saldo: Double,
        val refeicoesRestantes: Int,
        val oculto: Boolean = false,
    ) : CartaoPillState
}

enum class HomeSheetType {
    QUEUE_CAMERAS,
    RA_PASS,
    RA_LOGIN,
}

data class QueueHoursRowUi(
    val restaurante: Restaurante,
    val almoco: String,
    val jantar: String,
    val fechadoHoje: Boolean = false,
)

data class CameraSnapshotUi(
    val pessoas: Int? = null,
    val nivel: NivelLotacao = NivelLotacao.INDISPONIVEL,
    val imageJpgB64: String? = null,
    val lastUpdateLabel: String? = null,
    val isStale: Boolean = false,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
)

data class RestaurantQueueCardUi(
    val restaurante: Restaurante,
    val nivel: NivelLotacao,
    val pessoas: Int? = null,
    val fechado: Boolean = false,
    val horarioFuncionamento: String = "",
)

data class QueueSheetUiState(
    val selectedRestaurante: Restaurante = Restaurante.RU,
    val selectedRuCameraIndex: Int = 0,
    val isRefreshing: Boolean = false,
    val restaurants: List<RestaurantQueueCardUi> = emptyList(),
    val camera: CameraSnapshotUi = CameraSnapshotUi(),
    val curva: CurvaFila? = null,
    val horariosTabela: List<QueueHoursRowUi> = emptyList(),
)

data class RaPassUiState(
    val matricula: String = "",
    val saldo: Double = 0.0,
    val categoria: CategoriaRefeicao = CategoriaRefeicao.ESTUDANTE,
    val ocultarSaldo: Boolean = false,
    val alertaSaldoBaixo: Boolean = true,
    val isRefreshing: Boolean = false,
    val erroAtualizacao: String? = null,
    val ultimaAtualizacao: String? = null,
) {
    val refeicoesRestantes: Int
        get() = if (categoria == CategoriaRefeicao.BOLSISTA || categoria.precoRefeicao <= 0.0) {
            0
        } else {
            (saldo / categoria.precoRefeicao).toInt().coerceAtLeast(0)
        }

    val segmentosPreenchidos: Int
        get() = refeicoesRestantes.coerceIn(0, 8)
}

data class RaLoginUiState(
    val raInput: String = "",
    val senhaInput: String = "",
    val isLoading: Boolean = false,
    val erro: String? = null,
)

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val diasDisponiveis: List<DayChipUi> = emptyList(),
    val dataSelecionada: LocalDate = LocalDate.now(),
    val periodoSelecionado: PeriodoRefeicao = PeriodoRefeicao.ALMOCO,
    val diaCardapio: DiaCardapio? = null,
    val conteudoExibicao: ConteudoExibicao = ConteudoExibicao.AMBOS,
    val mostrarAlergias: Boolean = true,
    val mostrarFilas: Boolean = true,
    val mostrarAvaliacao: Boolean = true,
    val horariosPeriodo: List<Pair<Restaurante, String>> = emptyList(),
    val jantarNaoServido: Boolean = false,
    val jantarNaoDivulgado: Boolean = false,
    val avisoSomenteRs: Boolean = false,
    val alergenosSanitizados: List<String> = emptyList(),
    val filasResumo: List<RestaurantQueueSummary> = emptyList(),
    val fimDeSemanaSomenteRs: Boolean = false,
    val cartaoPill: CartaoPillState = CartaoPillState.Desconectado,
    val janelaVotoAberta: Boolean = false,
    val votoResumo: MediaVoto? = null,
    val mensagemErro: String? = null,
    val queueSheetState: QueueSheetUiState = QueueSheetUiState(),
    val raPassState: RaPassUiState = RaPassUiState(),
    val raLoginState: RaLoginUiState = RaLoginUiState(),
)

private val PT_BR = Locale.forLanguageTag("pt-BR")
private val SIGLA_PAREN_REGEX = Regex("""\(([^)]+)\)""")
private val WHITESPACE_REGEX = Regex("""\s+""")
private val RICE_WORDING_REGEX = Regex("""\b(branco|integral)\b""", RegexOption.IGNORE_CASE)

internal fun formatarVariantesPrato(texto: String): List<String> {
    if (texto.isBlank()) return emptyList()
    return texto.split('|')
        .mapNotNull { raw ->
            val cleaned = raw.trim().replace(WHITESPACE_REGEX, " ")
            if (cleaned.isEmpty()) null else normalizarCaixaPrato(cleaned)
        }
}

private fun normalizarCaixaPrato(texto: String): String {
    // Preserva siglas de restaurantes em maiúsculo dentro de parênteses, ex: (RU, RA), (RS).
    val lower = texto.lowercase(PT_BR)
    val chars = lower.toCharArray()
    if (chars.isNotEmpty()) {
        chars[0] = chars[0].uppercaseChar()
    }
    var result = String(chars)
    result = SIGLA_PAREN_REGEX.replace(result) { match ->
        val inner = match.groupValues[1]
        val tokens = inner.split(',', '/', ' ').filter { it.isNotBlank() }
        val allShortAcronyms = tokens.isNotEmpty() && tokens.all {
            it.equals("ru", ignoreCase = true) ||
                it.equals("ra", ignoreCase = true) ||
                it.equals("rs", ignoreCase = true)
        }
        if (allShortAcronyms) "(${inner.uppercase(PT_BR)})" else match.value
    }
    return result
}

private fun normalizarComparacao(texto: String): String {
    val decomposed = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
    val noAccents = decomposed.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
    return noAccents
        .lowercase(PT_BR)
        .replace(WHITESPACE_REGEX, " ")
        .trim()
}

internal fun pratosPrincipaisIguais(tradicional: String, vegano: String): Boolean {
    val normTrad = normalizarComparacao(tradicional)
    val normVeg = normalizarComparacao(vegano)
    return normTrad.isNotEmpty() && normTrad == normVeg
}

internal fun itensSecundariosDiferem(tradicional: String, vegano: String): Boolean {
    val normTrad = normalizarComparacao(RICE_WORDING_REGEX.replace(tradicional, ""))
    val normVeg = normalizarComparacao(RICE_WORDING_REGEX.replace(vegano, ""))
    if (normVeg.isEmpty()) return false
    return normTrad != normVeg
}

internal fun formatarReais(valor: Double): String =
    String.format(PT_BR, "R$ %.2f", valor)

internal fun CartaoPillState.labelTexto(): String = when (this) {
    CartaoPillState.Desconectado -> "Entrar RA"
    CartaoPillState.Bolsista -> "Bolsista · Isento"
    is CartaoPillState.Saldo -> if (oculto) {
        "R$ ••••"
    } else {
        "${formatarReais(saldo)} · $refeicoesRestantes ref"
    }
}
