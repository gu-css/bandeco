package br.unicamp.bandeco.ui.home

import android.content.Context
import android.content.Intent
import br.unicamp.bandeco.core.util.RefeicaoTexto
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.domain.model.Restaurante
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object ShareCardapioHelper {

    private val PT_BR = Locale.forLanguageTag("pt-BR")
    private val DATA_FORMATTER = DateTimeFormatter.ofPattern("EEE, dd/MM", PT_BR)

    fun formatarCardapioParaCompartilhar(
        data: LocalDate,
        periodo: PeriodoRefeicao,
        tradicional: Refeicao?,
        vegano: Refeicao?,
        conteudoExibicao: ConteudoExibicao = ConteudoExibicao.AMBOS,
        horarios: List<Pair<Restaurante, String>> = emptyList(),
    ): String {
        val dataStr = data.format(DATA_FORMATTER)
            .replaceFirstChar { it.uppercase(PT_BR) }
            .replace(".", "")

        val lines = mutableListOf<String>()
        lines += "Bandeco UNICAMP — ${periodo.label} ($dataStr)"

        if (horarios.isNotEmpty()) {
            val horariosResumo = horarios.joinToString(" · ") { (rest, h) -> "${rest.sigla} $h" }
            lines += "Horários: $horariosResumo"
        }

        val tradPrato = tradicional?.pratoPrincipal.orEmpty().trim()
        val vegPrato = vegano?.pratoPrincipal.orEmpty().trim()
        val showTrad = conteudoExibicao != ConteudoExibicao.VEGANO && tradPrato.isNotEmpty()
        val showVeg = conteudoExibicao != ConteudoExibicao.TRADICIONAL && vegPrato.isNotEmpty()

        if (!showTrad && !showVeg) {
            lines += ""
            lines += "Cardápio indisponível para este período."
            return lines.joinToString("\n")
        }

        lines += ""
        when {
            showTrad && showVeg && RefeicaoTexto.mesmosPratos(tradPrato, vegPrato) -> {
                lines += "Prato principal (Tradicional & Vegano): ${joinVariantes(tradPrato)}"
            }
            else -> {
                if (showTrad) {
                    lines += "Tradicional: ${joinVariantes(tradPrato)}"
                }
                if (showVeg) {
                    lines += "Vegano: ${joinVariantes(vegPrato)}"
                }
            }
        }

        val base = when (conteudoExibicao) {
            ConteudoExibicao.VEGANO -> vegano ?: tradicional
            else -> tradicional ?: vegano
        }

        if (base != null) {
            val acomp = joinVariantes(base.acompanhamento)
            if (acomp.isNotEmpty()) lines += "Acompanhamento: $acomp"

            val guarn = joinVariantes(base.guarnicao)
            if (guarn.isNotEmpty()) lines += "Guarnição: $guarn"

            val salada = joinVariantes(base.salada)
            if (salada.isNotEmpty()) lines += "Salada: $salada"

            val sobremesa = joinVariantes(base.sobremesa)
            val bebida = joinVariantes(base.bebida)
            val doceEBebida = listOf(sobremesa, bebida).filter { it.isNotEmpty() }.joinToString(" · ")
            if (doceEBebida.isNotEmpty()) lines += "Sobremesa & bebida: $doceEBebida"
        }

        lines += ""
        lines += "Enviado via bandeco."
        return lines.joinToString("\n")
    }

    fun abrirShareSheet(context: Context, texto: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        val chooser = Intent.createChooser(intent, "Compartilhar cardápio")
        context.startActivity(chooser)
    }

    private fun joinVariantes(raw: String): String =
        formatarVariantesPrato(raw).joinToString(" / ")
}
