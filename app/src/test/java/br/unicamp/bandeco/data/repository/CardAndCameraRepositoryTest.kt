package br.unicamp.bandeco.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import br.unicamp.bandeco.core.datastore.ConfiguracoesRepository
import br.unicamp.bandeco.data.remote.BandecoBackendApi
import br.unicamp.bandeco.data.remote.CameraApi
import br.unicamp.bandeco.data.remote.SaldoApi
import br.unicamp.bandeco.data.remote.dto.CameraDto
import br.unicamp.bandeco.data.remote.dto.CartaoDto
import br.unicamp.bandeco.data.remote.dto.CurvaFilaResponseDto
import br.unicamp.bandeco.data.remote.dto.MediaResponseDto
import br.unicamp.bandeco.data.remote.dto.RemoteConfigDto
import br.unicamp.bandeco.data.remote.dto.SaldoResponseDto
import br.unicamp.bandeco.data.remote.dto.SlotFilaDto
import br.unicamp.bandeco.data.remote.dto.VotoRequestDto
import br.unicamp.bandeco.domain.model.Restaurante
import java.io.IOException
import java.util.Base64
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response

class CardAndCameraRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private fun criarPrefs(scope: TestScope): ConfiguracoesRepository {
        val ds = PreferenceDataStoreFactory.create(
            scope = scope.backgroundScope,
            produceFile = { tmpFolder.newFile("card_cam_${System.nanoTime()}.preferences_pb") },
        )
        return ConfiguracoesRepository(ds)
    }

    @Test
    fun `CardRepository faz padding de RA, persiste saldo em sucesso e limpa ao sair`() = runTest {
        var credSaved: Pair<String, String>? = null
        val prefs = criarPrefs(this)
        val fakeApi = object : SaldoApi {
            override suspend fun consultar(ra: String, hash: String): SaldoResponseDto {
                assertEquals("098765", ra)
                return SaldoResponseDto(
                    cartao = listOf(CartaoDto(matricula = ra, saldo = 15.0, status = "ATIVO")),
                )
            }
        }
        val repo = CardRepository(
            api = fakeApi,
            prefs = prefs,
            temCredencialStore = { credSaved != null },
            lerCredencialStore = { credSaved },
            salvarCredencialStore = { r, h -> credSaved = r to h },
            limparCredencialStore = { credSaved = null },
        )

        assertEquals(SaldoResult.SemCredencial, repo.consultarSaldo())

        val res = repo.entrar("98765", "segredo")
        assertTrue(res is SaldoResult.Sucesso)
        assertEquals("098765", credSaved?.first)
        assertEquals(15.0, repo.saldoEmCache()?.first?.saldo ?: -1.0, 0.001)

        repo.sair()
        assertFalse(repo.temCredencial())
        assertNull(repo.saldoEmCache())
    }

    @Test
    fun `CardRepository classifica erro de autenticacao vs transitorio sem salvar credenciais`() = runTest {
        var saved = false
        val prefs = criarPrefs(this)
        val fakeApi = object : SaldoApi {
            override suspend fun consultar(ra: String, hash: String): SaldoResponseDto =
                SaldoResponseDto(erro = "Username/senha inválidos ou senha expirada")
        }
        val repo = CardRepository(
            api = fakeApi,
            prefs = prefs,
            temCredencialStore = { false },
            lerCredencialStore = { null },
            salvarCredencialStore = { _, _ -> saved = true },
            limparCredencialStore = {},
        )

        val res = repo.entrar("123456", "errada")
        assertTrue(res is SaldoResult.Erro)
        val err = res as SaldoResult.Erro
        assertTrue(err.deAutenticacao)
        assertTrue(err.servidorRejeitou)
        assertFalse(saved)
    }

    @Test
    fun `CameraRepository decodifica JPEG, usa cache de contagem e trata falha`() = runTest {
        val rawBytes = byteArrayOf(1, 2, 3, 4)
        val b64 = Base64.getEncoder().encodeToString(rawBytes)
        var calls = 0
        val fakeCameraApi = object : CameraApi {
            override suspend fun camera(arquivo: String, cacheBuster: Long): CameraDto {
                calls++
                if (arquivo.startsWith("cam_rs2")) throw IOException("timeout")
                return CameraDto(
                    numeroDePessoas = " 14 ",
                    atualizadoEm = "2026:11:29 12:00:00",
                    imagemBase64 = b64,
                )
            }
        }
        val fakeBackend = object : BandecoBackendApi {
            override suspend fun media(mealId: String): MediaResponseDto = error("unused")
            override suspend fun enviarVoto(body: VotoRequestDto): Response<ResponseBody> = error("unused")
            override suspend fun removerVoto(mealId: String, installId: String): Response<ResponseBody> = error("unused")
            override suspend fun config(): RemoteConfigDto = error("unused")
            override suspend fun curvaFila(restaurante: String, diaSemana: Int): CurvaFilaResponseDto =
                CurvaFilaResponseDto(
                    restaurante = restaurante,
                    diaSemana = diaSemana,
                    slots = listOf(SlotFilaDto("12:00", mediaHistorica = 20, hojePessoas = 14, slotAtual = true)),
                )
        }

        val repo = CameraRepository(api = fakeCameraApi, backendApi = fakeBackend)
        val ok = repo.carregar("cam_ru_a2") as CameraResult.Ok
        assertEquals(14, ok.camera.numeroDePessoas)
        assertArrayEquals(rawBytes, ok.camera.imagemJpeg)

        // contagem() usa cache recém-populado (calls não incrementa)
        assertEquals(14, repo.contagem("cam_ru_a2"))
        assertEquals(1, calls)

        assertEquals(CameraResult.Falha, repo.carregar("cam_rs2"))
        val curva = repo.carregarCurva(Restaurante.RU, 1)
        assertEquals(1, curva?.slots?.size)
        assertEquals(20, curva?.slots?.first()?.mediaHistorica)
    }
}
