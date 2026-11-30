package br.unicamp.bandeco.data.repository

import br.unicamp.bandeco.core.datastore.ConfiguracoesRepository
import br.unicamp.bandeco.data.remote.BandecoBackendApi
import br.unicamp.bandeco.data.remote.dto.MediaResponseDto
import br.unicamp.bandeco.data.remote.dto.RemoteConfigDto
import br.unicamp.bandeco.data.remote.dto.VotoRequestDto
import br.unicamp.bandeco.domain.model.MediaVoto
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import retrofit2.HttpException

@Singleton
class RatingRepository @Inject constructor(
    private val api: BandecoBackendApi,
    private val prefs: ConfiguracoesRepository,
    private val json: Json,
) {

    /**
     * Registra o voto otimisticamente no DataStore (0 ms) e marca pendência de envio
     * caso o `PUT /voto` seja feito offline.
     */
    suspend fun votarLocal(mealId: String, gostou: Boolean): MediaVoto {
        val anterior = prefs.meuVoto(mealId)
        val cache = prefs.mediaCache(mealId) ?: MediaVoto(mealId = mealId, pctGostou = 0, votos = 0)
        val atualizado = aplicarVotoOtimista(cache, anterior, gostou)
        prefs.definirMeuVoto(mealId, gostou)
        prefs.salvarMediaCache(atualizado)
        prefs.marcarVotoPendente(mealId, gostou)
        return atualizado
    }

    /** Desfaz o voto localmente de forma otimista e agenda `DELETE /voto`. */
    suspend fun desfazerLocal(mealId: String): MediaVoto {
        val anterior = prefs.meuVoto(mealId)
        val cache = prefs.mediaCache(mealId) ?: MediaVoto(mealId = mealId, pctGostou = 0, votos = 0)
        val atualizado = reverterVotoOtimista(cache, anterior)
        prefs.definirMeuVoto(mealId, null)
        prefs.salvarMediaCache(atualizado)
        prefs.marcarVotoPendente(mealId, null)
        return atualizado
    }

    /** Envia `PUT /voto` ao backend. Em sucesso, só limpa pendência/cache se nenhum voto mais recente ocorreu localmente. */
    suspend fun enviarVotoRemoto(mealId: String, gostou: Boolean): Result<MediaVoto?> = try {
        val installId = prefs.obterOuCriarInstallId()
        val resposta = api.enviarVoto(VotoRequestDto(mealId = mealId, installId = installId, gostou = gostou))
        if (!resposta.isSuccessful) throw HttpException(resposta)
        val corpo = resposta.body()?.string()?.takeIf { it.isNotBlank() }
        val aindaMesmoVoto = prefs.meuVoto(mealId) == gostou
        if (aindaMesmoVoto) {
            prefs.limparVotoPendente(mealId)
        }
        val mediaAtualizada = if (!aindaMesmoVoto) {
            null
        } else {
            corpo?.let {
                runCatching { json.decodeFromString(MediaResponseDto.serializer(), it) }.getOrNull()
            }?.let { dto ->
                MediaVoto(
                    mealId = dto.mealId.ifBlank { mealId },
                    pctGostou = dto.pctGostou,
                    votos = dto.votos,
                    meuVoto = gostou,
                ).also { prefs.salvarMediaCache(it) }
            }
        }
        Result.success(mediaAtualizada)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    /** Envia `DELETE /voto` ao backend. Em sucesso, só limpa pendência/cache se nenhum novo voto ocorreu localmente. */
    suspend fun removerVotoRemoto(mealId: String): Result<MediaVoto?> = try {
        val installId = prefs.obterOuCriarInstallId()
        val resposta = api.removerVoto(mealId = mealId, installId = installId)
        if (!resposta.isSuccessful) throw HttpException(resposta)
        val corpo = resposta.body()?.string()?.takeIf { it.isNotBlank() }
        val aindaSemVoto = prefs.meuVoto(mealId) == null
        if (aindaSemVoto) {
            prefs.limparVotoPendente(mealId)
        }
        val mediaAtualizada = if (!aindaSemVoto) {
            null
        } else {
            corpo?.let {
                runCatching { json.decodeFromString(MediaResponseDto.serializer(), it) }.getOrNull()
            }?.let { dto ->
                MediaVoto(
                    mealId = dto.mealId.ifBlank { mealId },
                    pctGostou = dto.pctGostou,
                    votos = dto.votos,
                    meuVoto = null,
                ).also { prefs.salvarMediaCache(it) }
            }
        }
        Result.success(mediaAtualizada)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    /** Reenvia votos/remoções pendentes quando a conectividade retorna (`VotoSyncWorker`). */
    suspend fun sincronizarPendentes(): Int {
        var enviados = 0
        for (pendente in prefs.votosPendentes()) {
            val resultado = if (pendente.gostou != null) {
                enviarVotoRemoto(pendente.mealId, pendente.gostou)
            } else {
                removerVotoRemoto(pendente.mealId)
            }
            if (resultado.isSuccess) enviados++
        }
        return enviados
    }

    /** Busca a média agregada na rede com fallback para o cache local. */
    suspend fun media(mealId: String): MediaVoto? {
        val meuVoto = prefs.meuVoto(mealId)
        val rede = try {
            api.media(mealId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        if (rede != null) {
            val media = MediaVoto(
                mealId = rede.mealId.ifBlank { mealId },
                pctGostou = rede.pctGostou,
                votos = rede.votos,
                meuVoto = meuVoto,
            )
            prefs.salvarMediaCache(media)
            return media
        }
        return prefs.mediaCache(mealId)
    }

    suspend fun mediaCache(mealId: String): MediaVoto? = prefs.mediaCache(mealId)

    suspend fun carregarRemoteConfig(): RemoteConfigDto? = try {
        val cfg = api.config()
        val precosRefeicao = cfg.precos.mapValues { it.value.refeicao }
        prefs.salvarRemoteConfig(cfg.bannerAviso, cfg.minSupportedVersion, precosRefeicao)
        cfg
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }

    private fun aplicarVotoOtimista(atual: MediaVoto, anterior: Boolean?, novo: Boolean): MediaVoto {
        val positivosBase = ((atual.pctGostou * atual.votos) / 100.0).roundToInt().coerceIn(0, atual.votos)
        val (novoTotal, novosPositivos) = when {
            anterior == null -> (atual.votos + 1) to (positivosBase + if (novo) 1 else 0)
            anterior != novo -> atual.votos.coerceAtLeast(1) to
                (positivosBase + if (novo) 1 else -1).coerceIn(0, atual.votos.coerceAtLeast(1))
            else -> atual.votos to positivosBase
        }
        val novoPct = if (novoTotal <= 0) 0 else ((novosPositivos * 100.0) / novoTotal).roundToInt().coerceIn(0, 100)
        return MediaVoto(mealId = atual.mealId, pctGostou = novoPct, votos = novoTotal, meuVoto = novo)
    }

    private fun reverterVotoOtimista(atual: MediaVoto, anterior: Boolean?): MediaVoto {
        if (anterior == null) return atual.copy(meuVoto = null)
        val positivosBase = ((atual.pctGostou * atual.votos) / 100.0).roundToInt().coerceIn(0, atual.votos)
        val novoTotal = (atual.votos - 1).coerceAtLeast(0)
        val novosPositivos = (positivosBase - if (anterior) 1 else 0).coerceIn(0, novoTotal)
        val novoPct = if (novoTotal <= 0) 0 else ((novosPositivos * 100.0) / novoTotal).roundToInt().coerceIn(0, 100)
        return MediaVoto(mealId = atual.mealId, pctGostou = novoPct, votos = novoTotal, meuVoto = null)
    }
}
