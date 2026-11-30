package br.unicamp.bandeco.domain.menu

import br.unicamp.bandeco.core.util.FORMATO_HORA
import br.unicamp.bandeco.core.util.ZONA_UNICAMP
import br.unicamp.bandeco.domain.model.DiaCardapio
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.horariosDoPeriodo
import java.time.LocalDate
import java.time.LocalTime

/** A refeição em foco no momento: a atual (aberta) ou a próxima (hoje/amanhã). */
data class FocoRefeicao(
    val data: LocalDate,
    val periodo: PeriodoRefeicao,
    val prato: String?,
    val pratoVegano: String? = null,
    val aberto: Boolean,
    val abreEm: LocalTime? = null,
    val fechaEm: LocalTime? = null,
    val amanha: Boolean = false,
    val tradicional: Refeicao? = null,
    val vegano: Refeicao? = null,
)

private val HORARIOS_PADRAO: Map<Restaurante, Map<PeriodoRefeicao, String>> = mapOf(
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

/** Calcula a refeição em foco (aberta agora, próxima de hoje ou de amanhã). */
fun focarRefeicao(
    dias: List<DiaCardapio>,
    horariosPorRestaurante: Map<Restaurante, Map<PeriodoRefeicao, String>>,
    dataAtual: LocalDate = LocalDate.now(ZONA_UNICAMP),
    horaAtual: LocalTime = LocalTime.now(ZONA_UNICAMP),
): FocoRefeicao? {
    if (dias.isEmpty()) return null
    val horariosEfetivos = horariosPorRestaurante.ifEmpty { HORARIOS_PADRAO }
    val hoje = dias.firstOrNull { it.data == dataAtual }
    val periodos = listOf(PeriodoRefeicao.ALMOCO, PeriodoRefeicao.JANTAR)

    if (hoje != null) {
        // Aberto agora (hoje)
        for (periodo in periodos) {
            if (!temRefeicao(hoje, periodo)) continue
            val faixas = faixasDoPeriodo(hoje, horariosEfetivos, periodo)
            val abertas = faixas.filter { (inicio, fim) -> !horaAtual.isBefore(inicio) && horaAtual.isBefore(fim) }
            if (abertas.isNotEmpty()) {
                return foco(
                    dia = hoje,
                    periodo = periodo,
                    aberto = true,
                    abreEm = faixas.minOfOrNull { it.first },
                    fechaEm = faixas.maxOfOrNull { it.second },
                )
            }
        }

        // Próxima refeição ainda hoje
        for (periodo in periodos) {
            if (!temRefeicao(hoje, periodo)) continue
            val faixas = faixasDoPeriodo(hoje, horariosEfetivos, periodo)
            val proxima = faixas.filter { it.first.isAfter(horaAtual) }.minByOrNull { it.first }
            if (proxima != null) {
                return foco(
                    dia = hoje,
                    periodo = periodo,
                    aberto = false,
                    abreEm = proxima.first,
                    fechaEm = faixas.maxOfOrNull { it.second },
                )
            }
        }
    }

    // Próxima refeição: amanhã
    val amanha = dias.firstOrNull { it.data == dataAtual.plusDays(1) }
    if (amanha != null) {
        for (periodo in periodos) {
            if (!temRefeicao(amanha, periodo)) continue
            val faixas = faixasDoPeriodo(amanha, horariosEfetivos, periodo)
            val abertura = faixas.minOfOrNull { it.first }
            if (abertura != null) {
                return foco(
                    dia = amanha,
                    periodo = periodo,
                    aberto = false,
                    abreEm = abertura,
                    fechaEm = faixas.maxOfOrNull { it.second },
                    amanha = true,
                )
            }
        }
    }

    return FocoRefeicao(data = dataAtual, periodo = PeriodoRefeicao.ALMOCO, prato = null, aberto = false)
}

private fun faixasDoPeriodo(
    dia: DiaCardapio,
    horariosPorRestaurante: Map<Restaurante, Map<PeriodoRefeicao, String>>,
    periodo: PeriodoRefeicao,
): List<Pair<LocalTime, LocalTime>> {
    val doDia = horariosDoPeriodo(dia, horariosPorRestaurante, periodo)
        .ifEmpty { horariosDoPeriodo(dia, HORARIOS_PADRAO, periodo) }
    return doDia.mapNotNull { (_, faixa) -> parseFaixa(faixa) }
}

private fun foco(
    dia: DiaCardapio,
    periodo: PeriodoRefeicao,
    aberto: Boolean,
    abreEm: LocalTime? = null,
    fechaEm: LocalTime? = null,
    amanha: Boolean = false,
): FocoRefeicao {
    val tradicional = refeicaoDe(dia, periodo, vegano = false)
    val vegano = refeicaoDe(dia, periodo, vegano = true)
    return FocoRefeicao(
        data = dia.data,
        periodo = periodo,
        prato = tradicional?.pratoPrincipal,
        pratoVegano = vegano?.pratoPrincipal,
        aberto = aberto,
        abreEm = abreEm,
        fechaEm = fechaEm,
        amanha = amanha,
        tradicional = tradicional,
        vegano = vegano,
    )
}

private fun refeicaoDe(dia: DiaCardapio, periodo: PeriodoRefeicao, vegano: Boolean): Refeicao? =
    dia.refeicoes.firstOrNull { it.tipo.periodo == periodo && it.tipo.vegano == vegano }

private fun temRefeicao(dia: DiaCardapio, periodo: PeriodoRefeicao): Boolean =
    dia.refeicoes.any { it.tipo.periodo == periodo && it.pratoPrincipal.isNotBlank() }

private fun parseFaixa(faixa: String): Pair<LocalTime, LocalTime>? {
    val partes = faixa.split("–", "-")
    if (partes.size != 2) return null
    val inicio = runCatching { LocalTime.parse(partes[0].trim(), FORMATO_HORA) }.getOrNull() ?: return null
    val fim = runCatching { LocalTime.parse(partes[1].trim(), FORMATO_HORA) }.getOrNull() ?: return null
    return inicio to fim
}
