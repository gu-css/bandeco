package br.unicamp.bandeco

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import br.unicamp.bandeco.core.notifications.Notificacoes
import br.unicamp.bandeco.core.util.FORMATO_HORA
import br.unicamp.bandeco.core.util.RefeicaoTexto
import br.unicamp.bandeco.core.util.TextoCardapio
import br.unicamp.bandeco.core.util.ZONA_UNICAMP
import br.unicamp.bandeco.core.util.formatarSaldo
import br.unicamp.bandeco.data.repository.MenuResult
import br.unicamp.bandeco.data.repository.SaldoResult
import br.unicamp.bandeco.data.worker.MenuNotifierHandler
import br.unicamp.bandeco.data.worker.MenuNotifierWorker
import br.unicamp.bandeco.data.worker.SaldoSyncHandler
import br.unicamp.bandeco.data.worker.SaldoSyncWorker
import br.unicamp.bandeco.data.worker.VotoSyncHandler
import br.unicamp.bandeco.data.worker.VotoSyncWorker
import br.unicamp.bandeco.di.AppEntryPoint
import br.unicamp.bandeco.domain.menu.focarRefeicao
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.horariosDoPeriodo
import br.unicamp.bandeco.domain.rating.VotoJanela
import br.unicamp.bandeco.domain.saldo.SaldoAvisoPolicy
import br.unicamp.bandeco.domain.saldo.SaldoSyncPolicy
import br.unicamp.bandeco.ui.home.ShareCardapioHelper
import br.unicamp.bandeco.ui.widget.BandecoGlanceWidget
import br.unicamp.bandeco.ui.widget.BandecoWidgetBridge
import br.unicamp.bandeco.ui.widget.WidgetSnapshot
import br.unicamp.bandeco.ui.widget.WidgetSnapshotProvider
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class BandecoApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Notificacoes.criarCanais(this)

        val entryPoint = EntryPointAccessors.fromApplication(this, AppEntryPoint::class.java)
        configurarWidgetBridge(entryPoint)
        configurarNotificacoesEWorkers(entryPoint)

        SaldoSyncWorker.agendar(this)
        appScope.launch {
            val prefs = entryPoint.configuracoesRepository()
            prefs.limparVotosAntigos()
            val cfg = prefs.atuais()
            agendarNotificacao(
                context = this@BandecoApplication,
                periodo = PeriodoRefeicao.ALMOCO,
                ativo = cfg.notificarAlmoco,
                horaTexto = cfg.horaAlmoco,
                substituir = false,
            )
            agendarNotificacao(
                context = this@BandecoApplication,
                periodo = PeriodoRefeicao.JANTAR,
                ativo = cfg.notificarJanta,
                horaTexto = cfg.horaJanta,
                substituir = false,
            )
        }
    }

    private fun configurarWidgetBridge(entryPoint: AppEntryPoint) {
        BandecoWidgetBridge.snapshotProvider = WidgetSnapshotProvider { context ->
            val prefs = entryPoint.configuracoesRepository()
            val menuRepo = entryPoint.menuRepository()
            val cardRepo = entryPoint.cardRepository()
            val ratingRepo = entryPoint.ratingRepository()

            val cfg = prefs.atuais()
            val cardapio = menuRepo.carregarCache()
            val hoje = LocalDate.now(ZONA_UNICAMP)
            val agora = LocalTime.now(ZONA_UNICAMP)
            val foco = cardapio?.let { focarRefeicao(it.dias, it.horariosPorRestaurante, hoje, agora) }

            val periodo = foco?.periodo ?: PeriodoRefeicao.ALMOCO
            val dataFoco = foco?.data ?: hoje
            val diaFoco = cardapio?.dias?.firstOrNull { it.data == dataFoco }
            val mealId = VotoJanela.mealId(dataFoco, periodo)
            val media = ratingRepo.mediaCache(mealId)
            val meuVoto = prefs.meuVoto(mealId)

            val cabecalho = buildString {
                if (foco?.amanha == true) append("AMANHÃ · ")
                append(periodo.label.uppercase())
                when {
                    foco?.aberto == true && foco.fechaEm != null ->
                        append(" · ATÉ ${foco.fechaEm.format(FORMATO_HORA)}")
                    foco?.abreEm != null ->
                        append(" · ÀS ${foco.abreEm.format(FORMATO_HORA)}")
                }
            }

            val saldoCache = cardRepo.saldoEmCache()?.first
            val precoOverride = prefs.precoRemoto(cfg.categoriaRefeicao)
            val saldoTexto = when {
                saldoCache == null -> ""
                cfg.ocultarSaldo -> "R$ ••••"
                cfg.categoriaRefeicao == CategoriaRefeicao.BOLSISTA -> "Isento"
                else -> formatarSaldo(saldoCache.saldo)
            }
            val pilulaRefeicoes = when {
                saldoCache == null -> ""
                cfg.categoriaRefeicao == CategoriaRefeicao.BOLSISTA -> "Isento"
                cfg.ocultarSaldo -> "•• ref"
                else -> {
                    val refs = SaldoAvisoPolicy.refeicoesRestantes(
                        saldo = saldoCache.saldo,
                        categoria = cfg.categoriaRefeicao,
                        precoOverride = precoOverride,
                    ).coerceAtLeast(0)
                    "$refs ref"
                }
            }

            val trad = foco?.tradicional
            val veg = foco?.vegano
            val pratoTrad = TextoCardapio.paraCaixaNormal(trad?.pratoPrincipal).ifBlank { "Cardápio indisponível" }
            val pratoVeg = TextoCardapio.paraCaixaNormal(veg?.pratoPrincipal).ifBlank { pratoTrad }
            val base = trad ?: veg
            val acomp = listOf(base?.acompanhamento, base?.guarnicao, base?.salada)
                .map { TextoCardapio.paraCaixaNormal(it) }
                .filter { it.isNotBlank() }
                .joinToString(", ")

            val horarios = cardapio?.let { horariosDoPeriodo(diaFoco, it.horariosPorRestaurante, periodo) }.orEmpty()
            val textoCompartilhar = ShareCardapioHelper.formatarCardapioParaCompartilhar(
                data = dataFoco,
                periodo = periodo,
                tradicional = trad,
                vegano = veg,
                conteudoExibicao = cfg.conteudoExibicao,
                horarios = horarios,
            )

            val janelaAberta = cfg.avaliarRefeicoes &&
                dataFoco == hoje &&
                cardapio != null &&
                VotoJanela.janelaAtiva(agora, diaFoco, cardapio.horariosPorRestaurante)?.periodo == periodo

            WidgetSnapshot(
                mealId = mealId,
                periodoLabel = periodo.label.lowercase(),
                cabecalhoTemporal = cabecalho,
                pilulaRefeicoes = pilulaRefeicoes,
                saldoTexto = saldoTexto,
                notaTexto = media?.takeIf { it.votos > 0 }?.let { "${it.pctGostou}%" }.orEmpty(),
                pratoTradicional = pratoTrad,
                pratoVegano = pratoVeg,
                acompanhamentosLinha = acomp,
                sobremesa = TextoCardapio.paraCaixaNormal(base?.sobremesa),
                bebida = TextoCardapio.paraCaixaNormal(base?.bebida),
                textoCompartilhar = textoCompartilhar,
                podeVotar = janelaAberta,
                meuVoto = meuVoto,
                usarCoresDoSistema = cfg.usarCoresDoSistema,
            )
        }

        BandecoWidgetBridge.onVote = { context, mealId, gostou ->
            val ratingRepo = entryPoint.ratingRepository()
            ratingRepo.votarLocal(mealId, gostou)
            val envio = ratingRepo.enviarVotoRemoto(mealId, gostou)
            if (envio.isFailure) {
                VotoSyncWorker.enfileirar(context, mealId)
            }
            BandecoWidgetBridge.notifyDataChanged()
        }
    }

    private fun configurarNotificacoesEWorkers(entryPoint: AppEntryPoint) {
        MenuNotifierWorker.handler = MenuNotifierHandler { context, periodo, attempt ->
            val prefs = entryPoint.configuracoesRepository()
            val cfg = prefs.atuais()
            val ativo = if (periodo == PeriodoRefeicao.ALMOCO) cfg.notificarAlmoco else cfg.notificarJanta
            if (!ativo) return@MenuNotifierHandler ListenableWorker.Result.success()

            val horaTexto = if (periodo == PeriodoRefeicao.ALMOCO) cfg.horaAlmoco else cfg.horaJanta
            val resultado = entryPoint.menuRepository().carregar()
            val hoje = LocalDate.now(ZONA_UNICAMP)
            val cardapio = (resultado as? MenuResult.Ok)?.cardapio
            val dia = cardapio?.dias?.firstOrNull { it.data == hoje }

            val falhaTransitoria = resultado is MenuResult.Indisponivel ||
                (resultado is MenuResult.Ok && resultado.deCache && dia == null)
            val fimPeriodo = if (periodo == PeriodoRefeicao.ALMOCO) LocalTime.of(14, 0) else LocalTime.of(19, 45)
            if (falhaTransitoria && attempt < 3 && LocalTime.now(ZONA_UNICAMP).isBefore(fimPeriodo)) {
                return@MenuNotifierHandler ListenableWorker.Result.retry()
            }

            if (cardapio != null && dia != null) {
                val trad = dia.refeicoes.firstOrNull { it.tipo.periodo == periodo && !it.tipo.vegano }
                val veg = dia.refeicoes.firstOrNull { it.tipo.periodo == periodo && it.tipo.vegano }
                val linhas = RefeicaoTexto.linhas(trad, veg, cfg.conteudoExibicao)
                val resumo = RefeicaoTexto.resumoNotificacao(trad, veg, cfg.conteudoExibicao)
                if (linhas.isNotEmpty() && !resumo.isNullOrBlank()) {
                    val horarios = horariosDoPeriodo(dia, cardapio.horariosPorRestaurante, periodo)
                    val textoCompartilhar = ShareCardapioHelper.formatarCardapioParaCompartilhar(
                        data = hoje,
                        periodo = periodo,
                        tradicional = trad,
                        vegano = veg,
                        conteudoExibicao = cfg.conteudoExibicao,
                        horarios = horarios,
                    )

                    Notificacoes.notificarCardapio(
                        context = context,
                        titulo = "${periodo.label} de hoje no bandeco.",
                        resumoLinha = resumo,
                        textoCompleto = linhas.joinToString("\n"),
                        textoCompartilhar = textoCompartilhar,
                    )
                    BandecoWidgetBridge.notifyDataChanged()
                    runCatching { BandecoGlanceWidget().updateAll(context) }
                }
            }

            agendarNotificacao(
                context = context,
                periodo = periodo,
                ativo = true,
                horaTexto = horaTexto,
                proximoDia = true,
                policy = ExistingWorkPolicy.APPEND_OR_REPLACE,
            )
            ListenableWorker.Result.success()
        }

        SaldoSyncWorker.handler = SaldoSyncHandler { context ->
            val cardRepo = entryPoint.cardRepository()
            val prefs = entryPoint.configuracoesRepository()
            if (!cardRepo.temCredencial()) return@SaldoSyncHandler ListenableWorker.Result.success()

            when (val res = cardRepo.consultarSaldo()) {
                is SaldoResult.Sucesso -> {
                    val cfg = prefs.atuais()
                    val preco = prefs.precoRemoto(cfg.categoriaRefeicao) ?: cfg.categoriaRefeicao.precoRefeicao
                    if (cfg.avisarSaldoBaixo && cfg.categoriaRefeicao != CategoriaRefeicao.BOLSISTA) {
                        val menorNotificado = prefs.menorRefeicoesNotificada()
                        val nivel = SaldoAvisoPolicy.nivelParaNotificar(res.cartao.saldo, preco, menorNotificado)
                        if (nivel != null) {
                            val enviada = Notificacoes.notificarSaldoBaixo(
                                context = context,
                                saldoFormatado = formatarSaldo(res.cartao.saldo),
                                refeicoesRestantes = nivel,
                            )
                            if (enviada) {
                                prefs.definirMenorRefeicoesNotificada(nivel)
                            }
                        } else if (SaldoAvisoPolicy.refeicoesRestantes(res.cartao.saldo, preco) > SaldoAvisoPolicy.LIMITE_REFEICOES) {
                            prefs.definirMenorRefeicoesNotificada(null)
                        }
                    }
                    runCatching { BandecoGlanceWidget().updateAll(context) }
                    ListenableWorker.Result.success()
                }
                is SaldoResult.Erro -> {
                    if (res.deAutenticacao) {
                        val falhas = prefs.registrarFalhaAuth()
                        if (SaldoSyncPolicy.deveApagarLogin(falhas)) {
                            cardRepo.sair()
                        }
                    } else if (res.servidorRejeitou) {
                        prefs.registrarFalhaServidor()
                    }
                    ListenableWorker.Result.success()
                }
                SaldoResult.SemCredencial -> ListenableWorker.Result.success()
            }
        }

        VotoSyncWorker.handler = VotoSyncHandler { context, _ ->
            val ratingRepo = entryPoint.ratingRepository()
            val prefs = entryPoint.configuracoesRepository()
            ratingRepo.sincronizarPendentes()
            runCatching { BandecoGlanceWidget().updateAll(context) }
            if (prefs.votosPendentes().isEmpty()) {
                ListenableWorker.Result.success()
            } else {
                ListenableWorker.Result.retry()
            }
        }
    }

    companion object {
        fun agendarNotificacao(
            context: Context,
            periodo: PeriodoRefeicao,
            ativo: Boolean,
            horaTexto: String,
            substituir: Boolean = true,
            proximoDia: Boolean = false,
            policy: ExistingWorkPolicy? = null,
        ) {
            if (!ativo) {
                MenuNotifierWorker.cancelar(context, periodo)
                return
            }
            val horario = runCatching { LocalTime.parse(horaTexto, FORMATO_HORA) }.getOrNull()
                ?: if (periodo == PeriodoRefeicao.ALMOCO) LocalTime.of(10, 0) else LocalTime.of(17, 0)
            MenuNotifierWorker.agendarDiario(
                context = context,
                periodo = periodo,
                horario = horario,
                proximoDia = proximoDia,
                policy = policy ?: if (substituir) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            )
        }
    }
}
