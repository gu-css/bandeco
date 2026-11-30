package br.unicamp.bandeco.data.repository

import br.unicamp.bandeco.data.local.CardapioDao
import br.unicamp.bandeco.data.local.InfoCardapioEntity
import br.unicamp.bandeco.data.local.RefeicaoEntity
import br.unicamp.bandeco.data.remote.CardapioApi
import br.unicamp.bandeco.data.remote.dto.CameraDto
import br.unicamp.bandeco.data.remote.dto.CardapioResponseDto
import br.unicamp.bandeco.data.remote.dto.InfoCardapioResponseDto
import br.unicamp.bandeco.data.remote.dto.RefeicaoDto
import br.unicamp.bandeco.data.remote.dto.RemoteConfigDto
import br.unicamp.bandeco.data.remote.dto.SaldoResponseDto
import br.unicamp.bandeco.di.NetworkModule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SerializationAndMenuRepositoryTest {

    private val json = NetworkModule.provideJson()

    @Test
    fun `dtos toleram campos ausentes extras e nulos`() {
        val cam = json.decodeFromString(
            CameraDto.serializer(),
            """{"number_of_people":"12","extra_field":true}""",
        )
        assertEquals("12", cam.numeroDePessoas)

        val saldo = json.decodeFromString(
            SaldoResponseDto.serializer(),
            """{"erro":"Username/senha inválidos ou senha expirada","cartao":null}""",
        )
        assertEquals("Username/senha inválidos ou senha expirada", saldo.erro)

        val config = json.decodeFromString(RemoteConfigDto.serializer(), "{}")
        assertTrue(config.precos.isEmpty())

        val configReal = json.decodeFromString(
            RemoteConfigDto.serializer(),
            """{"bannerAviso":"Aviso teste","precos":{"ESTUDANTE":{"refeicao":3.0,"cafe":2.0},"POS":{"refeicao":4.9,"cafe":2.0},"FUNCIONARIO":{"refeicao":10.5,"cafe":3.0},"BOLSISTA":{"refeicao":0.0,"cafe":0.0}}}""",
        )
        assertEquals("Aviso teste", configReal.bannerAviso)
        assertEquals(4.9, configReal.precos["POS"]?.refeicao ?: 0.0, 0.001)
    }

    @Test
    fun `MenuRepository rejeita datas invalidas e preserva cache valido`() = runTest {
        val dao = FakeCardapioDao(
            refeicoes = mutableListOf(
                RefeicaoEntity(
                    data = "2026-10-13",
                    tipo = "ALMOCO",
                    pratoPrincipal = "STROGONOFF DE FRANGO",
                    acompanhamento = "ARROZ",
                    guarnicao = "BATATA PALHA",
                    salada = "ALFACE",
                    sobremesa = "MAÇÃ",
                    bebida = "SUCO",
                    obs = "As refeições serão servidas no RU, RA e RS.",
                    atualizadoEm = 1000L,
                ),
            ),
        )
        val apiDatasInvalidas = object : CardapioApi {
            override suspend fun cardapio(): CardapioResponseDto = CardapioResponseDto(
                cardapio = listOf(
                    RefeicaoDto(data = "data-invalida", tipo = "Almoço", pratoPrincipal = "ARROZ"),
                ),
            )

            override suspend fun infoCardapio(): InfoCardapioResponseDto =
                InfoCardapioResponseDto(informacao = null)
        }

        val repo = MenuRepository(api = apiDatasInvalidas, dao = dao)
        val resultado = repo.carregar()

        assertTrue(resultado is MenuResult.Ok)
        val ok = resultado as MenuResult.Ok
        assertTrue(ok.deCache)
        assertEquals(1, ok.cardapio.dias.size)
        assertEquals("STROGONOFF DE FRANGO", ok.cardapio.dias.first().refeicoes.first().pratoPrincipal)
    }

    @Test
    fun `MenuRepository rejeita payload degradado e preserva cache valido`() = runTest {
        val dao = FakeCardapioDao(
            refeicoes = mutableListOf(
                RefeicaoEntity(
                    data = "2026-10-13",
                    tipo = "ALMOCO",
                    pratoPrincipal = "STROGONOFF DE FRANGO",
                    acompanhamento = "ARROZ",
                    guarnicao = "BATATA PALHA",
                    salada = "ALFACE",
                    sobremesa = "MAÇÃ",
                    bebida = "SUCO",
                    obs = "As refeições serão servidas no RU, RA e RS.",
                    atualizadoEm = 1000L,
                ),
            ),
        )
        val apiDegradada = object : CardapioApi {
            override suspend fun cardapio(): CardapioResponseDto = CardapioResponseDto(
                cardapio = listOf(
                    RefeicaoDto(data = "2026-10-14", tipo = "Almoço", pratoPrincipal = "   "),
                    RefeicaoDto(data = "2026-10-14", tipo = "Jantar", pratoPrincipal = null),
                ),
            )

            override suspend fun infoCardapio(): InfoCardapioResponseDto =
                InfoCardapioResponseDto(informacao = null)
        }

        val repo = MenuRepository(api = apiDegradada, dao = dao)
        val resultado = repo.carregar()

        assertTrue(resultado is MenuResult.Ok)
        val ok = resultado as MenuResult.Ok
        assertTrue(ok.deCache)
        assertEquals(1, ok.cardapio.dias.size)
        assertEquals("STROGONOFF DE FRANGO", ok.cardapio.dias.first().refeicoes.first().pratoPrincipal)
    }

    private class FakeCardapioDao(
        private val refeicoes: MutableList<RefeicaoEntity> = mutableListOf(),
        private var infoEntity: InfoCardapioEntity? = null,
    ) : CardapioDao {
        override suspend fun listarRefeicoes(): List<RefeicaoEntity> = refeicoes.toList()

        override suspend fun salvarRefeicoes(itens: List<RefeicaoEntity>) {
            refeicoes.addAll(itens)
        }

        override suspend fun limparTudo() {
            refeicoes.clear()
        }

        override suspend fun info(): InfoCardapioEntity? = infoEntity

        override suspend fun salvarInfo(info: InfoCardapioEntity) {
            infoEntity = info
        }
    }
}
