package br.unicamp.bandeco.core.util

import java.util.Locale

/** Formata um valor monetário em reais (pt-BR), ex.: "R$ 12,00". */
fun formatarSaldo(valor: Double): String =
    String.format(Locale.forLanguageTag("pt-BR"), "R$ %.2f", valor)

/** Frase da contagem de refeições que o saldo ainda paga, ex.: "Dá para 2 refeições". */
fun rotuloRefeicoes(refeicoes: Int): String = when {
    refeicoes <= 0 -> "Não dá para nenhuma refeição"
    refeicoes == 1 -> "Dá para 1 refeição"
    else -> "Dá para $refeicoes refeições"
}
