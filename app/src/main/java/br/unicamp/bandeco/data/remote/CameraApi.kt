package br.unicamp.bandeco.data.remote

import br.unicamp.bandeco.data.remote.dto.CameraDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** API pública das câmeras de fila (host `webservices.prefeitura.unicamp.br`). */
interface CameraApi {

    /**
     * @param arquivo nome do arquivo com extensão (ex.: `cam_ru_a2.json`).
     * @param cacheBuster `System.currentTimeMillis()` para furar cache de proxy/nginx.
     */
    @GET("cameras/{arquivo}")
    suspend fun camera(
        @Path("arquivo") arquivo: String,
        @Query("data") cacheBuster: Long,
    ): CameraDto
}
