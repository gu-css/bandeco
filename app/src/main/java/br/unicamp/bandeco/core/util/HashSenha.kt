package br.unicamp.bandeco.core.util

import java.security.MessageDigest
import java.util.Base64

/**
 * Normaliza o RA para o formato aceito pela `ConsultaSaldo`.
 *
 * Se (após remover espaços, inclusive internos) o valor for puramente numérico
 * e tiver menos de 6 dígitos, completa com zeros à esquerda até 6. Qualquer outro
 * formato (com letras, ou 6+ dígitos) é devolvido sem zeros extras.
 */
fun formatRa(ra: String): String {
    val limpo = ra.trim().filterNot { it.isWhitespace() }
    return if (limpo.isNotEmpty() && limpo.length < 6 && limpo.all { it.isDigit() }) {
        limpo.padStart(6, '0')
    } else {
        limpo
    }
}

/**
 * Deriva a credencial `rapassword3` esperada pela `ConsultaSaldo`:
 * `Base64(SHA-512(senha em UTF-8))`, sem quebras de linha.
 */
fun hashSenha(senha: String): String {
    val digest = MessageDigest.getInstance("SHA-512").digest(senha.toByteArray(Charsets.UTF_8))
    return Base64.getEncoder().encodeToString(digest)
}
