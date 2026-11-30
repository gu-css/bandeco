package br.unicamp.bandeco.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import br.unicamp.bandeco.core.util.NivelLotacao
import br.unicamp.bandeco.core.util.formatarSaldo
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.CurvaFila
import br.unicamp.bandeco.domain.model.DiaCardapio
import br.unicamp.bandeco.domain.model.MediaVoto
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.ReleaseUpdate
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.saldo.SaldoAvisoPolicy
import br.unicamp.bandeco.ui.theme.LocalBandecoDarkTheme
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
import java.time.LocalDate
import java.util.Locale

@Composable
fun NivelLotacao.dotColor(): Color {
    val dark = LocalBandecoDarkTheme.current
    return when (this) {
        NivelLotacao.VAZIO, NivelLotacao.TRANQUILO -> if (dark) StatusGoodDark else StatusGoodLight
        NivelLotacao.MODERADO -> if (dark) StatusWarnDark else StatusWarnLight
        NivelLotacao.CHEIO, NivelLotacao.LOTADO -> if (dark) StatusBusyDark else StatusBusyLight
        NivelLotacao.FECHADO, NivelLotacao.INDISPONIVEL -> MaterialTheme.colorScheme.outline
    }
}

@Composable
fun NivelLotacao.containerColor(): Color {
    val dark = LocalBandecoDarkTheme.current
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
    val imageJpgBytes: ByteArray? = null,
    val lastUpdateLabel: String? = null,
    val isStale: Boolean = false,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CameraSnapshotUi) return false
        return pessoas == other.pessoas &&
            nivel == other.nivel &&
            imageJpgBytes.contentEquals(other.imageJpgBytes) &&
            lastUpdateLabel == other.lastUpdateLabel &&
            isStale == other.isStale &&
            isLoading == other.isLoading &&
            hasError == other.hasError
    }

    override fun hashCode(): Int {
        var result = pessoas ?: 0
        result = 31 * result + nivel.hashCode()
        result = 31 * result + (imageJpgBytes?.contentHashCode() ?: 0)
        result = 31 * result + (lastUpdateLabel?.hashCode() ?: 0)
        result = 31 * result + isStale.hashCode()
        result = 31 * result + isLoading.hashCode()
        result = 31 * result + hasError.hashCode()
        return result
    }
}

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
    val precoRefeicaoOverride: Double? = null,
    val precosRemotos: Map<CategoriaRefeicao, Double> = emptyMap(),
    val ocultarSaldo: Boolean = false,
    val alertaSaldoBaixo: Boolean = true,
    val isRefreshing: Boolean = false,
    val erroAtualizacao: String? = null,
    val ultimaAtualizacao: String? = null,
) {
    val precoEfetivo: Double
        get() = precoPorCategoria(categoria)

    fun precoPorCategoria(cat: CategoriaRefeicao): Double =
        if (cat == CategoriaRefeicao.BOLSISTA) 0.0
        else precosRemotos[cat] ?: (if (cat == categoria) precoRefeicaoOverride else null) ?: cat.precoRefeicao

    val refeicoesRestantes: Int
        get() = if (categoria == CategoriaRefeicao.BOLSISTA) {
            0
        } else {
            SaldoAvisoPolicy.refeicoesRestantes(
                saldo = saldo,
                categoria = categoria,
                precoOverride = precoEfetivo,
            ).coerceAtLeast(0)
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
    val bannerAviso: String? = null,
    val atualizacaoDisponivel: ReleaseUpdate? = null,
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

internal fun CartaoPillState.labelTexto(): String = when (this) {
    CartaoPillState.Desconectado -> "Entrar RA"
    CartaoPillState.Bolsista -> "Bolsista · Isento"
    is CartaoPillState.Saldo -> if (oculto) {
        "R$ ••••"
    } else {
        "${formatarSaldo(saldo)} · $refeicoesRestantes ref"
    }
}
