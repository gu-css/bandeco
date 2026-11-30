package br.unicamp.bandeco.domain.rating

import br.unicamp.bandeco.core.util.FORMATO_HORA
import br.unicamp.bandeco.core.util.ZONA_UNICAMP
import br.unicamp.bandeco.domain.model.DiaCardapio
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.horariosDoPeriodo
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Janela aberta de votação de um período: [inicio, fim] em hora local. */
data class JanelaVoto(
    val periodo: PeriodoRefeicao,
    val inicio: LocalTime,
    val fim: LocalTime,
)

/**
 * Regras puras da janela aberta de avaliação (sem Android, testáveis na JVM).
 *
 * Qualquer pessoa (pagante, bolsista ou sem login) pode votar durante o horário de
 * funcionamento dos restaurantes abertos no período até 30 minutos após o último fechamento.
 */
object VotoJanela {

    private const val TOLERANCIA_POS_FECHAMENTO_MIN = 30L

    /** Antes das 15:00 refere-se ao almoço; a partir das 15:00 ao jantar. */
    fun periodoDaHora(hora: LocalTime): PeriodoRefeicao =
        if (hora < LocalTime.of(15, 0)) PeriodoRefeicao.ALMOCO else PeriodoRefeicao.JANTAR

    /**
     * Janela agregada do período no dia: da menor abertura até o maior fechamento + 30 min.
     * Sem refeição servida no período (ex.: jantar de domingo) retorna `null`.
     */
    fun janelaDoPeriodo(
        dia: DiaCardapio?,
        horariosPorRestaurante: Map<Restaurante, Map<PeriodoRefeicao, String>>,
        periodo: PeriodoRefeicao,
    ): JanelaVoto? {
        if (dia != null && dia.refeicoes.none { it.tipo.periodo == periodo && it.pratoPrincipal.isNotBlank() }) return null
        val faixas = horariosDoPeriodo(dia, horariosPorRestaurante, periodo)
            .map { it.second }
            .ifEmpty { listOf(fallback(periodo)) }
        val intervalos = faixas.mapNotNull(::parseFaixa)
        if (intervalos.isEmpty()) return null
        val inicio = intervalos.minOf { it.first }
        val fim = intervalos.maxOf { it.second }.plusMinutes(TOLERANCIA_POS_FECHAMENTO_MIN)
        if (!fim.isAfter(inicio)) return null
        return JanelaVoto(periodo = periodo, inicio = inicio, fim = fim)
    }

    fun dentroDaJanela(hora: LocalTime, janela: JanelaVoto?): Boolean {
        if (janela == null) return false
        return !hora.isBefore(janela.inicio) && !hora.isAfter(janela.fim)
    }

    /** Retorna a janela ativa para [agora], ou `null` fora do horário de votação. */
    fun janelaAtiva(
        agora: LocalTime,
        dia: DiaCardapio?,
        horariosPorRestaurante: Map<Restaurante, Map<PeriodoRefeicao, String>>,
    ): JanelaVoto? {
        val periodo = periodoDaHora(agora)
        val janela = janelaDoPeriodo(dia, horariosPorRestaurante, periodo)
        return janela?.takeIf { dentroDaJanela(agora, it) }
    }

    /** Verdadeiro quando a votação está aberta em [agora] (regra aberta para todos). */
    fun abertaAgora(
        agora: LocalTime,
        dia: DiaCardapio?,
        horariosPorRestaurante: Map<Restaurante, Map<PeriodoRefeicao, String>>,
    ): Boolean = janelaAtiva(agora, dia, horariosPorRestaurante) != null

    /** Identificador canônico da refeição: `YYYY-MM-DD|ALMOCO` ou `YYYY-MM-DD|JANTAR`. */
    fun mealId(data: LocalDate, periodo: PeriodoRefeicao): String =
        "$data|${periodo.name}"

    /** Instante (ms) do fechamento da janela de votação no dia. */
    fun fechaEmMs(data: LocalDate, janela: JanelaVoto, zoneId: ZoneId = ZONA_UNICAMP): Long =
        data.atTime(janela.fim).atZone(zoneId).toInstant().toEpochMilli()

    private fun parseFaixa(faixa: String): Pair<LocalTime, LocalTime>? {
        val partes = faixa.split("–", "-").map { it.trim() }
        if (partes.size != 2) return null
        val inicio = runCatching { LocalTime.parse(partes[0], FORMATO_HORA) }.getOrNull() ?: return null
        val fim = runCatching { LocalTime.parse(partes[1], FORMATO_HORA) }.getOrNull() ?: return null
        if (!fim.isAfter(inicio)) return null
        return inicio to fim
    }

    private fun fallback(periodo: PeriodoRefeicao): String = when (periodo) {
        PeriodoRefeicao.ALMOCO -> "10:30–14:00"
        PeriodoRefeicao.JANTAR -> "17:30–19:45"
    }
}
