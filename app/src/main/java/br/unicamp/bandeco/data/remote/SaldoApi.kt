package br.unicamp.bandeco.data.remote

import br.unicamp.bandeco.data.remote.dto.SaldoResponseDto
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

/**
 * API do cartão RA (host `sistcorp.unicamp.br`).
 * Deve ser criada a partir do Retrofit qualificado `@SistcorpRetrofit` (readTimeout 25s).
 */
interface SaldoApi {

    @FormUrlEncoded
    @POST("Mobile/ConsultaSaldo")
    suspend fun consultar(
        @Field("rauser") ra: String,
        @Field("rapassword3") hash: String,
    ): SaldoResponseDto
}
