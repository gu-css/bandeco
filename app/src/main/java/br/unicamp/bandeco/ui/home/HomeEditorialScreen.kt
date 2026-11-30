package br.unicamp.bandeco.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.unicamp.bandeco.core.util.NivelLotacao
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.ReleaseUpdate
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.TipoRefeicao
import br.unicamp.bandeco.ui.sheets.QueueCamerasSheetContent
import br.unicamp.bandeco.ui.sheets.RaLoginSheetContent
import br.unicamp.bandeco.ui.sheets.RaPassSheetContent
import br.unicamp.bandeco.ui.theme.BandecoIcons
import br.unicamp.bandeco.ui.theme.BandecoShapes
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeEditorialScreen(
    state: HomeUiState,
    onSelectDay: (LocalDate) -> Unit,
    onSelectPeriodo: (PeriodoRefeicao) -> Unit,
    onRefresh: () -> Unit,
    onSettingsClick: () -> Unit,
    onVote: (Boolean) -> Unit,
    onUndoVote: () -> Unit,
    onSelectQueueRestaurant: (Restaurante) -> Unit = {},
    onSelectRuCamera: (Int) -> Unit = {},
    onRefreshQueues: () -> Unit = {},
    onRefreshBalance: () -> Unit = {},
    onToggleHideBalance: () -> Unit = {},
    onSelectCategoria: (CategoriaRefeicao) -> Unit = {},
    onToggleLowBalanceAlert: (Boolean) -> Unit = {},
    onOpenCarteirinhaClick: () -> Unit = {},
    onLogoutRa: () -> Unit = {},
    onRaInputChange: (String) -> Unit = {},
    onSenhaInputChange: (String) -> Unit = {},
    onSubmitRaLogin: () -> Unit = {},
    onUpdateAppClick: (ReleaseUpdate) -> Unit = {},
    onDismissUpdateClick: () -> Unit = {},
    onShareCustom: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var activeSheet by remember { mutableStateOf<HomeSheetType?>(null) }

    val refeicoesDoPeriodo = remember(state.diaCardapio, state.periodoSelecionado) {
        state.diaCardapio?.refeicoes.orEmpty().filter { it.tipo.periodo == state.periodoSelecionado }
    }
    val tradicional = remember(refeicoesDoPeriodo) {
        refeicoesDoPeriodo.firstOrNull { !it.tipo.vegano }
            ?: refeicoesDoPeriodo.firstOrNull { it.tipo == TipoRefeicao.ALMOCO || it.tipo == TipoRefeicao.JANTAR }
    }
    val vegano = remember(refeicoesDoPeriodo) {
        refeicoesDoPeriodo.firstOrNull { it.tipo.vegano }
    }

    val temCardapioValido = (tradicional?.pratoPrincipal?.isNotBlank() == true) ||
        (vegano?.pratoPrincipal?.isNotBlank() == true)

    val showVoteControls = state.mostrarAvaliacao && state.janelaVotoAberta && temCardapioValido

    LaunchedEffect(state.cartaoPill) {
        if (activeSheet == HomeSheetType.RA_LOGIN && state.cartaoPill !is CartaoPillState.Desconectado) {
            activeSheet = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HomeTopBar(
                cartaoPill = state.cartaoPill,
                onCartaoClick = {
                    activeSheet = if (state.cartaoPill is CartaoPillState.Desconectado) {
                        HomeSheetType.RA_LOGIN
                    } else {
                        HomeSheetType.RA_PASS
                    }
                },
                onSettingsClick = onSettingsClick,
            )

            if (state.mostrarFilas) {
                LiveQueueStrip(
                    filasResumo = state.filasResumo,
                    fimDeSemanaSomenteRs = state.fimDeSemanaSomenteRs,
                    onClick = { activeSheet = HomeSheetType.QUEUE_CAMERAS },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (state.diasDisponiveis.isNotEmpty()) {
                DaySelectorRow(
                    dias = state.diasDisponiveis,
                    dataSelecionada = state.dataSelecionada,
                    onSelectDay = onSelectDay,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            PeriodSegmentedControl(
                periodoSelecionado = state.periodoSelecionado,
                jantarNaoServido = state.jantarNaoServido,
                onSelectPeriodo = onSelectPeriodo,
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(modifier = Modifier.height(8.dp))

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .navigationBarsPadding()
                        .padding(top = 4.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val release = state.atualizacaoDisponivel
                    if (release != null) {
                        Surface(
                            onClick = { onUpdateAppClick(release) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = BandecoShapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = BandecoIcons.systemUpdateOutlined,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Atualização ${release.tagName} disponível · Instalar",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = onDismissUpdateClick,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dispensar aviso",
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (!state.bannerAviso.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = BandecoShapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Text(
                                text = state.bannerAviso,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    MealContextHeader(
                        horariosPeriodo = state.horariosPeriodo,
                        avisoSomenteRs = state.avisoSomenteRs,
                        votoPct = state.votoResumo?.pctGostou,
                        votoCount = state.votoResumo?.votos ?: 0,
                    )

                    when {
                        state.periodoSelecionado == PeriodoRefeicao.JANTAR && state.jantarNaoServido -> {
                            EmptyMealStateCard(
                                titulo = "Jantar não servido",
                                descricao = "Aos domingos e feriados os restaurantes operam apenas no almoço.",
                                onRefresh = null,
                            )
                        }
                        state.periodoSelecionado == PeriodoRefeicao.JANTAR && state.jantarNaoDivulgado -> {
                            EmptyMealStateCard(
                                titulo = "Jantar ainda não divulgado pela Prefeitura",
                                descricao = "Assim que a Prefeitura publicar o cardápio do jantar, ele aparecerá aqui.",
                                onRefresh = onRefresh,
                            )
                        }
                        !temCardapioValido -> {
                            EmptyMealStateCard(
                                titulo = state.mensagemErro ?: "Cardápio indisponível",
                                descricao = "Puxe para baixo ou toque para tentar atualizar.",
                                onRefresh = onRefresh,
                            )
                        }
                        else -> {
                            SymmetricMainDishes(
                                tradicional = tradicional,
                                vegano = vegano,
                                conteudoExibicao = state.conteudoExibicao,
                            )
                            BentoSidesGrid(
                                tradicional = tradicional,
                                vegano = vegano,
                                conteudoExibicao = state.conteudoExibicao,
                                alergenos = state.alergenosSanitizados,
                                mostrarAlergias = state.mostrarAlergias,
                            )
                        }
                    }
                }
            }
        }

        if (temCardapioValido) {
            FloatingVoteToolbar(
                showVoteBar = showVoteControls,
                votoResumo = state.votoResumo,
                onVote = onVote,
                onUndoVote = onUndoVote,
                onShareClick = {
                    val texto = ShareCardapioHelper.formatarCardapioParaCompartilhar(
                        data = state.dataSelecionada,
                        periodo = state.periodoSelecionado,
                        tradicional = tradicional,
                        vegano = vegano,
                        conteudoExibicao = state.conteudoExibicao,
                        horarios = state.horariosPeriodo,
                    )
                    if (onShareCustom != null) {
                        onShareCustom(texto)
                    } else {
                        ShareCardapioHelper.abrirShareSheet(context, texto)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    if (activeSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = { WindowInsets(0) },
        ) {
            when (activeSheet) {
                HomeSheetType.QUEUE_CAMERAS -> {
                    QueueCamerasSheetContent(
                        state = state.queueSheetState,
                        onSelectRestaurante = onSelectQueueRestaurant,
                        onSelectRuCamera = onSelectRuCamera,
                        onRefresh = onRefreshQueues,
                    )
                }
                HomeSheetType.RA_PASS -> {
                    RaPassSheetContent(
                        state = state.raPassState,
                        onRefresh = onRefreshBalance,
                        onToggleHideBalance = onToggleHideBalance,
                        onSelectCategoria = onSelectCategoria,
                        onToggleLowBalanceAlert = onToggleLowBalanceAlert,
                        onOpenCarteirinhaClick = onOpenCarteirinhaClick,
                        onLogoutClick = {
                            onLogoutRa()
                            activeSheet = HomeSheetType.RA_LOGIN
                        },
                    )
                }
                HomeSheetType.RA_LOGIN -> {
                    RaLoginSheetContent(
                        state = state.raLoginState,
                        onRaChange = onRaInputChange,
                        onSenhaChange = onSenhaInputChange,
                        onSubmit = onSubmitRaLogin,
                    )
                }
                null -> Unit
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    cartaoPill: CartaoPillState,
    onCartaoClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = buildAnnotatedString {
                append("bandeco")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                    append(".")
                }
            },
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.8).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Surface(
                onClick = onCartaoClick,
                shape = CircleShape,
                color = if (cartaoPill is CartaoPillState.Desconectado) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                contentColor = if (cartaoPill is CartaoPillState.Desconectado) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.defaultMinSize(minHeight = 38.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = BandecoIcons.creditCardOutlined,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = cartaoPill.labelTexto(),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Ajustes",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LiveQueueStrip(
    filasResumo: List<RestaurantQueueSummary>,
    fimDeSemanaSomenteRs: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = BandecoIcons.videocamOutlined,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))

            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (fimDeSemanaSomenteRs) {
                    val rsStatus = filasResumo.firstOrNull { it.restaurante == Restaurante.RS }
                    val rsNivel = rsStatus?.nivel ?: NivelLotacao.INDISPONIVEL
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(rsNivel.dotColor()),
                    )
                    Text(
                        text = "RS ${rsNivel.label} · RU e RA fechados",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                } else {
                    val ordenados = Restaurante.entries.map { rest ->
                        filasResumo.firstOrNull { it.restaurante == rest }
                            ?: RestaurantQueueSummary(rest, NivelLotacao.INDISPONIVEL)
                    }
                    ordenados.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(item.nivel.dotColor()),
                        )
                        Text(
                            text = "${item.restaurante.sigla} ${if (item.fechado) "Fech." else item.nivel.siglaCurta}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Filas",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DaySelectorRow(
    dias: List<DayChipUi>,
    dataSelecionada: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(dias, key = { it.data.toString() }) { dia ->
            val selected = dia.data == dataSelecionada
            FilterChip(
                selected = selected,
                onClick = { onSelectDay(dia.data) },
                label = {
                    Text(
                        text = dia.titulo,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.onBackground,
                    selectedLabelColor = MaterialTheme.colorScheme.background,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
            )
        }
    }
}

@Composable
private fun PeriodSegmentedControl(
    periodoSelecionado: PeriodoRefeicao,
    jantarNaoServido: Boolean,
    onSelectPeriodo: (PeriodoRefeicao) -> Unit,
    modifier: Modifier = Modifier,
) {
    val periodos = PeriodoRefeicao.entries
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        periodos.forEachIndexed { index, periodo ->
            val label = if (periodo == PeriodoRefeicao.JANTAR && jantarNaoServido) {
                "Jantar · Não servido"
            } else {
                periodo.label
            }
            SegmentedButton(
                selected = periodoSelecionado == periodo,
                onClick = { onSelectPeriodo(periodo) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = periodos.size),
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun MealContextHeader(
    horariosPeriodo: List<Pair<Restaurante, String>>,
    avisoSomenteRs: Boolean,
    votoPct: Int?,
    votoCount: Int,
) {
    val horariosDistinct = horariosPeriodo.map { it.second }.distinct()
    val horarioLabel = when {
        horariosPeriodo.isEmpty() -> ""
        horariosDistinct.size == 1 -> horariosDistinct.first()
        else -> horariosPeriodo.joinToString(" · ") { "${it.first.sigla} ${it.second}" }
    }

    if (!avisoSomenteRs && horarioLabel.isEmpty() && votoPct == null) return

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (avisoSomenteRs) {
                Text(
                    text = "SERVIDO SOMENTE NO RS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (horarioLabel.isNotEmpty()) {
                Text(
                    text = horarioLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (votoPct != null && votoCount > 0) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Text(
                    text = "$votoPct% gostaram ($votoCount)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyMealStateCard(
    titulo: String,
    descricao: String,
    onRefresh: (() -> Unit)?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BandecoShapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = BandecoIcons.restaurantMenuOutlined,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = descricao,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onRefresh != null) {
                TextButton(onClick = onRefresh) {
                    Text("Tentar atualizar")
                }
            }
        }
    }
}
