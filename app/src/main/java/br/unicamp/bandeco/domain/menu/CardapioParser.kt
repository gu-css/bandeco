package br.unicamp.bandeco.domain.menu

import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.TipoRefeicao
import java.text.Normalizer
import java.util.Locale

/**
 * Parsing do domínio do cardápio, sem dependências de Android.
 *
 * Regras vindas dos dados reais da Prefeitura Unicamp:
 * - `TIPO` tem 4 valores, normalizados aqui.
 * - Quem serve no dia vem no `OBS`: "As refeições serão servidas no RA, RU e RS." ou "no RS.".
 * - Alergênicos não são interpretados; apenas removemos HTML legado para exibição segura.
 */
object CardapioParser {

    /** Minúsculas e sem acentos, para comparar textos da API de forma tolerante. */
    fun normalizar(texto: String): String =
        Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    fun parseTipo(bruto: String?): TipoRefeicao? = when (normalizar(bruto.orEmpty()).trim()) {
        "almoco" -> TipoRefeicao.ALMOCO
        "almoco vegano" -> TipoRefeicao.ALMOCO_VEGANO
        "jantar" -> TipoRefeicao.JANTAR
        "jantar vegano" -> TipoRefeicao.JANTAR_VEGANO
        else -> null
    }

    /** Extrai os restaurantes de "As refeições serão servidas no RA, RU e RS.". */
    fun parseRestaurantesAbertos(obs: String?): Set<Restaurante> {
        val texto = normalizar(obs.orEmpty())
        val match = Regex("servidas? nos? ([a-z, ]+?)\\s*\\.").find(texto) ?: return emptySet()
        return match.groupValues[1]
            .split(",")
            .flatMap { it.split(" e ") }
            .mapNotNull { Restaurante.fromSigla(it.trim()) }
            .toSet()
    }

    /** Horários do dia quando o `OBS` os traz: "ALMOÇO: 11h-14h. JANTAR: 17h30-19h.". */
    fun parseHorariosDoObs(obs: String?): Map<PeriodoRefeicao, String> {
        val texto = normalizar(obs.orEmpty())
        val resultado = mutableMapOf<PeriodoRefeicao, String>()
        Regex("(desjejum|almoco|jantar)\\s*:\\s*([0-9]{1,2}(?:h[0-9]{0,2})?)\\s*(?:as|-)\\s*([0-9]{1,2}(?:h[0-9]{0,2})?)")
            .findAll(texto)
            .forEach { m ->
                val periodo = when (m.groupValues[1]) {
                    "almoco" -> PeriodoRefeicao.ALMOCO
                    "jantar" -> PeriodoRefeicao.JANTAR
                    else -> null
                } ?: return@forEach
                val inicio = normalizarHora(m.groupValues[2]) ?: return@forEach
                val fim = normalizarHora(m.groupValues[3]) ?: return@forEach
                resultado[periodo] = "$inicio–$fim"
            }
        return resultado
    }

    /** "7h" -> "07:00"; "11h15" -> "11:15". Só a string inteira vale ("8h3" é null). */
    fun normalizarHora(bruto: String): String? {
        val m = Regex("^(\\d{1,2})(?:h(\\d{2})?)?$").matchEntire(bruto.trim()) ?: return null
        val hora = m.groupValues[1].toIntOrNull() ?: return null
        val minuto = m.groupValues[2].ifBlank { "00" }
        if (hora !in 0..23 || minuto.toIntOrNull() !in 0..59) return null
        return "%02d:%s".format(Locale.ROOT, hora, minuto)
    }

    /**
     * Horários genéricos por restaurante a partir de `info_cardapio.php`.
     * Best-effort: retorna o que conseguir extrair.
     */
    fun parseHorariosInfo(info: String?): Map<Restaurante, Map<PeriodoRefeicao, String>> {
        val texto = normalizar(info.orEmpty()).replace(Regex("<br\\s*/?>"), "\n")
        val resultado = mutableMapOf<Restaurante, Map<PeriodoRefeicao, String>>()
        val blocos = Regex(
            "horario de funcionamento do (ru|ra|rs)\\s*-\\s*(.*?)(?=horario de funcionamento do|$)",
            RegexOption.DOT_MATCHES_ALL,
        ).findAll(texto)
        for (bloco in blocos) {
            val restaurante = Restaurante.fromSigla(bloco.groupValues[1]) ?: continue
            val corpo = bloco.groupValues[2]
            val horarios = mutableMapOf<PeriodoRefeicao, String>()
            for ((chave, periodo) in listOf("almoco" to PeriodoRefeicao.ALMOCO, "jantar" to PeriodoRefeicao.JANTAR)) {
                val m = Regex("$chave\\s*:\\s*das\\s*([0-9]{1,2}h[0-9]{0,2})\\s*as\\s*([0-9]{1,2}h[0-9]{0,2})")
                    .find(corpo) ?: continue
                val inicio = normalizarHora(m.groupValues[1]) ?: continue
                val fim = normalizarHora(m.groupValues[2]) ?: continue
                horarios[periodo] = "$inicio–$fim"
            }
            if (horarios.isNotEmpty()) resultado[restaurante] = horarios
        }
        return resultado
    }

    /**
     * Horário do café da manhã por restaurante a partir de `info_cardapio.php`.
     * RU e RS têm café; o RA não, então não aparece no mapa.
     */
    fun parseHorariosCafe(info: String?): Map<Restaurante, String> {
        val texto = normalizar(info.orEmpty()).replace(Regex("<br\\s*/?>"), "\n")
        val resultado = mutableMapOf<Restaurante, String>()
        val blocos = Regex(
            "horario de funcionamento do (ru|ra|rs)\\s*-\\s*(.*?)(?=horario de funcionamento do|$)",
            RegexOption.DOT_MATCHES_ALL,
        ).findAll(texto)
        for (bloco in blocos) {
            val restaurante = Restaurante.fromSigla(bloco.groupValues[1]) ?: continue
            val corpo = bloco.groupValues[2]
            val m = Regex(
                "cafe da manha\\s*:\\s*das\\s*([0-9]{1,2}h[0-9]{0,2})\\s*as\\s*([0-9]{1,2}h[0-9]{0,2})",
            ).find(corpo) ?: continue
            val inicio = normalizarHora(m.groupValues[1]) ?: continue
            val fim = normalizarHora(m.groupValues[2]) ?: continue
            resultado[restaurante] = "$inicio–$fim"
        }
        return resultado
    }

    /**
     * Texto do cardápio do café da manhã, de `info_cardapio.php`.
     * Procura a linha que começa com "cardápio café da manhã:" no texto sanitizado.
     */
    fun parseMenuCafe(info: String?): String? {
        val texto = sanitizarComunicado(info) ?: return null
        val linha = texto.lines().firstOrNull {
            normalizar(it).trimStart().startsWith("cardapio cafe da manha")
        } ?: return null
        return linha.substringAfter(':', "")
            .trim()
            .trimEnd('.')
            .trim()
            .ifBlank { null }
    }

    /** Remove tags HTML legadas (`<FONT COLOR="RED">`) e normaliza quebras de linha. */
    fun sanitizarObs(bruto: String?): String {
        if (bruto.isNullOrBlank()) return ""
        return bruto
            .replace(Regex("<[^>]+>"), "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .trim()
    }

    /** Texto de `info_cardapio.php`: `<br>` vira quebra de linha e as tags somem. */
    fun sanitizarComunicado(bruto: String?): String? {
        if (bruto.isNullOrBlank()) return null
        return bruto
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("[ \t]+\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }
}
