package br.unicamp.bandeco.data.remote

import br.unicamp.bandeco.data.remote.dto.CardapioResponseDto
import br.unicamp.bandeco.data.remote.dto.InfoCardapioResponseDto
import retrofit2.http.GET
import retrofit2.http.POST

/** API pública do cardápio (host `mobile.unicamp.br`). */
interface CardapioApi {

    @POST("prefeitura/cardapio.php")
    suspend fun cardapio(): CardapioResponseDto

    @GET("prefeitura/info_cardapio.php")
    suspend fun infoCardapio(): InfoCardapioResponseDto
}
