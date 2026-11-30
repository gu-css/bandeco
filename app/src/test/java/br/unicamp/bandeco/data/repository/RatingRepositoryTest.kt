package br.unicamp.bandeco.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import br.unicamp.bandeco.core.datastore.ConfiguracoesRepository
import br.unicamp.bandeco.data.remote.BandecoBackendApi
import br.unicamp.bandeco.data.remote.dto.CurvaFilaResponseDto
import br.unicamp.bandeco.data.remote.dto.MediaResponseDto
import br.unicamp.bandeco.data.remote.dto.RemoteConfigDto
import br.unicamp.bandeco.data.remote.dto.VotoRequestDto
import br.unicamp.bandeco.di.NetworkModule
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response

class RatingRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun criarRepo(api: BandecoBackendApi, scope: TestScope): Pair<RatingRepository, ConfiguracoesRepository> {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { tmpFolder.newFile("rating_test_${System.nanoTime()}.preferences_pb") },
        )
        val prefs = ConfiguracoesRepository(dataStore)
        return RatingRepository(api = api, prefs = prefs, json = NetworkModule.provideJson()) to prefs
    }

    @Test
    fun `votarLocal, trocar voto e desfazerLocal atualizam percentual e fila pendente sem dupla contagem`() = runTest {
        val fakeApi = FakeBackendApi()
        val (repo, prefs) = criarRepo(fakeApi, this)
        val mealId = "2026-11-30|ALMOCO"

        // Primeiro voto positivo: 0 -> 1 voto, 100%
        val v1 = repo.votarLocal(mealId, gostou = true)
        assertEquals(1, v1.votos)
        assertEquals(100, v1.pctGostou)
        assertEquals(true, v1.meuVoto)

        // Troca de voto (true -> false): continua 1 voto, 0%
        val v2 = repo.votarLocal(mealId, gostou = false)
        assertEquals(1, v2.votos)
        assertEquals(0, v2.pctGostou)
        assertEquals(false, v2.meuVoto)

        // Repetir mesmo voto não altera contagem
        val v3 = repo.votarLocal(mealId, gostou = false)
        assertEquals(1, v3.votos)
        assertEquals(0, v3.pctGostou)

        // Desfazer volta a 0 votos e marca DELETE pendente
        val v4 = repo.desfazerLocal(mealId)
        assertEquals(0, v4.votos)
        assertEquals(0, v4.pctGostou)
        assertNull(v4.meuVoto)

        val pendentes = prefs.votosPendentes()
        assertEquals(1, pendentes.size)
        assertEquals(mealId, pendentes.first().mealId)
        assertNull(pendentes.first().gostou)
    }

    @Test
    fun `enviarVotoRemoto e sincronizarPendentes reenviam acoes offline e limpam fila`() = runTest {
        val fakeApi = FakeBackendApi(falharRede = true)
        val (repo, prefs) = criarRepo(fakeApi, this)

        repo.votarLocal("2026-11-30|ALMOCO", gostou = true)
        repo.votarLocal("2026-11-30|JANTAR", gostou = true)
        repo.desfazerLocal("2026-11-30|JANTAR")

        val falha = repo.enviarVotoRemoto("2026-11-30|ALMOCO", gostou = true)
        assertTrue(falha.isFailure)
        assertEquals(2, prefs.votosPendentes().size)

        // Rede volta
        fakeApi.falharRede = false
        val sincronizados = repo.sincronizarPendentes()
        assertEquals(2, sincronizados)
        assertTrue(prefs.votosPendentes().isEmpty())
        assertEquals(1, fakeApi.putsEnviados.size)
        assertEquals(1, fakeApi.deletesEnviados.size)
    }

    @Test
    fun `enviarVotoRemoto falha em HTTP 500 mantendo pendencia e media usa cache com pendencia`() = runTest {
        val fakeApi = FakeBackendApi(httpErro = true)
        val (repo, prefs) = criarRepo(fakeApi, this)
        val mealId = "2026-11-30|ALMOCO"

        // Popula cache remoto antes da falha
        fakeApi.falharRede = false
        fakeApi.httpErro = false
        val inicial = repo.media(mealId)
        assertEquals(80, inicial?.pctGostou)

        // Falha HTTP 500 ao votar preserva pendencia e fallback em cache combina voto pendente
        fakeApi.httpErro = true
        fakeApi.falharRede = true
        repo.votarLocal(mealId, gostou = true)
        val res = repo.enviarVotoRemoto(mealId, gostou = true)
        assertTrue(res.isFailure)
        assertEquals(1, prefs.votosPendentes().size)

        val fallback = repo.media(mealId)
        assertEquals(11, fallback?.votos)
        assertEquals(true, fallback?.meuVoto)
    }

    @Test
    fun `enviarVotoRemoto atrasado nao limpa desfazerLocal concorrente`() = runTest {
        val liberarPut = CompletableDeferred<Unit>()
        val putIniciado = CompletableDeferred<Unit>()
        val fakeApi = FakeBackendApi(
            aoEnviarPut = {
                putIniciado.complete(Unit)
                liberarPut.await()
            },
        )
        val (repo, prefs) = criarRepo(fakeApi, this)
        val mealId = "2026-11-30|ALMOCO"

        repo.votarLocal(mealId, gostou = true)
        val envioJob = launch { repo.enviarVotoRemoto(mealId, gostou = true) }
        putIniciado.await()

        // Usuário desfaz enquanto o PUT antigo ainda está em voo
        repo.desfazerLocal(mealId)
        liberarPut.complete(Unit)
        envioJob.join()

        assertNull(prefs.meuVoto(mealId))
        val pendentes = prefs.votosPendentes()
        assertEquals(1, pendentes.size)
        assertNull(pendentes.first().gostou)
    }

    private class FakeBackendApi(
        var falharRede: Boolean = false,
        var httpErro: Boolean = false,
        private val aoEnviarPut: (suspend () -> Unit)? = null,
    ) : BandecoBackendApi {
        val putsEnviados = mutableListOf<VotoRequestDto>()
        val deletesEnviados = mutableListOf<String>()

        override suspend fun media(mealId: String): MediaResponseDto {
            if (falharRede) throw IOException("offline")
            return MediaResponseDto(mealId = mealId, pctGostou = 80, votos = 10)
        }

        override suspend fun enviarVoto(body: VotoRequestDto): Response<ResponseBody> {
            aoEnviarPut?.invoke()
            if (httpErro) {
                return Response.error(500, "erro".toResponseBody("text/plain".toMediaType()))
            }
            if (falharRede) throw IOException("offline")
            putsEnviados += body
            val jsonBody = """{"mealId":"${body.mealId}","pctGostou":100,"votos":1}"""
                .toResponseBody("application/json".toMediaType())
            return Response.success(jsonBody)
        }

        override suspend fun removerVoto(mealId: String, installId: String): Response<ResponseBody> {
            if (falharRede) throw IOException("offline")
            deletesEnviados += mealId
            val jsonBody = """{"mealId":"$mealId","pctGostou":0,"votos":0}"""
                .toResponseBody("application/json".toMediaType())
            return Response.success(jsonBody)
        }

        override suspend fun curvaFila(restaurante: String, diaSemana: Int): CurvaFilaResponseDto =
            CurvaFilaResponseDto(restaurante = restaurante, diaSemana = diaSemana)

        override suspend fun config(): RemoteConfigDto = RemoteConfigDto()
    }
}
