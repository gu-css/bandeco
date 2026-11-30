package br.unicamp.bandeco.data.repository

import br.unicamp.bandeco.data.local.CardapioDao
import br.unicamp.bandeco.data.local.InfoCardapioEntity
import br.unicamp.bandeco.data.local.RefeicaoEntity
import br.unicamp.bandeco.data.remote.CardapioApi
import br.unicamp.bandeco.domain.menu.CardapioParser
import br.unicamp.bandeco.domain.model.DiaCardapio
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.TipoRefeicao
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

data class Cardapio(
    val dias: List<DiaCardapio>,
    val comunicado: String?,
    val horariosPorRestaurante: Map<Restaurante, Map<PeriodoRefeicao, String>>,
    val horarioCafe: Map<Restaurante, String> = emptyMap(),
    val menuCafe: String? = null,
    val atualizadoEm: Long?,
)

sealed interface MenuResult {
    data class Ok(val cardapio: Cardapio, val deCache: Boolean) : MenuResult
    data object Indisponivel : MenuResult
}

@Singleton
class MenuRepository @Inject constructor(
    private val api: CardapioApi,
    private val dao: CardapioDao,
) {

    suspend fun carregar(): MenuResult {
        return try {
            val agora = System.currentTimeMillis()
            val resposta = api.cardapio()
            // null = falha de rede no info_cardapio (preserva cache); "" = servidor limpou comunicado.
            val infoNovo = runCatching { api.infoCardapio() }.getOrNull()?.informacao
            val info = infoNovo ?: dao.info()?.informacao

            val entidades = resposta.cardapio.mapNotNull { dto ->
                val data = dto.data ?: return@mapNotNull null
                val tipo = CardapioParser.parseTipo(dto.tipo) ?: return@mapNotNull null
                RefeicaoEntity(
                    data = data,
                    tipo = tipo.name,
                    pratoPrincipal = dto.pratoPrincipal.orEmpty(),
                    acompanhamento = dto.acompanhamento.orEmpty(),
                    guarnicao = dto.guarnicao.orEmpty(),
                    salada = dto.salada.orEmpty(),
                    sobremesa = dto.sobremesa.orEmpty(),
                    bebida = dto.bebida.orEmpty(),
                    obs = CardapioParser.sanitizarObs(dto.obs),
                    atualizadoEm = agora,
                )
            }.distinctBy { it.data to it.tipo }

            // Protege o cache local contra resposta vazia, payload degradado ou datas inválidas.
            if (entidades.isEmpty() || entidades.none { it.pratoPrincipal.isNotBlank() }) {
                return cacheOuIndisponivel()
            }

            val cardapio = montarCardapio(entidades, info, agora)
            if (cardapio.dias.isEmpty()) {
                return cacheOuIndisponivel()
            }

            dao.salvarCardapio(entidades)
            if (infoNovo != null) {
                dao.salvarInfo(InfoCardapioEntity(informacao = infoNovo, atualizadoEm = agora))
            }
            MenuResult.Ok(cardapio, deCache = false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            cacheOuIndisponivel()
        }
    }

    suspend fun carregarCache(): Cardapio? {
        val entidades = dao.listarRefeicoes()
        if (entidades.isEmpty()) return null
        val info = dao.info()?.informacao
        val atualizadoEm = entidades.maxOf { it.atualizadoEm }
        return montarCardapio(entidades, info, atualizadoEm).takeIf { it.dias.isNotEmpty() }
    }

    private suspend fun cacheOuIndisponivel(): MenuResult =
        carregarCache()?.let { MenuResult.Ok(it, deCache = true) } ?: MenuResult.Indisponivel

    private fun montarCardapio(
        entidades: List<RefeicaoEntity>,
        info: String?,
        atualizadoEm: Long?,
    ): Cardapio {
        val dias = entidades.groupBy { it.data }
            .entries
            .mapNotNull { (dataTexto, itens) -> montarDia(dataTexto, itens) }
            .sortedBy { it.data }

        return Cardapio(
            dias = dias,
            comunicado = CardapioParser.sanitizarComunicado(info),
            horariosPorRestaurante = CardapioParser.parseHorariosInfo(info),
            horarioCafe = CardapioParser.parseHorariosCafe(info),
            menuCafe = CardapioParser.parseMenuCafe(info),
            atualizadoEm = atualizadoEm,
        )
    }

    private fun montarDia(dataTexto: String, itens: List<RefeicaoEntity>): DiaCardapio? {
        val data = runCatching { LocalDate.parse(dataTexto) }.getOrNull() ?: return null
        val refeicoes = itens.mapNotNull { it.paraDominio(data) }
        if (refeicoes.isEmpty()) return null

        val restaurantes = itens.asSequence()
            .map { CardapioParser.parseRestaurantesAbertos(it.obs) }
            .firstOrNull { it.isNotEmpty() }
            ?: Restaurante.entries.toSet()

        val horariosObs = itens.asSequence()
            .map { CardapioParser.parseHorariosDoObs(it.obs) }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

        return DiaCardapio(
            data = data,
            refeicoes = refeicoes,
            restaurantesAbertos = restaurantes,
            horariosDoObs = horariosObs,
        )
    }

    private fun RefeicaoEntity.paraDominio(data: LocalDate): Refeicao? {
        val tipo = TipoRefeicao.entries.firstOrNull { it.name == this.tipo } ?: return null
        return Refeicao(
            data = data,
            tipo = tipo,
            pratoPrincipal = pratoPrincipal,
            acompanhamento = acompanhamento,
            guarnicao = guarnicao,
            salada = salada,
            sobremesa = sobremesa,
            bebida = bebida,
            obs = obs,
        )
    }
}
