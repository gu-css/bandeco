package br.unicamp.bandeco.data.repository

import br.unicamp.bandeco.core.datastore.ConfiguracoesRepository
import br.unicamp.bandeco.core.security.CredencialStore
import br.unicamp.bandeco.core.util.formatRa
import br.unicamp.bandeco.core.util.hashSenha
import br.unicamp.bandeco.data.remote.SaldoApi
import br.unicamp.bandeco.data.remote.dto.CartaoDto
import br.unicamp.bandeco.domain.model.Cartao
import br.unicamp.bandeco.domain.saldo.SaldoSyncPolicy
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface SaldoResult {
    data class Sucesso(val cartao: Cartao) : SaldoResult
    data class Erro(
        val mensagem: String,
        val deAutenticacao: Boolean = false,
        val servidorRejeitou: Boolean = false,
    ) : SaldoResult
    data object SemCredencial : SaldoResult
}

@Singleton
class CardRepository internal constructor(
    private val api: SaldoApi,
    private val prefs: ConfiguracoesRepository,
    private val temCredencialStore: () -> Boolean,
    private val lerCredencialStore: () -> Pair<String, String>?,
    private val salvarCredencialStore: (String, String) -> Unit,
    private val limparCredencialStore: () -> Unit,
) {
    @Inject
    constructor(
        api: SaldoApi,
        credencialStore: CredencialStore,
        prefs: ConfiguracoesRepository,
    ) : this(
        api = api,
        prefs = prefs,
        temCredencialStore = { credencialStore.temCredencial() },
        lerCredencialStore = { credencialStore.ler() },
        salvarCredencialStore = { ra, hash -> credencialStore.salvar(ra, hash) },
        limparCredencialStore = { credencialStore.limpar() },
    )

    suspend fun temCredencial(): Boolean = withContext(Dispatchers.IO) {
        runCatching { temCredencialStore() }.getOrDefault(false)
    }

    suspend fun saldoEmCache(): Pair<Cartao, Long>? = withContext(Dispatchers.IO) {
        prefs.saldoCache()
    }

    suspend fun consultarSaldo(): SaldoResult {
        val (ra, hash) = runCatching { withContext(Dispatchers.IO) { lerCredencialStore() } }.getOrNull()
            ?: return SaldoResult.SemCredencial
        return consultar(ra, hash)
    }

    suspend fun entrar(ra: String, senha: String): SaldoResult {
        val raFormatado = formatRa(ra)
        val hash = hashSenha(senha)
        val resultado = consultar(raFormatado, hash)
        if (resultado is SaldoResult.Sucesso) {
            val salvo = runCatching {
                withContext(Dispatchers.IO) { salvarCredencialStore(raFormatado, hash) }
            }.isSuccess
            if (!salvo) {
                prefs.limparSaldo()
                return SaldoResult.Erro(
                    mensagem = "Não foi possível salvar suas credenciais com segurança neste aparelho.",
                    deAutenticacao = false,
                )
            }
        }
        return resultado
    }

    suspend fun sair() {
        runCatching { withContext(Dispatchers.IO) { limparCredencialStore() } }
        prefs.limparSaldo()
    }

    private suspend fun consultar(ra: String, hash: String): SaldoResult = withContext(Dispatchers.IO) {
        try {
            val resposta = api.consultar(ra, hash)
            val mensagemErro = resposta.erro
            if (!mensagemErro.isNullOrBlank()) {
                return@withContext SaldoResult.Erro(
                    mensagem = mensagemErro,
                    deAutenticacao = SaldoSyncPolicy.erroEhDeAutenticacao(mensagemErro),
                    servidorRejeitou = true,
                )
            }
            val cartao = resposta.cartao?.firstOrNull()?.paraDominio()
                ?: return@withContext SaldoResult.Erro(
                    mensagem = "Resposta sem dados do cartão.",
                    servidorRejeitou = true,
                )
            prefs.salvarSaldo(cartao, System.currentTimeMillis())
            SaldoResult.Sucesso(cartao)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            SaldoResult.Erro(
                mensagem = "Não foi possível consultar o saldo agora. Verifique sua conexão e tente de novo.",
                deAutenticacao = false,
            )
        }
    }

    private fun CartaoDto.paraDominio(): Cartao? {
        val matricula = matricula?.takeIf { it.isNotBlank() } ?: return null
        val saldo = saldo ?: return null
        return Cartao(
            matricula = matricula,
            saldo = saldo,
            status = status.orEmpty().ifBlank { "ATIVO" },
            categoria = categoria.orEmpty(),
            curso = curso.orEmpty(),
        )
    }
}
