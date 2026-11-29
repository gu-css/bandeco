package br.unicamp.bandeco.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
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
    val configPronta by viewModel.configPronta.collectAsStateWithLifecycle()
    val config by viewModel.configuracoes.collectAsStateWithLifecycle()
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
        if (!configPronta) return@BandecoTheme

        val navController = rememberNavController()
        val startDestination = remember {
            if (config.onboardingConcluido) Routes.HOME else Routes.ONBOARDING
        }
        var mostrarLoginOnboarding by remember { mutableStateOf(false) }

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
                HomeEditorialScreen(
                    state = homeState,
                    onSelectDay = viewModel::onSelectDay,
                    onSelectPeriodo = viewModel::onSelectPeriodo,
                    onRefresh = viewModel::onRefresh,
                    onSettingsClick = { navController.navigate(Routes.SETTINGS) },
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
                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    onBack = { navController.popBackStack() },
                )
            }

            composable(Routes.ABOUT) {
                AboutScreen(
                    atualizacaoDisponivel = releaseUpdate,
                    checandoAtualizacao = checandoUpdate,
                    onCheckUpdates = viewModel::onCheckUpdates,
                    onDownloadAndInstall = viewModel::onDownloadAndInstall,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
