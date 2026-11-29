package br.unicamp.bandeco.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.unicamp.bandeco.domain.model.Cartao
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.MediaVoto
import br.unicamp.bandeco.domain.model.TemaApp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bandeco_config")

data class Configuracoes(
    val conteudoExibicao: ConteudoExibicao = ConteudoExibicao.AMBOS,
    val categoriaRefeicao: CategoriaRefeicao = CategoriaRefeicao.ESTUDANTE,
    val mostrarAlergias: Boolean = false,
    val notificarAlmoco: Boolean = true,
    /** Horário no formato HH:mm. */
    val horaAlmoco: String = "10:00",
    val notificarJanta: Boolean = true,
    /** Horário no formato HH:mm. */
    val horaJanta: String = "17:00",
    val avaliarRefeicoes: Boolean = true,
    val tema: TemaApp = TemaApp.SISTEMA,
    val usarCoresDoSistema: Boolean = true,
    val ocultarSaldo: Boolean = false,
    val avisarSaldoBaixo: Boolean = true,
    val onboardingConcluido: Boolean = false,
)

/** Ação pendente de sincronização offline de voto para [mealId]. */
data class VotoPendente(
    val mealId: String,
    /** `true` = PUT Gostei, `false` = PUT Ruim, `null` = DELETE (Desfazer). */
    val gostou: Boolean?,
)

@Singleton
class ConfiguracoesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val CONTEUDO_EXIBICAO = stringPreferencesKey("conteudo_exibicao")
        val CATEGORIA_REFEICAO = stringPreferencesKey("categoria_refeicao")
        val MOSTRAR_ALERGIAS = booleanPreferencesKey("mostrar_alergias")
        val NOTIF_ALMOCO_ON = booleanPreferencesKey("notif_almoco_on")
        val HORA_ALMOCO = stringPreferencesKey("notif_almoco_hora")
        val NOTIF_JANTA_ON = booleanPreferencesKey("notif_janta_on")
        val HORA_JANTA = stringPreferencesKey("notif_janta_hora")
        val AVALIAR_REFEICOES = booleanPreferencesKey("avaliar_refeicoes")
        val TEMA = stringPreferencesKey("tema")
        val USAR_CORES_SISTEMA = booleanPreferencesKey("usar_cores_sistema")
        val OCULTAR_SALDO = booleanPreferencesKey("ocultar_saldo")
        val AVISAR_SALDO_BAIXO = booleanPreferencesKey("avisar_saldo_baixo")
        val ONBOARDING = booleanPreferencesKey("onboarding_concluido")

        val SALDO_MATRICULA = stringPreferencesKey("saldo_matricula")
        val SALDO_CURSO = stringPreferencesKey("saldo_curso")
        val SALDO_CATEGORIA = stringPreferencesKey("saldo_categoria")
        val SALDO_STATUS = stringPreferencesKey("saldo_status")
        val SALDO_VALOR = floatPreferencesKey("saldo_valor")
        val SALDO_CENTAVOS = longPreferencesKey("saldo_valor_centavos")
        val SALDO_EM = longPreferencesKey("saldo_atualizado_em")
        val FALHAS_AUTH = intPreferencesKey("saldo_falhas_auth")
        val FALHAS_SERVIDOR = intPreferencesKey("saldo_falhas_servidor")
        val MENOR_REFEICOES_NOTIFICADA = intPreferencesKey("saldo_menor_refeicoes_notificada")

        val INSTALL_ID = stringPreferencesKey("install_id")
        val UPDATE_CHECADO_EM = longPreferencesKey("update_checado_em")
        val REMOTE_BANNER = stringPreferencesKey("remote_banner")
        val REMOTE_MIN_VERSION = stringPreferencesKey("remote_min_version")
    }

    private val installIdMutex = Mutex()

    val configuracoes: Flow<Configuracoes> = context.dataStore.data.map { prefs ->
        Configuracoes(
            conteudoExibicao = prefs[Keys.CONTEUDO_EXIBICAO]
                ?.let { runCatching { ConteudoExibicao.valueOf(it) }.getOrNull() }
                ?: ConteudoExibicao.AMBOS,
            categoriaRefeicao = prefs[Keys.CATEGORIA_REFEICAO]
                ?.let { runCatching { CategoriaRefeicao.valueOf(it) }.getOrNull() }
                ?: CategoriaRefeicao.ESTUDANTE,
            mostrarAlergias = prefs[Keys.MOSTRAR_ALERGIAS] ?: false,
            notificarAlmoco = prefs[Keys.NOTIF_ALMOCO_ON] ?: true,
            horaAlmoco = prefs[Keys.HORA_ALMOCO] ?: "10:00",
            notificarJanta = prefs[Keys.NOTIF_JANTA_ON] ?: true,
            horaJanta = prefs[Keys.HORA_JANTA] ?: "17:00",
            avaliarRefeicoes = prefs[Keys.AVALIAR_REFEICOES] ?: true,
            tema = prefs[Keys.TEMA]
                ?.let { runCatching { TemaApp.valueOf(it) }.getOrNull() }
                ?: TemaApp.SISTEMA,
            usarCoresDoSistema = prefs[Keys.USAR_CORES_SISTEMA] ?: true,
            ocultarSaldo = prefs[Keys.OCULTAR_SALDO] ?: false,
            avisarSaldoBaixo = prefs[Keys.AVISAR_SALDO_BAIXO] ?: true,
            onboardingConcluido = prefs[Keys.ONBOARDING] ?: false,
        )
    }

    suspend fun atuais(): Configuracoes = configuracoes.first()

    suspend fun concluirOnboarding() = context.dataStore.edit { it[Keys.ONBOARDING] = true }

    suspend fun definirConteudoExibicao(conteudo: ConteudoExibicao) = context.dataStore.edit {
        it[Keys.CONTEUDO_EXIBICAO] = conteudo.name
    }

    suspend fun definirCategoriaRefeicao(categoria: CategoriaRefeicao) = context.dataStore.edit {
        it[Keys.CATEGORIA_REFEICAO] = categoria.name
    }

    suspend fun definirMostrarAlergias(mostrar: Boolean) = context.dataStore.edit {
        it[Keys.MOSTRAR_ALERGIAS] = mostrar
    }

    suspend fun definirNotificarAlmoco(ativo: Boolean) = context.dataStore.edit {
        it[Keys.NOTIF_ALMOCO_ON] = ativo
    }

    suspend fun definirHoraAlmoco(hora: String) = context.dataStore.edit {
        it[Keys.HORA_ALMOCO] = hora
    }

    suspend fun definirNotificarJanta(ativo: Boolean) = context.dataStore.edit {
        it[Keys.NOTIF_JANTA_ON] = ativo
    }

    suspend fun definirHoraJanta(hora: String) = context.dataStore.edit {
        it[Keys.HORA_JANTA] = hora
    }

    suspend fun definirAvaliarRefeicoes(avaliar: Boolean) = context.dataStore.edit {
        it[Keys.AVALIAR_REFEICOES] = avaliar
    }

    suspend fun definirTema(tema: TemaApp) = context.dataStore.edit {
        it[Keys.TEMA] = tema.name
    }

    suspend fun definirUsarCoresDoSistema(usar: Boolean) = context.dataStore.edit {
        it[Keys.USAR_CORES_SISTEMA] = usar
    }

    suspend fun definirOcultarSaldo(ocultar: Boolean) = context.dataStore.edit {
        it[Keys.OCULTAR_SALDO] = ocultar
    }

    suspend fun definirAvisarSaldoBaixo(avisar: Boolean) = context.dataStore.edit {
        it[Keys.AVISAR_SALDO_BAIXO] = avisar
    }

    // ---- Cache do saldo e contadores de falha ----

    suspend fun salvarSaldo(cartao: Cartao, atualizadoEm: Long) = context.dataStore.edit {
        it[Keys.SALDO_MATRICULA] = cartao.matricula
        it[Keys.SALDO_CURSO] = cartao.curso
        it[Keys.SALDO_CATEGORIA] = cartao.categoria
        it[Keys.SALDO_STATUS] = cartao.status
        it[Keys.SALDO_CENTAVOS] = (cartao.saldo * 100).roundToLong()
        it[Keys.SALDO_VALOR] = cartao.saldo.toFloat()
        it[Keys.SALDO_EM] = atualizadoEm
        it[Keys.FALHAS_AUTH] = 0
        it[Keys.FALHAS_SERVIDOR] = 0
    }

    suspend fun saldoCache(): Pair<Cartao, Long>? {
        val prefs = context.dataStore.data.first()
        val matricula = prefs[Keys.SALDO_MATRICULA] ?: return null
        val em = prefs[Keys.SALDO_EM] ?: return null
        val saldo = prefs[Keys.SALDO_CENTAVOS]?.let { it / 100.0 }
            ?: (prefs[Keys.SALDO_VALOR] ?: 0f).toDouble()
        val cartao = Cartao(
            matricula = matricula,
            saldo = saldo,
            status = prefs[Keys.SALDO_STATUS].orEmpty(),
            categoria = prefs[Keys.SALDO_CATEGORIA].orEmpty(),
            curso = prefs[Keys.SALDO_CURSO].orEmpty(),
        )
        return cartao to em
    }

    suspend fun limparSaldo() = context.dataStore.edit {
        it.remove(Keys.SALDO_MATRICULA)
        it.remove(Keys.SALDO_CURSO)
        it.remove(Keys.SALDO_CATEGORIA)
        it.remove(Keys.SALDO_STATUS)
        it.remove(Keys.SALDO_CENTAVOS)
        it.remove(Keys.SALDO_VALOR)
        it.remove(Keys.SALDO_EM)
        it[Keys.FALHAS_AUTH] = 0
        it[Keys.FALHAS_SERVIDOR] = 0
        it.remove(Keys.MENOR_REFEICOES_NOTIFICADA)
    }

    suspend fun menorRefeicoesNotificada(): Int? =
        context.dataStore.data.first()[Keys.MENOR_REFEICOES_NOTIFICADA]

    suspend fun definirMenorRefeicoesNotificada(valor: Int?) = context.dataStore.edit {
        if (valor == null) it.remove(Keys.MENOR_REFEICOES_NOTIFICADA)
        else it[Keys.MENOR_REFEICOES_NOTIFICADA] = valor
    }

    suspend fun registrarFalhaAuth(): Int {
        var total = 0
        context.dataStore.edit {
            total = (it[Keys.FALHAS_AUTH] ?: 0) + 1
            it[Keys.FALHAS_AUTH] = total
        }
        return total
    }

    suspend fun limparFalhasAuth() = context.dataStore.edit { it[Keys.FALHAS_AUTH] = 0 }

    suspend fun registrarFalhaServidor(): Int {
        var total = 0
        context.dataStore.edit {
            total = (it[Keys.FALHAS_SERVIDOR] ?: 0) + 1
            it[Keys.FALHAS_SERVIDOR] = total
        }
        return total
    }

    // ---- Identificador anônimo, votos locais (`meuVoto_$mealId`) e média cacheada ----

    suspend fun obterOuCriarInstallId(): String = installIdMutex.withLock {
        val atual = context.dataStore.data.first()[Keys.INSTALL_ID]
        if (!atual.isNullOrBlank()) return atual
        val novo = UUID.randomUUID().toString()
        context.dataStore.edit { it[Keys.INSTALL_ID] = novo }
        return context.dataStore.data.first()[Keys.INSTALL_ID] ?: novo
    }

    suspend fun meuVoto(mealId: String): Boolean? =
        parseMeuVoto(context.dataStore.data.first()[stringPreferencesKey("meuVoto_$mealId")])

    fun meuVotoFlow(mealId: String): Flow<Boolean?> =
        context.dataStore.data.map { prefs ->
            parseMeuVoto(prefs[stringPreferencesKey("meuVoto_$mealId")])
        }

    suspend fun definirMeuVoto(mealId: String, gostou: Boolean?) = context.dataStore.edit { prefs ->
        val chave = stringPreferencesKey("meuVoto_$mealId")
        when (gostou) {
            true -> prefs[chave] = "UP"
            false -> prefs[chave] = "DOWN"
            null -> prefs.remove(chave)
        }
    }

    suspend fun mediaCache(mealId: String): MediaVoto? {
        val prefs = context.dataStore.data.first()
        val votos = prefs[intPreferencesKey("votos_$mealId")] ?: return null
        val pct = prefs[intPreferencesKey("pct_$mealId")] ?: 0
        val meuVoto = parseMeuVoto(prefs[stringPreferencesKey("meuVoto_$mealId")])
        return MediaVoto(mealId = mealId, pctGostou = pct, votos = votos, meuVoto = meuVoto)
    }

    fun mediaCacheFlow(mealId: String): Flow<MediaVoto?> =
        context.dataStore.data.map { prefs ->
            val votos = prefs[intPreferencesKey("votos_$mealId")] ?: return@map null
            val pct = prefs[intPreferencesKey("pct_$mealId")] ?: 0
            val meuVoto = parseMeuVoto(prefs[stringPreferencesKey("meuVoto_$mealId")])
            MediaVoto(mealId = mealId, pctGostou = pct, votos = votos, meuVoto = meuVoto)
        }

    suspend fun salvarMediaCache(media: MediaVoto) = context.dataStore.edit { prefs ->
        prefs[intPreferencesKey("pct_${media.mealId}")] = media.pctGostou
        prefs[intPreferencesKey("votos_${media.mealId}")] = media.votos
    }

    suspend fun marcarVotoPendente(mealId: String, gostou: Boolean?) = context.dataStore.edit { prefs ->
        prefs[stringPreferencesKey("pend_voto_$mealId")] = when (gostou) {
            true -> "UP"
            false -> "DOWN"
            null -> "DELETE"
        }
    }

    suspend fun limparVotoPendente(mealId: String) = context.dataStore.edit { prefs ->
        prefs.remove(stringPreferencesKey("pend_voto_$mealId"))
    }

    suspend fun votosPendentes(): List<VotoPendente> {
        val prefs = context.dataStore.data.first()
        return prefs.asMap().entries.mapNotNull { (key, value) ->
            if (!key.name.startsWith("pend_voto_")) return@mapNotNull null
            val mealId = key.name.removePrefix("pend_voto_")
            val gostou = when (value as? String) {
                "UP" -> true
                "DOWN" -> false
                "DELETE" -> null
                else -> return@mapNotNull null
            }
            VotoPendente(mealId = mealId, gostou = gostou)
        }
    }

    /** Remove chaves antigas de votos e médias cacheadas anteriores ao corte (padrão: 7 dias). */
    suspend fun limparVotosAntigos(dias: Int = 7) {
        val corte = LocalDate.now().minusDays(dias.toLong())
        context.dataStore.edit { prefs ->
            prefs.asMap().keys
                .map { it.name }
                .filter {
                    it.startsWith("meuVoto_") || it.startsWith("pct_") ||
                        it.startsWith("votos_") || it.startsWith("pend_voto_")
                }
                .filter { chave ->
                    val data = dataDaChaveMeal(chave)
                    data != null && data.isBefore(corte)
                }
                .forEach { nome ->
                    when {
                        nome.startsWith("pct_") || nome.startsWith("votos_") ->
                            prefs.remove(intPreferencesKey(nome))
                        else ->
                            prefs.remove(stringPreferencesKey(nome))
                    }
                }
        }
    }

    // ---- Metadados de atualização e config remota ----

    suspend fun ultimaChecagemUpdateMs(): Long =
        context.dataStore.data.first()[Keys.UPDATE_CHECADO_EM] ?: 0L

    suspend fun registrarChecagemUpdate(instanteMs: Long) = context.dataStore.edit {
        it[Keys.UPDATE_CHECADO_EM] = instanteMs
    }

    suspend fun salvarRemoteConfig(bannerAviso: String?, minSupportedVersion: String?, precos: Map<String, Double>) {
        context.dataStore.edit { prefs ->
            if (bannerAviso.isNullOrBlank()) prefs.remove(Keys.REMOTE_BANNER)
            else prefs[Keys.REMOTE_BANNER] = bannerAviso
            if (minSupportedVersion.isNullOrBlank()) prefs.remove(Keys.REMOTE_MIN_VERSION)
            else prefs[Keys.REMOTE_MIN_VERSION] = minSupportedVersion
            precos.forEach { (categoria, valor) ->
                prefs[floatPreferencesKey("preco_remoto_$categoria")] = valor.toFloat()
            }
        }
    }

    suspend fun bannerAvisoRemoto(): String? =
        context.dataStore.data.first()[Keys.REMOTE_BANNER]

    suspend fun precoRemoto(categoria: CategoriaRefeicao): Double? =
        context.dataStore.data.first()[floatPreferencesKey("preco_remoto_${categoria.name}")]?.toDouble()

    private fun parseMeuVoto(valor: String?): Boolean? = when (valor) {
        "UP" -> true
        "DOWN" -> false
        else -> null
    }

    private fun dataDaChaveMeal(chave: String): LocalDate? {
        val mealId = chave
            .removePrefix("meuVoto_")
            .removePrefix("pend_voto_")
            .removePrefix("pct_")
            .removePrefix("votos_")
        return runCatching { LocalDate.parse(mealId.substringBefore('|')) }.getOrNull()
    }
}
