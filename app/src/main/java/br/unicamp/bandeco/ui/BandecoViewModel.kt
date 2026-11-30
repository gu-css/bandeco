package br.unicamp.bandeco.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.unicamp.bandeco.BandecoApplication
import br.unicamp.bandeco.BuildConfig
import br.unicamp.bandeco.core.datastore.Configuracoes
import br.unicamp.bandeco.core.datastore.ConfiguracoesRepository
import br.unicamp.bandeco.core.update.GitHubReleaseUpdater
import br.unicamp.bandeco.core.util.FORMATO_HORA
import br.unicamp.bandeco.core.util.NivelLotacao
import br.unicamp.bandeco.core.util.TextoCardapio
import br.unicamp.bandeco.core.util.ZONA_UNICAMP
import br.unicamp.bandeco.core.util.classificarLotacao
import br.unicamp.bandeco.core.util.imagemCongelada
import br.unicamp.bandeco.core.util.parseLastUpdate
import br.unicamp.bandeco.data.repository.Camera
import br.unicamp.bandeco.data.repository.CameraRepository
import br.unicamp.bandeco.data.repository.CameraResult
import br.unicamp.bandeco.data.repository.CardRepository
import br.unicamp.bandeco.data.repository.Cardapio
import br.unicamp.bandeco.data.repository.MenuRepository
import br.unicamp.bandeco.data.repository.MenuResult
import br.unicamp.bandeco.data.repository.RatingRepository
import br.unicamp.bandeco.data.repository.SaldoResult
import br.unicamp.bandeco.data.worker.VotoSyncWorker
import br.unicamp.bandeco.domain.menu.focarRefeicao
import br.unicamp.bandeco.domain.model.Cartao
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.MediaVoto
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.ReleaseUpdate
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.TemaApp
import br.unicamp.bandeco.domain.model.horariosDoPeriodo
import br.unicamp.bandeco.domain.rating.VotoJanela
import br.unicamp.bandeco.domain.saldo.SaldoAvisoPolicy
import br.unicamp.bandeco.ui.home.CameraSnapshotUi
import br.unicamp.bandeco.ui.home.CartaoPillState
import br.unicamp.bandeco.ui.home.DayChipUi
import br.unicamp.bandeco.ui.home.HomeUiState
import br.unicamp.bandeco.ui.home.QueueHoursRowUi
import br.unicamp.bandeco.ui.home.QueueSheetUiState
import br.unicamp.bandeco.ui.home.RaLoginUiState
import br.unicamp.bandeco.ui.home.RaPassUiState
import br.unicamp.bandeco.ui.home.RestaurantQueueCardUi
import br.unicamp.bandeco.ui.home.RestaurantQueueSummary
import br.unicamp.bandeco.ui.settings.SettingsUiState
import br.unicamp.bandeco.ui.widget.BandecoGlanceWidget
import br.unicamp.bandeco.ui.widget.BandecoGlanceWidgetReceiver
import br.unicamp.bandeco.ui.widget.BandecoWidgetBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

@HiltViewModel
class BandecoViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val menuRepository: MenuRepository,
    private val cameraRepository: CameraRepository,
    private val cardRepository: CardRepository,
    private val ratingRepository: RatingRepository,
    private val configuracoesRepository: ConfiguracoesRepository,
    okHttpClient: OkHttpClient,
) : ViewModel() {

    private val releaseUpdater = GitHubReleaseUpdater(client = okHttpClient)
    private var cardapioAtual: Cardapio? = null
    private var cartaoAtual: Cartao? = null
    private var cartaoAtualizadoEm: Long? = null
    private var configAtual: Configuracoes = Configuracoes()
    private var precosRemotos: Map<CategoriaRefeicao, Double> = emptyMap()
    private var bannerAvisoAtual: String? = null
    private var bannerUpdateDispensado: Boolean = false
    private var mediaJob: Job? = null
    private var detalhesFilaJob: Job? = null

    val configuracoes: StateFlow<Configuracoes?> = configuracoesRepository.configuracoes
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _homeState = MutableStateFlow(HomeUiState(isLoading = true))
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _releaseUpdate = MutableStateFlow<ReleaseUpdate?>(null)
    val releaseUpdate: StateFlow<ReleaseUpdate?> = _releaseUpdate.asStateFlow()

    private val _checandoUpdate = MutableStateFlow(false)
    val checandoUpdate: StateFlow<Boolean> = _checandoUpdate.asStateFlow()

    private val _widgetFixado = MutableStateFlow(false)
    val widgetFixado: StateFlow<Boolean> = _widgetFixado.asStateFlow()

    private val _cartaoConectado = MutableStateFlow(false)
    val cartaoConectado: StateFlow<Boolean> = _cartaoConectado.asStateFlow()

    val settingsState: StateFlow<SettingsUiState> = combine(configuracoes.filterNotNull(), _releaseUpdate) { cfg, update ->
        SettingsUiState(
            dieta = cfg.conteudoExibicao,
            categoria = cfg.categoriaRefeicao,
            tema = cfg.tema,
            avisosAlergia = cfg.mostrarAlergias,
            barraAvaliacao = cfg.avaliarRefeicoes,
            coresPapelDeParede = cfg.usarCoresDoSistema,
            avisoAlmocoAtivo = cfg.notificarAlmoco,
            horarioAlmoco = parseHorario(cfg.horaAlmoco, LocalTime.of(10, 0)),
            avisoJantarAtivo = cfg.notificarJanta,
            horarioJantar = parseHorario(cfg.horaJanta, LocalTime.of(17, 0)),
            atualizacaoDisponivelTag = update?.tagName,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    init {
        viewModelScope.launch {
            configuracoes.filterNotNull().collect { cfg ->
                configAtual = cfg
                reconstruirEstadoHome()
            }
        }
        viewModelScope.launch { carregarInicial() }
        viewModelScope.launch { checarAtualizacao(force = false) }
        viewModelScope.launch {
            carregarPrecosRemotosDoCache()
            if (ratingRepository.carregarRemoteConfig() != null) {
                carregarPrecosRemotosDoCache()
            }
        }
    }

    private suspend fun carregarInicial() {
        val temCredencial = cardRepository.temCredencial()
        _cartaoConectado.value = temCredencial
        if (temCredencial) {
            cardRepository.saldoEmCache()?.let { (cartao, em) ->
                cartaoAtual = cartao
                cartaoAtualizadoEm = em
            }
        } else {
            cartaoAtual = null
            cartaoAtualizadoEm = null
            cardRepository.sair()
        }

        menuRepository.carregarCache()?.let { cache ->
            cardapioAtual = cache
            selecionarFocoInicial(cache)
            reconstruirEstadoHome()
        }

        coroutineScope {
            launch { atualizarCardapio(silencioso = cardapioAtual != null) }
            launch { atualizarFilasResumo() }
            if (temCredencial) {
                launch { atualizarSaldo(silencioso = cartaoAtual != null) }
            }
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            _homeState.update { it.copy(isRefreshing = true) }
            try {
                coroutineScope {
                    launch { atualizarCardapio(silencioso = true) }
                    launch { atualizarFilasResumo() }
                    if (_cartaoConectado.value) {
                        launch { atualizarSaldo(silencioso = true) }
                    }
                }
            } finally {
                _homeState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    fun onSelectDay(data: LocalDate) {
        _homeState.update { it.copy(dataSelecionada = data, votoResumo = null) }
        reconstruirEstadoHome()
        carregarMediaDaRefeicaoAtual()
    }

    fun onSelectPeriodo(periodo: PeriodoRefeicao) {
        _homeState.update { it.copy(periodoSelecionado = periodo, votoResumo = null) }
        reconstruirEstadoHome()
        carregarMediaDaRefeicaoAtual()
    }

    fun onVote(gostou: Boolean) {
        executarAcaoVoto(
            acaoLocal = { mealId -> ratingRepository.votarLocal(mealId, gostou) },
            acaoRemota = { mealId -> ratingRepository.enviarVotoRemoto(mealId, gostou) },
        )
    }

    fun onUndoVote() {
        executarAcaoVoto(
            acaoLocal = ratingRepository::desfazerLocal,
            acaoRemota = ratingRepository::removerVotoRemoto,
        )
    }

    private fun executarAcaoVoto(
        acaoLocal: suspend (String) -> MediaVoto?,
        acaoRemota: suspend (String) -> Result<MediaVoto?>,
    ) {
        val state = _homeState.value
        val mealId = VotoJanela.mealId(state.dataSelecionada, state.periodoSelecionado)
        mediaJob?.cancel()
        viewModelScope.launch {
            val otimista = acaoLocal(mealId)
            atualizarVotoSeMesmaRefeicao(mealId, otimista)
            val remoto = acaoRemota(mealId)
            remoto.getOrNull()?.let { confirmado ->
                atualizarVotoSeMesmaRefeicao(mealId, confirmado)
            }
            if (remoto.isFailure) {
                VotoSyncWorker.enfileirar(appContext, mealId)
            }
            atualizarWidgets()
        }
    }

    // ---- Filas e Câmeras ----

    fun onSelectQueueRestaurant(restaurante: Restaurante) {
        _homeState.update {
            it.copy(
                queueSheetState = it.queueSheetState.copy(
                    selectedRestaurante = restaurante,
                    selectedRuCameraIndex = 0,
                    curva = null,
                ),
            )
        }
        carregarDetalhesFila(restaurante, cameraIndex = 0)
    }

    fun onSelectRuCamera(index: Int) {
        _homeState.update {
            it.copy(queueSheetState = it.queueSheetState.copy(selectedRuCameraIndex = index))
        }
        carregarDetalhesFila(Restaurante.RU, cameraIndex = index)
    }

    fun onRefreshQueues() {
        detalhesFilaJob?.cancel()
        viewModelScope.launch {
            _homeState.update {
                it.copy(queueSheetState = it.queueSheetState.copy(isRefreshing = true))
            }
            try {
                coroutineScope {
                    launch { atualizarFilasResumo(forcarCameras = true) }
                    val sheet = _homeState.value.queueSheetState
                    launch { fetchDetalhesFila(sheet.selectedRestaurante, sheet.selectedRuCameraIndex) }
                }
            } finally {
                _homeState.update {
                    it.copy(queueSheetState = it.queueSheetState.copy(isRefreshing = false))
                }
            }
        }
    }

    private fun estaNaJanelaDeFilas(): Boolean {
        val hoje = LocalDate.now(ZONA_UNICAMP)
        val agora = LocalTime.now(ZONA_UNICAMP)
        val noAlmoco = !agora.isBefore(LocalTime.of(10, 0)) && !agora.isAfter(LocalTime.of(14, 30))
        if (noAlmoco) return true
        val noJantar = !agora.isBefore(LocalTime.of(17, 0)) && !agora.isAfter(LocalTime.of(20, 15))
        if (!noJantar) return false
        if (hoje.dayOfWeek != DayOfWeek.SUNDAY) return true
        val diaHoje = cardapioAtual?.dias?.firstOrNull { it.data == hoje }
        return diaHoje?.refeicoes.orEmpty().any {
            it.tipo.periodo == PeriodoRefeicao.JANTAR && it.pratoPrincipal.isNotBlank()
        }
    }

    private suspend fun atualizarFilasResumo(forcarCameras: Boolean = false) = coroutineScope {
        val hojeData = LocalDate.now(ZONA_UNICAMP)
        val diaHoje = cardapioAtual?.dias?.firstOrNull { it.data == hojeData }
        val abertosBase = diaHoje?.restaurantesAbertos ?: Restaurante.entries.toSet()
        val domingoSemJantarAgora = hojeData.dayOfWeek == DayOfWeek.SUNDAY &&
            !LocalTime.now(ZONA_UNICAMP).isBefore(LocalTime.of(14, 30)) &&
            diaHoje?.refeicoes.orEmpty().none { it.tipo.periodo == PeriodoRefeicao.JANTAR && it.pratoPrincipal.isNotBlank() }
        val emJanelaAtiva = forcarCameras || estaNaJanelaDeFilas()
        val abertosHoje = if (domingoSemJantarAgora || !emJanelaAtiva) emptySet() else abertosBase

        val resultados = Restaurante.entries.map { rest ->
            async {
                val fechado = rest !in abertosHoje
                if (fechado) {
                    RestaurantQueueSummary(rest, NivelLotacao.FECHADO, pessoas = null, fechado = true)
                } else {
                    val camId = Camera.doRestaurante(rest).first().id
                    val pessoas = cameraRepository.contagem(camId)
                    RestaurantQueueSummary(
                        restaurante = rest,
                        nivel = mapearLotacao(pessoas),
                        pessoas = pessoas,
                        fechado = false,
                    )
                }
            }
        }.awaitAll()

        val horariosTabela = montarTabelaHorarios()
        val cards = resultados.map { item ->
            val h = horariosTabela.firstOrNull { it.restaurante == item.restaurante }
            val resumoHorario = if (item.fechado) "Fechado hoje" else listOf(h?.almoco, h?.jantar)
                .filterNotNull()
                .filter { it.isNotBlank() && it != "—" }
                .joinToString(" · ")
            RestaurantQueueCardUi(
                restaurante = item.restaurante,
                nivel = item.nivel,
                pessoas = item.pessoas,
                fechado = item.fechado,
                horarioFuncionamento = resumoHorario,
            )
        }

        _homeState.update { current ->
            current.copy(
                filasResumo = resultados,
                fimDeSemanaSomenteRs = abertosBase == setOf(Restaurante.RS),
                queueSheetState = current.queueSheetState.copy(
                    restaurants = cards,
                    horariosTabela = horariosTabela,
                ),
            )
        }

        val sheet = _homeState.value.queueSheetState
        if (sheet.camera.imageJpgBytes == null && !sheet.camera.isLoading) {
            carregarDetalhesFila(sheet.selectedRestaurante, sheet.selectedRuCameraIndex)
        }
    }

    private fun carregarDetalhesFila(restaurante: Restaurante, cameraIndex: Int) {
        detalhesFilaJob?.cancel()
        detalhesFilaJob = viewModelScope.launch {
            fetchDetalhesFila(restaurante, cameraIndex)
        }
    }

    private suspend fun fetchDetalhesFila(restaurante: Restaurante, cameraIndex: Int) = coroutineScope {
        _homeState.update {
            it.copy(
                queueSheetState = it.queueSheetState.copy(
                    camera = it.queueSheetState.camera.copy(isLoading = true, hasError = false),
                ),
            )
        }

        val cams = Camera.doRestaurante(restaurante)
        val camId = cams.getOrElse(cameraIndex) { cams.first() }.id
        val diaSemana = LocalDate.now(ZONA_UNICAMP).dayOfWeek.value

        val cameraDeferred = async { cameraRepository.carregar(camId) }
        val curvaDeferred = async { cameraRepository.carregarCurva(restaurante, diaSemana) }

        val cameraRes = cameraDeferred.await()
        val curva = curvaDeferred.await()

        val snapshot = when (cameraRes) {
            is CameraResult.Ok -> {
                val cam = cameraRes.camera
                val horaLabel = parseLastUpdate(cam.atualizadoEm)?.toLocalTime()?.format(FORMATO_HORA)
                CameraSnapshotUi(
                    pessoas = cam.numeroDePessoas,
                    nivel = mapearLotacao(cam.numeroDePessoas),
                    imageJpgBytes = cam.imagemJpeg,
                    lastUpdateLabel = horaLabel,
                    isStale = imagemCongelada(cam.atualizadoEm),
                    isLoading = false,
                    hasError = false,
                )
            }
            CameraResult.Falha -> CameraSnapshotUi(
                isLoading = false,
                hasError = true,
            )
        }

        _homeState.update {
            val atual = it.queueSheetState
            if (atual.selectedRestaurante == restaurante && atual.selectedRuCameraIndex == cameraIndex) {
                it.copy(
                    queueSheetState = atual.copy(
                        camera = snapshot,
                        curva = curva,
                    ),
                )
            } else {
                it
            }
        }
    }

    // ---- Cartão RA ----

    fun onRaInputChange(valor: String) {
        _homeState.update {
            it.copy(raLoginState = it.raLoginState.copy(raInput = valor.filter(Char::isDigit).take(10), erro = null))
        }
    }

    fun onSenhaInputChange(valor: String) {
        _homeState.update {
            it.copy(raLoginState = it.raLoginState.copy(senhaInput = valor, erro = null))
        }
    }

    fun onSubmitRaLogin(onSuccess: (() -> Unit)? = null) {
        val login = _homeState.value.raLoginState
        if (login.raInput.isBlank() || login.senhaInput.isBlank()) {
            _homeState.update {
                it.copy(raLoginState = it.raLoginState.copy(erro = "Informe seu RA e senha."))
            }
            return
        }
        viewModelScope.launch {
            _homeState.update { it.copy(raLoginState = it.raLoginState.copy(isLoading = true, erro = null)) }
            when (val res = cardRepository.entrar(login.raInput, login.senhaInput)) {
                is SaldoResult.Sucesso -> {
                    cartaoAtual = res.cartao
                    cartaoAtualizadoEm = System.currentTimeMillis()
                    _cartaoConectado.value = true
                    _homeState.update { it.copy(raLoginState = RaLoginUiState()) }
                    reconstruirEstadoHome()
                    atualizarWidgets()
                    onSuccess?.invoke()
                }
                is SaldoResult.Erro -> {
                    _homeState.update {
                        it.copy(raLoginState = it.raLoginState.copy(isLoading = false, erro = res.mensagem))
                    }
                }
                SaldoResult.SemCredencial -> {
                    _homeState.update {
                        it.copy(raLoginState = it.raLoginState.copy(isLoading = false, erro = "Credenciais inválidas."))
                    }
                }
            }
        }
    }

    fun onRefreshBalance() {
        viewModelScope.launch { atualizarSaldo(silencioso = false) }
    }

    fun onLogoutRa() {
        viewModelScope.launch {
            cardRepository.sair()
            cartaoAtual = null
            cartaoAtualizadoEm = null
            _cartaoConectado.value = false
            reconstruirEstadoHome()
            atualizarWidgets()
        }
    }

    fun onOpenCarteirinha() {
        val intent = appContext.packageManager.getLaunchIntentForPackage("br.unicamp.carteirinha")
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return
        runCatching { appContext.startActivity(intent) }
    }

    // ---- Preferências, Onboarding e Atualização ----

    fun onSelectDieta(dieta: ConteudoExibicao) {
        viewModelScope.launch {
            configuracoesRepository.definirConteudoExibicao(dieta)
            atualizarWidgets()
        }
    }

    fun onSelectCategoria(categoria: CategoriaRefeicao) {
        viewModelScope.launch {
            configuracoesRepository.definirCategoriaRefeicao(categoria)
            atualizarWidgets()
        }
    }

    fun onSelectTema(tema: TemaApp) {
        viewModelScope.launch { configuracoesRepository.definirTema(tema) }
    }

    fun onToggleAvisosAlergia(mostrar: Boolean) {
        viewModelScope.launch { configuracoesRepository.definirMostrarAlergias(mostrar) }
    }

    fun onToggleBarraAvaliacao(ativo: Boolean) {
        viewModelScope.launch {
            configuracoesRepository.definirAvaliarRefeicoes(ativo)
            atualizarWidgets()
        }
    }

    fun onToggleCoresPapelDeParede(usar: Boolean) {
        viewModelScope.launch {
            configuracoesRepository.definirUsarCoresDoSistema(usar)
            atualizarWidgets()
        }
    }

    fun onToggleHideBalance() {
        viewModelScope.launch {
            configuracoesRepository.definirOcultarSaldo(!configAtual.ocultarSaldo)
            atualizarWidgets()
        }
    }

    fun onToggleLowBalanceAlert(ativo: Boolean) {
        viewModelScope.launch { configuracoesRepository.definirAvisarSaldoBaixo(ativo) }
    }

    fun onToggleAvisoAlmoco(ativo: Boolean) {
        viewModelScope.launch {
            configuracoesRepository.definirNotificarAlmoco(ativo)
            agendarNotificacaoAtualizada(PeriodoRefeicao.ALMOCO)
        }
    }

    fun onHorarioAlmocoChanged(horario: LocalTime) {
        val texto = horario.format(FORMATO_HORA)
        viewModelScope.launch {
            configuracoesRepository.definirHoraAlmoco(texto)
            agendarNotificacaoAtualizada(PeriodoRefeicao.ALMOCO)
        }
    }

    fun onToggleAvisoJantar(ativo: Boolean) {
        viewModelScope.launch {
            configuracoesRepository.definirNotificarJanta(ativo)
            agendarNotificacaoAtualizada(PeriodoRefeicao.JANTAR)
        }
    }

    fun onHorarioJantarChanged(horario: LocalTime) {
        val texto = horario.format(FORMATO_HORA)
        viewModelScope.launch {
            configuracoesRepository.definirHoraJanta(texto)
            agendarNotificacaoAtualizada(PeriodoRefeicao.JANTAR)
        }
    }

    private suspend fun agendarNotificacaoAtualizada(periodo: PeriodoRefeicao) {
        val cfg = configuracoesRepository.atuais()
        val (ativo, hora) = if (periodo == PeriodoRefeicao.ALMOCO) {
            cfg.notificarAlmoco to cfg.horaAlmoco
        } else {
            cfg.notificarJanta to cfg.horaJanta
        }
        BandecoApplication.agendarNotificacao(appContext, periodo, ativo, hora)
    }

    fun onRequestPinWidget() {
        val manager = AppWidgetManager.getInstance(appContext)
        val provider = ComponentName(appContext, BandecoGlanceWidgetReceiver::class.java)
        if (manager.isRequestPinAppWidgetSupported) {
            val ok = runCatching { manager.requestPinAppWidget(provider, null, null) }.getOrDefault(false)
            if (ok) _widgetFixado.value = true
        }
    }

    fun onConcluirOnboarding() {
        viewModelScope.launch { configuracoesRepository.concluirOnboarding() }
    }

    fun onCheckUpdates() {
        viewModelScope.launch { checarAtualizacao(force = true) }
    }

    fun onDownloadAndInstall(release: ReleaseUpdate) {
        viewModelScope.launch {
            runCatching { releaseUpdater.downloadAndInstall(appContext, release) }
        }
    }

    fun onDismissUpdateBanner() {
        bannerUpdateDispensado = true
        reconstruirEstadoHome()
    }

    // ---- Helpers internos ----

    private suspend fun atualizarCardapio(silencioso: Boolean) {
        if (!silencioso) _homeState.update { it.copy(isLoading = true, mensagemErro = null) }
        when (val res = menuRepository.carregar()) {
            is MenuResult.Ok -> {
                val primeiroCarregamento = cardapioAtual == null
                cardapioAtual = res.cardapio
                if (primeiroCarregamento) selecionarFocoInicial(res.cardapio)
                _homeState.update { it.copy(isLoading = false, mensagemErro = null) }
                reconstruirEstadoHome()
                carregarMediaDaRefeicaoAtual()
                atualizarWidgets()
            }
            MenuResult.Indisponivel -> {
                _homeState.update {
                    it.copy(
                        isLoading = false,
                        mensagemErro = "Cardápio indisponível no momento",
                    )
                }
            }
        }
    }

    private suspend fun atualizarSaldo(silencioso: Boolean) {
        if (!silencioso) {
            _homeState.update { it.copy(raPassState = it.raPassState.copy(isRefreshing = true, erroAtualizacao = null)) }
        }
        when (val res = cardRepository.consultarSaldo()) {
            is SaldoResult.Sucesso -> {
                cartaoAtual = res.cartao
                cartaoAtualizadoEm = System.currentTimeMillis()
                _cartaoConectado.value = true
                _homeState.update { it.copy(raPassState = it.raPassState.copy(isRefreshing = false, erroAtualizacao = null)) }
                reconstruirEstadoHome()
                atualizarWidgets()
            }
            is SaldoResult.Erro -> {
                _homeState.update {
                    it.copy(
                        raPassState = it.raPassState.copy(
                            isRefreshing = false,
                            erroAtualizacao = if (silencioso) null else res.mensagem,
                        ),
                    )
                }
            }
            SaldoResult.SemCredencial -> {
                cartaoAtual = null
                cartaoAtualizadoEm = null
                _cartaoConectado.value = false
                cardRepository.sair()
                _homeState.update { it.copy(raPassState = it.raPassState.copy(isRefreshing = false)) }
                reconstruirEstadoHome()
                atualizarWidgets()
            }
        }
    }

    private suspend fun checarAtualizacao(force: Boolean) {
        _checandoUpdate.value = true
        val encontrada = releaseUpdater.checkForUpdate(
            context = appContext,
            currentVersion = BuildConfig.VERSION_NAME,
            force = force,
        )
        if (encontrada != null) {
            _releaseUpdate.value = encontrada
            bannerUpdateDispensado = false
            reconstruirEstadoHome()
        }
        _checandoUpdate.value = false
    }

    private fun selecionarFocoInicial(cardapio: Cardapio) {
        val hoje = LocalDate.now(ZONA_UNICAMP)
        val foco = focarRefeicao(
            dias = cardapio.dias,
            horariosPorRestaurante = cardapio.horariosPorRestaurante,
            dataAtual = hoje,
            horaAtual = LocalTime.now(ZONA_UNICAMP),
        )
        val dataAlvo = foco?.data ?: cardapio.dias.firstOrNull()?.data ?: hoje
        val periodoAlvo = foco?.periodo ?: PeriodoRefeicao.ALMOCO
        _homeState.update {
            it.copy(
                dataSelecionada = dataAlvo,
                periodoSelecionado = periodoAlvo,
            )
        }
    }

    private fun carregarMediaDaRefeicaoAtual() {
        val state = _homeState.value
        val mealId = VotoJanela.mealId(state.dataSelecionada, state.periodoSelecionado)
        mediaJob?.cancel()
        mediaJob = viewModelScope.launch {
            val media = ratingRepository.media(mealId)
            atualizarVotoSeMesmaRefeicao(mealId, media)
        }
    }

    private fun atualizarVotoSeMesmaRefeicao(mealId: String, resumo: MediaVoto?) {
        _homeState.update { atual ->
            if (VotoJanela.mealId(atual.dataSelecionada, atual.periodoSelecionado) == mealId) {
                atual.copy(votoResumo = resumo)
            } else {
                atual
            }
        }
    }

    private suspend fun atualizarWidgets() {
        BandecoWidgetBridge.notifyDataChanged()
        runCatching { BandecoGlanceWidget().updateAll(appContext) }
    }

    private fun reconstruirEstadoHome() {
        val cardapio = cardapioAtual
        val cfg = configAtual
        val state = _homeState.value
        val hoje = LocalDate.now(ZONA_UNICAMP)

        val diasChips = cardapio?.dias.orEmpty().map { dia ->
            DayChipUi(
                data = dia.data,
                titulo = formatarChipDia(dia.data, hoje),
                isHoje = dia.data == hoje,
            )
        }

        val dataSel = state.dataSelecionada
        val diaSel = cardapio?.dias?.firstOrNull { it.data == dataSel }
            ?: cardapio?.dias?.firstOrNull()
        val periodoSel = state.periodoSelecionado
        val refeicoesDoPeriodo = diaSel?.refeicoes.orEmpty().filter { it.tipo.periodo == periodoSel }

        val temJantarNoDia = diaSel?.refeicoes.orEmpty().any {
            it.tipo.periodo == PeriodoRefeicao.JANTAR && it.pratoPrincipal.isNotBlank()
        }
        val ehDomingo = (diaSel?.data ?: dataSel).dayOfWeek == DayOfWeek.SUNDAY
        val jantarNaoServido = diaSel != null && !temJantarNoDia && ehDomingo
        val jantarNaoDivulgado = diaSel != null && !temJantarNoDia && !ehDomingo

        val horarios = cardapio?.let { horariosDoPeriodo(diaSel, it.horariosPorRestaurante, periodoSel) }.orEmpty()
        val avisoSomenteRs = diaSel != null && diaSel.restaurantesAbertos == setOf(Restaurante.RS)

        val alergenos = refeicoesDoPeriodo
            .map { TextoCardapio.limparAviso(it.obs) }
            .flatMap { it.lines() }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val janelaAtiva = if (cardapio != null && diaSel != null && diaSel.data == hoje) {
            VotoJanela.janelaAtiva(LocalTime.now(ZONA_UNICAMP), diaSel, cardapio.horariosPorRestaurante)
        } else {
            null
        }
        val janelaVotoAberta = janelaAtiva != null && janelaAtiva.periodo == periodoSel

        val precoAtual = precosRemotos[cfg.categoriaRefeicao]
        val cartao = cartaoAtual
        val pill = when {
            cartao == null -> CartaoPillState.Desconectado
            cfg.categoriaRefeicao == CategoriaRefeicao.BOLSISTA -> CartaoPillState.Bolsista
            else -> CartaoPillState.Saldo(
                saldo = cartao.saldo,
                refeicoesRestantes = SaldoAvisoPolicy.refeicoesRestantes(
                    saldo = cartao.saldo,
                    categoria = cfg.categoriaRefeicao,
                    precoOverride = precoAtual,
                ).coerceAtLeast(0),
                oculto = cfg.ocultarSaldo,
            )
        }

        val raPass = state.raPassState.copy(
            matricula = cartao?.matricula.orEmpty(),
            saldo = cartao?.saldo ?: 0.0,
            categoria = cfg.categoriaRefeicao,
            precoRefeicaoOverride = precoAtual,
            precosRemotos = precosRemotos,
            ocultarSaldo = cfg.ocultarSaldo,
            alertaSaldoBaixo = cfg.avisarSaldoBaixo,
            ultimaAtualizacao = cartaoAtualizadoEm?.let { formatarTimestamp(it) },
        )

        _homeState.update {
            it.copy(
                diasDisponiveis = diasChips,
                dataSelecionada = diaSel?.data ?: dataSel,
                diaCardapio = diaSel,
                conteudoExibicao = cfg.conteudoExibicao,
                mostrarAlergias = cfg.mostrarAlergias,
                mostrarAvaliacao = cfg.avaliarRefeicoes,
                bannerAviso = bannerAvisoAtual,
                atualizacaoDisponivel = _releaseUpdate.value.takeUnless { bannerUpdateDispensado },
                horariosPeriodo = horarios,
                jantarNaoServido = jantarNaoServido,
                jantarNaoDivulgado = jantarNaoDivulgado,
                avisoSomenteRs = avisoSomenteRs,
                alergenosSanitizados = alergenos,
                cartaoPill = pill,
                janelaVotoAberta = janelaVotoAberta,
                raPassState = raPass,
            )
        }
    }

    private fun montarTabelaHorarios(): List<QueueHoursRowUi> {
        val cardapio = cardapioAtual ?: return emptyList()
        val hojeData = LocalDate.now(ZONA_UNICAMP)
        val hoje = cardapio.dias.firstOrNull { it.data == hojeData }
        val abertos = hoje?.restaurantesAbertos ?: Restaurante.entries.toSet()
        val temJantar = hoje?.refeicoes?.any {
            it.tipo.periodo == PeriodoRefeicao.JANTAR && it.pratoPrincipal.isNotBlank()
        } ?: (hojeData.dayOfWeek != DayOfWeek.SUNDAY)
        return Restaurante.entries.map { rest ->
            val mapa = cardapio.horariosPorRestaurante[rest].orEmpty()
            QueueHoursRowUi(
                restaurante = rest,
                almoco = hoje?.horariosDoObs?.get(PeriodoRefeicao.ALMOCO) ?: mapa[PeriodoRefeicao.ALMOCO] ?: "—",
                jantar = if (!temJantar) "—" else hoje?.horariosDoObs?.get(PeriodoRefeicao.JANTAR) ?: mapa[PeriodoRefeicao.JANTAR] ?: "—",
                fechadoHoje = rest !in abertos,
            )
        }
    }

    private suspend fun carregarPrecosRemotosDoCache() {
        val mapa = buildMap {
            for (cat in CategoriaRefeicao.entries) {
                configuracoesRepository.precoRemoto(cat)?.let { put(cat, it) }
            }
        }
        val banner = configuracoesRepository.bannerAvisoRemoto()?.takeIf { it.isNotBlank() }
        if (mapa != precosRemotos || banner != bannerAvisoAtual) {
            precosRemotos = mapa
            bannerAvisoAtual = banner
            reconstruirEstadoHome()
        }
    }

    private fun mapearLotacao(pessoas: Int?): NivelLotacao =
        classificarLotacao(pessoas) ?: NivelLotacao.INDISPONIVEL

    private fun formatarChipDia(data: LocalDate, hoje: LocalDate): String = when (data) {
        hoje -> "Hoje"
        hoje.plusDays(1) -> "Amanhã"
        else -> data.format(CHIP_DATE_FORMATTER)
            .replaceFirstChar { it.uppercase(PT_BR) }
            .replace(".", "")
    }

    private fun formatarTimestamp(epochMs: Long): String =
        Instant.ofEpochMilli(epochMs)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(FORMATO_HORA)

    private fun parseHorario(valor: String, padrao: LocalTime): LocalTime =
        runCatching { LocalTime.parse(valor, FORMATO_HORA) }.getOrDefault(padrao)

    companion object {
        private val PT_BR = Locale.forLanguageTag("pt-BR")
        private val CHIP_DATE_FORMATTER = DateTimeFormatter.ofPattern("EEE, dd", PT_BR)
    }
}
