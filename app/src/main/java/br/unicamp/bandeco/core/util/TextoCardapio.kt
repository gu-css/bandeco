package br.unicamp.bandeco.core.util

import br.unicamp.bandeco.domain.menu.CardapioParser
import java.text.Normalizer

/**
 * Formata textos do cardápio, que chegam em CAIXA ALTA da API, para caixa de frase
 * ("STROGONOFF DE FRANGO" → "Strogonoff de frango").
 *
 * - Cada linha começa com maiúscula; o resto fica minúsculo.
 * - Acrônimos conhecidos (RU, RA, RS, PTS...) e códigos alfanuméricos são preservados.
 * - Variantes separadas por `|` são quebradas em linhas distintas.
 */
object TextoCardapio {

    private val ACRONIMOS = setOf("PTS", "RU", "RA", "RS", "UNICAMP", "DAC", "CPF", "RG", "CNPJ")

    private val LINHAS_DE_AVISO_IGNORADAS = listOf(
        Regex("servidas?\\s+nos?\\s+", RegexOption.IGNORE_CASE),
        Regex("\\bcopos?\\b", RegexOption.IGNORE_CASE),
    )

    fun paraCaixaNormal(texto: String?): String {
        if (texto.isNullOrBlank()) return texto.orEmpty()
        return texto
            .replace(Regex("\\s*\\|\\s*"), "\n")
            .lines()
            .joinToString("\n") { normalizarLinha(it) }
    }

    /**
     * Como [paraCaixaNormal], mas marca múltiplas variantes vindas de `|` com bala
     * ("A | B" → "• A\n• B"); opção única volta sem marcador.
     */
    fun paraMarcadores(texto: String?): String {
        val linhas = paraCaixaNormal(texto).lines().filter { it.isNotBlank() }
        if (linhas.size <= 1) return linhas.firstOrNull().orEmpty()
        return linhas.joinToString("\n") { "• $it" }
    }

    /** Separa variantes por `|` já normalizadas em caixa de frase (útil para listas na UI). */
    fun variantes(texto: String?): List<String> =
        paraCaixaNormal(texto).lines().map { it.trim() }.filter { it.isNotEmpty() }

    /** Remove linhas de aviso que não são alergênicos (local das refeições, copo e horários). */
    fun limparAviso(obs: String?): String {
        if (obs.isNullOrBlank()) return obs.orEmpty()
        return obs.lines()
            .filterNot { linha ->
                LINHAS_DE_AVISO_IGNORADAS.any { it.containsMatchIn(linha) } || ehHorario(linha)
            }
            .joinToString("\n")
            .trim()
    }

    private fun ehHorario(linha: String): Boolean {
        val semAcentos = CardapioParser.normalizar(linha)
        return Regex("(desjejum|almoco|jantar)\\s*:\\s*[0-9]").containsMatchIn(semAcentos)
    }

    private fun normalizarLinha(linha: String): String {
        if (linha.isBlank()) return linha
        var primeiraLetra = true
        return linha.trim().split(Regex("\\s+")).joinToString(" ") { palavra ->
            val normalizada = normalizarPalavra(palavra)
            if (primeiraLetra && normalizada.any { it.isLetter() }) {
                primeiraLetra = false
                normalizada.replaceFirstChar { it.titlecase() }
            } else {
                normalizada
            }
        }
    }

    private fun normalizarPalavra(palavra: String): String {
        val prefixo = palavra.takeWhile { !it.isLetterOrDigit() }
        val sufixo = palavra.takeLastWhile { !it.isLetterOrDigit() }
        if (prefixo.length + sufixo.length >= palavra.length) return palavra
        val nucleo = palavra.substring(prefixo.length, palavra.length - sufixo.length)

        val semAcento = Normalizer.normalize(nucleo, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

        val formatado = when {
            semAcento.uppercase() in ACRONIMOS -> nucleo.uppercase()
            Regex("^[A-Za-z]+[0-9]+$").matches(nucleo) -> nucleo.uppercase()
            else -> nucleo.lowercase()
        }
        return prefixo + formatado + sufixo
    }
}
