package br.unicamp.bandeco.core.util

import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class NivelLotacao(val label: String, val siglaCurta: String) {
    VAZIO("Vazio", "Vazio"),
    TRANQUILO("Tranquilo", "Tranq."),
    MODERADO("Moderado", "Mod."),
    CHEIO("Cheio", "Cheio"),
    LOTADO("Lotado", "Lotado"),
    FECHADO("Fechado", "Fech."),
    INDISPONIVEL("Indisponível", "--"),
}

private val FORMATO_LAST_UPDATE_DOIS_PONTOS: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")

private val FORMATO_LAST_UPDATE_ISO: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

/** Classifica a contagem de pessoas da câmera nos 5 níveis de lotação. */
fun classificarLotacao(numeroDePessoas: Int?): NivelLotacao? = when {
    numeroDePessoas == null -> null
    numeroDePessoas <= 0 -> NivelLotacao.VAZIO
    numeroDePessoas <= 8 -> NivelLotacao.TRANQUILO
    numeroDePessoas <= 18 -> NivelLotacao.MODERADO
    numeroDePessoas <= 35 -> NivelLotacao.CHEIO
    else -> NivelLotacao.LOTADO
}

/** Rótulo completo do nível de lotação ("Vazio", "Tranquilo", "Moderado", "Cheio", "Lotado", ou "—"). */
fun nivelLotacao(numeroDePessoas: Int?): String =
    classificarLotacao(numeroDePessoas)?.label ?: "—"

/** Sigla curta para a faixa da Home ("Vazio", "Tranq.", "Mod.", "Cheio", "Lotado", ou "—"). */
fun siglaLotacao(numeroDePessoas: Int?): String =
    classificarLotacao(numeroDePessoas)?.siglaCurta ?: "—"

/** Faz o parse do campo `last_update` (`YYYY:MM:DD HH:MM:SS`) em hora local. */
fun parseLastUpdate(lastUpdate: String?): LocalDateTime? {
    val limpo = lastUpdate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return runCatching { LocalDateTime.parse(limpo, FORMATO_LAST_UPDATE_DOIS_PONTOS) }.getOrNull()
        ?: runCatching { LocalDateTime.parse(limpo, FORMATO_LAST_UPDATE_ISO) }.getOrNull()
}

/**
 * Verdadeiro quando o timestamp `last_update` da câmera está defasado em mais de
 * [limiteMinutos] (padrão: 15 min) em relação a [agora].
 */
fun imagemCongelada(
    lastUpdate: String?,
    agora: LocalDateTime = LocalDateTime.now(ZONA_UNICAMP),
    limiteMinutos: Long = 15L,
): Boolean {
    val atualizado = parseLastUpdate(lastUpdate) ?: return false
    return Duration.between(atualizado, agora) > Duration.ofMinutes(limiteMinutos)
}

/**
 * Retorna `"Imagem parada às HH:MM"` quando o frame está congelado (> 15 min),
 * ou `null` quando o feed está atualizado ou sem timestamp legível.
 */
fun avisoImagemParada(
    lastUpdate: String?,
    agora: LocalDateTime = LocalDateTime.now(ZONA_UNICAMP),
    limiteMinutos: Long = 15L,
): String? {
    val atualizado = parseLastUpdate(lastUpdate) ?: return null
    if (Duration.between(atualizado, agora) <= Duration.ofMinutes(limiteMinutos)) return null
    return "Imagem parada às ${atualizado.toLocalTime().format(FORMATO_HORA)}"
}
