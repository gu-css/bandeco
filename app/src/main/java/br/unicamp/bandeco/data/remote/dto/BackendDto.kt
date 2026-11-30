package br.unicamp.bandeco.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class VotoRequestDto(
    val mealId: String,
    val installId: String,
    val gostou: Boolean,
)

@Serializable
data class MediaResponseDto(
    val mealId: String = "",
    val pctGostou: Int = 0,
    val votos: Int = 0,
)

@Serializable
data class SlotFilaDto(
    val horario: String = "",
    val mediaHistorica: Int = 0,
    val hojePessoas: Int? = null,
    val slotAtual: Boolean = false,
)

@Serializable
data class CurvaFilaResponseDto(
    val restaurante: String = "",
    val diaSemana: Int = 1,
    val slots: List<SlotFilaDto> = emptyList(),
    val picoDescricao: String = "11h50 às 12h35",
    val melhorHorarioDescricao: String = "após 12h50",
)

@Serializable
data class PrecoCategoriaDto(
    val refeicao: Double = 0.0,
    val cafe: Double = 0.0,
)

@Serializable
data class RemoteConfigDto(
    val bannerAviso: String? = null,
    val minSupportedVersion: String? = null,
    @SerialName("precos") val precos: Map<String, PrecoCategoriaDto> = emptyMap(),
)
