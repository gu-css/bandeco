package br.unicamp.bandeco.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Resposta de `cameras/{id}.json`. Todos os campos são anuláveis por tolerância. */
@Serializable
data class CameraDto(
    @SerialName("number_of_people") val numeroDePessoas: String? = null,
    @SerialName("last_update") val atualizadoEm: String? = null,
    @SerialName("image_jpg_b64") val imagemBase64: String? = null,
)
