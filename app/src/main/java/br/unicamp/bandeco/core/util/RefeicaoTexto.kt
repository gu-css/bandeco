package br.unicamp.bandeco.core.util

import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.Refeicao
import java.text.Normalizer

/**
 * Monta e compara textos de uma refeição (tradicional + vegano combinados),
 * ignorando diferenças triviais ("branco" vs "integral", caixa e acentos) e respeitando [ConteudoExibicao].
 */
object RefeicaoTexto {

    private val DIACRITICS_REGEX = Regex("\\p{Mn}+")

    fun normalizarItem(valor: String): String =
        Normalizer.normalize(valor.trim(), Normalizer.Form.NFD)
            .replace(DIACRITICS_REGEX, "")
            .lowercase()
            .split(Regex("\\s+"))
            .filterNot { it == "integral" || it == "branco" }
            .joinToString(" ")

    fun itensIguais(a: String?, b: String?): Boolean {
        if (a == null || b == null) return true
        return normalizarItem(a) == normalizarItem(b)
    }

    /** Verdadeiro quando ambos os pratos estão preenchidos e são semanticamente iguais. */
    fun mesmosPratos(a: String?, b: String?): Boolean {
        val av = a?.takeIf { it.isNotBlank() } ?: return false
        val bv = b?.takeIf { it.isNotBlank() } ?: return false
        return normalizarItem(av) == normalizarItem(bv)
    }

    /** Categoria da refeição com os valores tradicional/vegano já filtrados pelo conteúdo. */
    data class ParRefeicao(
        val rotulo: String,
        /** True para substantivos femininos (Guarnição, Salada, Sobremesa, Bebida). */
        val feminino: Boolean = false,
        val tradicional: String?,
        val vegano: String?,
    )

    fun pares(
        tradicional: Refeicao?,
        vegano: Refeicao?,
        conteudoExibicao: ConteudoExibicao,
        incluirPrato: Boolean = true,
    ): List<ParRefeicao> {
        val trad = tradicional.takeUnless { conteudoExibicao == ConteudoExibicao.VEGANO }
        val veg = vegano.takeUnless { conteudoExibicao == ConteudoExibicao.TRADICIONAL }
        return buildList {
            if (incluirPrato) add(ParRefeicao("Prato", tradicional = trad?.pratoPrincipal, vegano = veg?.pratoPrincipal))
            add(ParRefeicao("Acompanhamento", tradicional = trad?.acompanhamento, vegano = veg?.acompanhamento))
            add(ParRefeicao("Guarnição", feminino = true, tradicional = trad?.guarnicao, vegano = veg?.guarnicao))
            add(ParRefeicao("Salada", feminino = true, tradicional = trad?.salada, vegano = veg?.salada))
            add(ParRefeicao("Sobremesa", feminino = true, tradicional = trad?.sobremesa, vegano = veg?.sobremesa))
            add(ParRefeicao("Bebida", feminino = true, tradicional = trad?.bebida, vegano = veg?.bebida))
        }
    }

    /** Linhas de texto da refeição para compartilhamento e notificação, respeitando [conteudoExibicao]. */
    fun linhas(
        tradicional: Refeicao?,
        vegano: Refeicao?,
        conteudoExibicao: ConteudoExibicao,
        incluirPrato: Boolean = true,
    ): List<String> {
        val linhas = mutableListOf<String>()
        for (par in pares(tradicional, vegano, conteudoExibicao, incluirPrato)) {
            val a = par.tradicional?.takeIf { it.isNotBlank() }
            val b = par.vegano?.takeIf { it.isNotBlank() }
            if (a == null && b == null) continue
            val unico = if (par.rotulo == "Prato") "Prato principal" else par.rotulo
            val veganoRotulo = if (par.feminino) "${par.rotulo} vegana" else "${par.rotulo} vegano"
            if (itensIguais(a, b)) {
                linhas += "$unico: ${TextoCardapio.paraCaixaNormal(a ?: b!!)}"
            } else {
                a?.let { linhas += "${par.rotulo} tradicional: ${TextoCardapio.paraCaixaNormal(it)}" }
                b?.let { linhas += "$veganoRotulo: ${TextoCardapio.paraCaixaNormal(it)}" }
            }
        }
        return linhas
    }

    /** Resumo curto para notificação colapsada, respeitando [conteudoExibicao]. */
    fun resumoNotificacao(
        tradicional: Refeicao?,
        vegano: Refeicao?,
        conteudoExibicao: ConteudoExibicao,
    ): String? {
        val prato = pares(tradicional, vegano, conteudoExibicao).firstOrNull()
        val a = prato?.tradicional?.takeIf { it.isNotBlank() }
        val b = prato?.vegano?.takeIf { it.isNotBlank() }
        return when {
            a != null && b != null && !itensIguais(a, b) ->
                "${TextoCardapio.paraCaixaNormal(a)} · Vegano: ${TextoCardapio.paraCaixaNormal(b)}"
            a != null || b != null -> TextoCardapio.paraCaixaNormal((a ?: b)!!)
            else -> linhas(tradicional, vegano, conteudoExibicao).firstOrNull()
        }
    }

    /** Item secundário (guarnição, salada, sobremesa ou bebida). */
    sealed interface ItemAcompanhamento {
        data class Unico(val valor: String) : ItemAcompanhamento
        data class Distinto(val tradicional: String, val vegano: String) : ItemAcompanhamento
    }

    /**
     * Itens secundários (sem arroz/feijão) para Bento Grid e widget,
     * marcando quando tradicional e vegano diferem além de branco/integral.
     */
    fun itensAcompanhamento(
        tradicional: Refeicao?,
        vegano: Refeicao?,
        conteudoExibicao: ConteudoExibicao,
    ): List<ItemAcompanhamento> {
        val trad = tradicional.takeUnless { conteudoExibicao == ConteudoExibicao.VEGANO }
        val veg = vegano.takeUnless { conteudoExibicao == ConteudoExibicao.TRADICIONAL }

        val itens = listOf(
            trad?.guarnicao to veg?.guarnicao,
            trad?.salada to veg?.salada,
            trad?.sobremesa to veg?.sobremesa,
            trad?.bebida to veg?.bebida,
        )

        return itens.mapNotNull { (a, b) ->
            val av = a?.takeIf { it.isNotBlank() }
            val bv = b?.takeIf { it.isNotBlank() }
            when {
                av == null && bv == null -> null
                av != null && bv != null && !itensIguais(av, bv) ->
                    ItemAcompanhamento.Distinto(
                        TextoCardapio.paraCaixaNormal(av),
                        TextoCardapio.paraCaixaNormal(bv),
                    )
                else -> ItemAcompanhamento.Unico(TextoCardapio.paraCaixaNormal(av ?: bv!!))
            }
        }
    }
}
