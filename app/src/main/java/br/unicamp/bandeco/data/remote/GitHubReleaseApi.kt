package br.unicamp.bandeco.data.remote

import br.unicamp.bandeco.data.remote.dto.GitHubReleaseDto
import retrofit2.http.GET
import retrofit2.http.Path

/** API pública de releases do GitHub (`https://api.github.com/`). */
interface GitHubReleaseApi {

    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun latestRelease(
        @Path("owner") owner: String = DEFAULT_OWNER,
        @Path("repo") repo: String = DEFAULT_REPO,
    ): GitHubReleaseDto

    companion object {
        const val DEFAULT_OWNER = "gu-css"
        const val DEFAULT_REPO = "bandeco"
    }
}
