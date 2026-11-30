package br.unicamp.bandeco.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import br.unicamp.bandeco.core.datastore.Configuracoes
import br.unicamp.bandeco.domain.model.TemaApp
import br.unicamp.bandeco.ui.home.HomeEditorialScreen
import br.unicamp.bandeco.ui.onboarding.ExpressiveOnboardingScreen
import br.unicamp.bandeco.ui.settings.AboutScreen
import br.unicamp.bandeco.ui.settings.ConnectedSettingsScreen
import br.unicamp.bandeco.ui.sheets.RaLoginSheetContent
import br.unicamp.bandeco.ui.theme.BandecoTheme

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BandecoApp(
    viewModel: BandecoViewModel = hiltViewModel(),
) {
    val configCarregada by viewModel.configuracoes.collectAsStateWithLifecycle()
    val config = configCarregada ?: Configuracoes()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val releaseUpdate by viewModel.releaseUpdate.collectAsStateWithLifecycle()
    val checandoUpdate by viewModel.checandoUpdate.collectAsStateWithLifecycle()
    val widgetFixado by viewModel.widgetFixado.collectAsStateWithLifecycle()
    val cartaoConectado by viewModel.cartaoConectado.collectAsStateWithLifecycle()

    val darkTheme = when (config.tema) {
        TemaApp.SISTEMA -> isSystemInDarkTheme()
        TemaApp.CLARO -> false
        TemaApp.ESCURO -> true
    }

    BandecoTheme(
        darkTheme = darkTheme,
        usarCoresDoSistema = config.usarCoresDoSistema,
    ) {
        if (configCarregada == null) return@BandecoTheme

        val navController = rememberNavController()
        val startDestination = remember {
            if (config.onboardingConcluido) Routes.HOME else Routes.ONBOARDING
        }
        var mostrarLoginOnboarding by remember { mutableStateOf(false) }

        fun navegarUnico(route: String) {
            navController.navigate(route) { launchSingleTop = true }
        }

        fun voltarSeAtivo() {
            if (navController.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
                navController.popBackStack()
            }
        }

        NavHost(
            navController = navController,
            startDestination = startDestination,
        ) {
            composable(Routes.ONBOARDING) {
                ExpressiveOnboardingScreen(
                    dietaSelecionada = config.conteudoExibicao,
                    categoriaSelecionada = config.categoriaRefeicao,
                    widgetFixado = widgetFixado,
                    cartaoConectado = cartaoConectado,
                    onSelectDieta = viewModel::onSelectDieta,
                    onSelectCategoria = viewModel::onSelectCategoria,
                    onRequestPinWidget = viewModel::onRequestPinWidget,
                    onRequestConnectRa = { mostrarLoginOnboarding = true },
                    onComplete = {
                        viewModel.onConcluirOnboarding()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    },
                )

                if (mostrarLoginOnboarding) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { mostrarLoginOnboarding = false },
                        sheetState = sheetState,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentWindowInsets = { WindowInsets(0) },
                    ) {
                        RaLoginSheetContent(
                            state = homeState.raLoginState,
                            onRaChange = viewModel::onRaInputChange,
                            onSenhaChange = viewModel::onSenhaInputChange,
                            onSubmit = {
                                viewModel.onSubmitRaLogin(
                                    onSuccess = { mostrarLoginOnboarding = false },
                                )
                            },
                        )
                    }
                }
            }

            composable(Routes.HOME) {
                SolicitarPermissaoNotificacaoInicial(
                    ativo = config.notificarAlmoco || config.notificarJanta,
                )
                HomeEditorialScreen(
                    state = homeState,
                    onSelectDay = viewModel::onSelectDay,
                    onSelectPeriodo = viewModel::onSelectPeriodo,
                    onRefresh = viewModel::onRefresh,
                    onSettingsClick = { navegarUnico(Routes.SETTINGS) },
                    onVote = viewModel::onVote,
                    onUndoVote = viewModel::onUndoVote,
                    onSelectQueueRestaurant = viewModel::onSelectQueueRestaurant,
                    onSelectRuCamera = viewModel::onSelectRuCamera,
                    onRefreshQueues = viewModel::onRefreshQueues,
                    onRefreshBalance = viewModel::onRefreshBalance,
                    onToggleHideBalance = viewModel::onToggleHideBalance,
                    onSelectCategoria = viewModel::onSelectCategoria,
                    onToggleLowBalanceAlert = viewModel::onToggleLowBalanceAlert,
                    onOpenCarteirinhaClick = viewModel::onOpenCarteirinha,
                    onLogoutRa = viewModel::onLogoutRa,
                    onRaInputChange = viewModel::onRaInputChange,
                    onSenhaInputChange = viewModel::onSenhaInputChange,
                    onSubmitRaLogin = { viewModel.onSubmitRaLogin() },
                    onUpdateAppClick = viewModel::onDownloadAndInstall,
                    onDismissUpdateClick = viewModel::onDismissUpdateBanner,
                )
            }

            composable(Routes.SETTINGS) {
                ConnectedSettingsScreen(
                    state = settingsState,
                    onSelectDieta = viewModel::onSelectDieta,
                    onSelectCategoria = viewModel::onSelectCategoria,
                    onSelectTema = viewModel::onSelectTema,
                    onToggleAvisosAlergia = viewModel::onToggleAvisosAlergia,
                    onToggleBarraAvaliacao = viewModel::onToggleBarraAvaliacao,
                    onToggleCoresPapelDeParede = viewModel::onToggleCoresPapelDeParede,
                    onToggleAvisoAlmoco = viewModel::onToggleAvisoAlmoco,
                    onHorarioAlmocoChanged = viewModel::onHorarioAlmocoChanged,
                    onToggleAvisoJantar = viewModel::onToggleAvisoJantar,
                    onHorarioJantarChanged = viewModel::onHorarioJantarChanged,
                    onOpenAbout = { navegarUnico(Routes.ABOUT) },
                    onBack = ::voltarSeAtivo,
                )
            }

            composable(Routes.ABOUT) {
                AboutScreen(
                    atualizacaoDisponivel = releaseUpdate,
                    checandoAtualizacao = checandoUpdate,
                    onCheckUpdates = viewModel::onCheckUpdates,
                    onDownloadAndInstall = viewModel::onDownloadAndInstall,
                    onBack = ::voltarSeAtivo,
                )
            }
        }
    }
}

@Composable
private fun SolicitarPermissaoNotificacaoInicial(ativo: Boolean) {
    if (!ativo || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("bandeco_permissoes", Context.MODE_PRIVATE)
    }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }

    LaunchedEffect(Unit) {
        val jaPediu = prefs.getBoolean("pediu_notificacao_inicial", false)
        val concedida = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!jaPediu && !concedida) {
            prefs.edit().putBoolean("pediu_notificacao_inicial", true).apply()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
