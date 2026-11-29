package br.unicamp.bandeco.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * Resposta de `Mobile/ConsultaSaldo`. Todos os erros chegam com HTTP 200:
 * - erro de negócio → `{ "erro": "..." }`
 * - sucesso → `{ "cartao": [ ... ] }`
 */
@Serializable
data class SaldoResponseDto(
    val erro: String? = null,
    val cartao: List<CartaoDto>? = null,
)

@Serializable
data class CartaoDto(
    val matricula: String? = null,
    val saldo: Double? = null,
    val status: String? = null,
    val categoria: String? = null,
    val curso: String? = null,
)
