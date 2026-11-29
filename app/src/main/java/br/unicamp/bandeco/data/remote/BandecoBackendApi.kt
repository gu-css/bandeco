package br.unicamp.bandeco.data.remote

import br.unicamp.bandeco.data.remote.dto.CurvaFilaResponseDto
import br.unicamp.bandeco.data.remote.dto.MediaResponseDto
import br.unicamp.bandeco.data.remote.dto.RemoteConfigDto
import br.unicamp.bandeco.data.remote.dto.VotoRequestDto
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Query

/** Backend Cloudflare Worker + D1 para avaliações de refeição, curva de fila e config remota. */
interface BandecoBackendApi {

    @GET("media")
    suspend fun media(@Query("mealId") mealId: String): MediaResponseDto

    @PUT("voto")
    suspend fun enviarVoto(@Body body: VotoRequestDto): Response<ResponseBody>

    @DELETE("voto")
    suspend fun removerVoto(
        @Query("mealId") mealId: String,
        @Query("installId") installId: String,
    ): Response<ResponseBody>

    @GET("filas/curva")
    suspend fun curvaFila(
        @Query("restaurante") restaurante: String,
        @Query("diaSemana") diaSemana: Int,
    ): CurvaFilaResponseDto

    @GET("config")
    suspend fun config(): RemoteConfigDto
}
