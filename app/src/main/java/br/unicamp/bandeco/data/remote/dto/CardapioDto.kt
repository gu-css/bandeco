package br.unicamp.bandeco.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CardapioResponseDto(
    @SerialName("CARDAPIO") val cardapio: List<RefeicaoDto> = emptyList(),
)

@Serializable
data class RefeicaoDto(
    @SerialName("DATA") val data: String? = null,
    @SerialName("TIPO") val tipo: String? = null,
    @SerialName("ACOMPANHAMENTO") val acompanhamento: String? = null,
    @SerialName("PRATO_PRINCIPAL") val pratoPrincipal: String? = null,
    @SerialName("GUARNICAO") val guarnicao: String? = null,
    @SerialName("SALADA") val salada: String? = null,
    @SerialName("SOBREMESA") val sobremesa: String? = null,
    @SerialName("BEBIDA") val bebida: String? = null,
    @SerialName("OBS") val obs: String? = null,
)

@Serializable
data class InfoCardapioResponseDto(
    @SerialName("CARDAPIO_INFORMACAO") val informacao: String? = null,
)
