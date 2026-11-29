package br.unicamp.bandeco.data.repository

import br.unicamp.bandeco.data.remote.BandecoBackendApi
import br.unicamp.bandeco.data.remote.CameraApi
import br.unicamp.bandeco.domain.model.CurvaFila
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.SlotFila
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Camera(
    val id: String,
    val rotulo: String,
    val restaurante: Restaurante,
    val numeroDePessoas: Int? = null,
    val atualizadoEm: String? = null,
    val imagemJpeg: ByteArray? = null,
) {
    companion object {
        val DISPONIVEIS: List<Camera> = listOf(
            Camera(id = "cam_ru_a2", rotulo = "Entrada externa", restaurante = Restaurante.RU),
            Camera(id = "cam_ru_b2", rotulo = "Fila interna", restaurante = Restaurante.RU),
            Camera(id = "cam_ra2", rotulo = "", restaurante = Restaurante.RA),
            Camera(id = "cam_rs2", rotulo = "", restaurante = Restaurante.RS),
        )

        fun doRestaurante(restaurante: Restaurante): List<Camera> =
            DISPONIVEIS.filter { it.restaurante == restaurante }
    }
}

sealed interface CameraResult {
    data class Ok(val camera: Camera) : CameraResult
    data object Falha : CameraResult
}

@Singleton
class CameraRepository @Inject constructor(
    private val api: CameraApi,
    private val backendApi: BandecoBackendApi,
) {
    private val cacheContagens = ConcurrentHashMap<String, EntradaContagem>()
    private val ttlContagemMs = 60_000L

    private data class EntradaContagem(val numero: Int?, val emMillis: Long)

    suspend fun carregar(id: String): CameraResult {
        return try {
            val dto = api.camera(arquivo = "$id.json", cacheBuster = System.currentTimeMillis())
            val imagem = withContext(Dispatchers.Default) { decodificarImagem(dto.imagemBase64) }
            val base = Camera.DISPONIVEIS.firstOrNull { it.id == id }
            val numero = dto.numeroDePessoas?.trim()?.toIntOrNull()

            cacheContagens[id] = EntradaContagem(numero, System.currentTimeMillis())

            CameraResult.Ok(
                Camera(
                    id = id,
                    rotulo = base?.rotulo.orEmpty(),
                    restaurante = base?.restaurante ?: Restaurante.RU,
                    numeroDePessoas = numero,
                    atualizadoEm = dto.atualizadoEm,
                    imagemJpeg = imagem,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            CameraResult.Falha
        }
    }

    suspend fun contagem(id: String): Int? = withContext(Dispatchers.IO) {
        val emCache = cacheContagens[id]
        if (emCache != null && System.currentTimeMillis() - emCache.emMillis < ttlContagemMs) {
            return@withContext emCache.numero
        }
        try {
            val dto = api.camera(arquivo = "$id.json", cacheBuster = System.currentTimeMillis())
            val numero = dto.numeroDePessoas?.trim()?.toIntOrNull()
            cacheContagens[id] = EntradaContagem(numero, System.currentTimeMillis())
            numero
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun carregarCurva(restaurante: Restaurante, diaSemana: Int): CurvaFila? {
        return try {
            val dto = backendApi.curvaFila(restaurante = restaurante.sigla, diaSemana = diaSemana)
            CurvaFila(
                restaurante = Restaurante.fromSigla(dto.restaurante) ?: restaurante,
                diaSemana = dto.diaSemana,
                slots = dto.slots.map {
                    SlotFila(
                        horario = it.horario,
                        mediaHistorica = it.mediaHistorica,
                        hojePessoas = it.hojePessoas,
                        slotAtual = it.slotAtual,
                    )
                },
                picoDescricao = dto.picoDescricao,
                melhorHorarioDescricao = dto.melhorHorarioDescricao,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodificarImagem(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        return runCatching { Base64.getMimeDecoder().decode(base64.trim()) }.getOrNull()
    }
}
