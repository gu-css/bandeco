package br.unicamp.bandeco.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

enum class Restaurante(val sigla: String, val nomeCompleto: String) {
    RU("RU", "Restaurante Universitário"),
    RA("RA", "Restaurante Administrativo"),
    RS("RS", "Restaurante Saturnino"),
    ;

    companion object {
        fun fromSigla(sigla: String): Restaurante? =
            entries.firstOrNull { it.sigla.equals(sigla.trim(), ignoreCase = true) }
    }
}

enum class PeriodoRefeicao(val label: String, val passado: String) {
    ALMOCO("Almoço", "Almoçou"),
    JANTAR("Jantar", "Jantou"),
}

enum class TipoRefeicao(val periodo: PeriodoRefeicao, val vegano: Boolean) {
    ALMOCO(PeriodoRefeicao.ALMOCO, false),
    ALMOCO_VEGANO(PeriodoRefeicao.ALMOCO, true),
    JANTAR(PeriodoRefeicao.JANTAR, false),
    JANTAR_VEGANO(PeriodoRefeicao.JANTAR, true),
}

data class Refeicao(
    val data: LocalDate,
    val tipo: TipoRefeicao,
    val pratoPrincipal: String,
    val acompanhamento: String,
    val guarnicao: String,
    val salada: String,
    val sobremesa: String,
    val bebida: String,
    val obs: String,
)

data class DiaCardapio(
    val data: LocalDate,
    val refeicoes: List<Refeicao>,
    val restaurantesAbertos: Set<Restaurante> = Restaurante.entries.toSet(),
    val horariosDoObs: Map<PeriodoRefeicao, String> = emptyMap(),
)

enum class CategoriaRefeicao(
    val label: String,
    val precoRefeicao: Double,
    val precoCafe: Double,
) {
    ESTUDANTE("Estudante", 3.00, 2.00),
    BOLSISTA("Bolsista", 0.00, 0.00),
    SERVIDOR_ATE_4_SM("Servidor (faixa 1)", 10.00, 3.30),
    SERVIDOR_ACIMA_4_SM("Servidor", 16.25, 5.35),
    VISITANTE("Visitante", 21.00, 7.00),
}

enum class ConteudoExibicao(val label: String, val sublabel: String) {
    AMBOS("Ambos", "Trad. + Vegano"),
    TRADICIONAL("Tradicional", "Só padrão"),
    VEGANO("Vegano", "Só vegetal"),
}

enum class TemaApp(val label: String) {
    SISTEMA("Sistema"),
    CLARO("Claro"),
    ESCURO("Escuro"),
}

data class Cartao(
    val matricula: String,
    val saldo: Double,
    val status: String = "ATIVO",
    val categoria: String = "",
    val curso: String = "",
)

data class MediaVoto(
    val mealId: String,
    val pctGostou: Int,
    val votos: Int,
    val meuVoto: Boolean? = null,
)

data class SlotFila(
    val horario: String, // "10:30", "10:45", ...
    val mediaHistorica: Int,
    val hojePessoas: Int? = null,
    val slotAtual: Boolean = false,
)

data class CurvaFila(
    val restaurante: Restaurante,
    val diaSemana: Int, // 1..7
    val slots: List<SlotFila>,
    val picoDescricao: String = "11h50 às 12h35",
    val melhorHorarioDescricao: String = "após 12h50",
) {
    val comparacaoAgora: String
        get() {
            val atual = slots.firstOrNull { it.slotAtual && it.hojePessoas != null }
                ?: slots.lastOrNull { it.hojePessoas != null }
            val hoje = atual?.hojePessoas ?: return "Agora: Na média"
            if (atual.mediaHistorica <= 0) {
                return if (hoje == 0) "Agora: Na média" else "Agora: Acima da média"
            }
            val hist = atual.mediaHistorica
            return when {
                hoje < (hist * 0.85) -> "Agora: Abaixo da média"
                hoje > (hist * 1.15) -> "Agora: Acima da média"
                else -> "Agora: Na média"
            }
        }
}

data class ReleaseUpdate(
    val tagName: String,
    val versionName: String,
    val body: String,
    val apkDownloadUrl: String,
    val sizeBytes: Long = 0L,
    val htmlUrl: String = "https://github.com/gu-css/bandeco/releases",
)

fun horariosDoPeriodo(
    dia: DiaCardapio?,
    horariosPorRestaurante: Map<Restaurante, Map<PeriodoRefeicao, String>>,
    periodo: PeriodoRefeicao,
): List<Pair<Restaurante, String>> {
    val overrideObs = dia?.horariosDoObs?.get(periodo)
    if (dia?.data?.dayOfWeek == DayOfWeek.SUNDAY && periodo == PeriodoRefeicao.JANTAR && overrideObs == null) {
        return emptyList()
    }
    val abertos = dia?.restaurantesAbertos?.takeIf { it.isNotEmpty() } ?: Restaurante.entries.toSet()
    return Restaurante.entries.filter { it in abertos }.mapNotNull { rest ->
        val h = overrideObs ?: horariosPorRestaurante[rest]?.get(periodo) ?: return@mapNotNull null
        rest to h
    }
}
