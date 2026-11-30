package br.unicamp.bandeco.core.util

import java.util.Locale

/** Formata um valor monetário em reais (pt-BR), ex.: "R$ 12,00". */
fun formatarSaldo(valor: Double): String =
    String.format(Locale.forLanguageTag("pt-BR"), "R$ %.2f", valor)
