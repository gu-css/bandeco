package br.unicamp.bandeco.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.unicamp.bandeco.core.util.formatarSaldo
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.ui.home.RaPassUiState
import br.unicamp.bandeco.ui.theme.BandecoIcons
import br.unicamp.bandeco.ui.theme.BandecoShapes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaPassSheet(
    state: RaPassUiState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onToggleHideBalance: () -> Unit,
    onSelectCategoria: (CategoriaRefeicao) -> Unit,
    onToggleLowBalanceAlert: (Boolean) -> Unit,
    onOpenCarteirinhaClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets(0) },
        modifier = modifier,
    ) {
        RaPassSheetContent(
            state = state,
            onRefresh = onRefresh,
            onToggleHideBalance = onToggleHideBalance,
            onSelectCategoria = onSelectCategoria,
            onToggleLowBalanceAlert = onToggleLowBalanceAlert,
            onOpenCarteirinhaClick = onOpenCarteirinhaClick,
            onLogoutClick = onLogoutClick,
        )
    }
}

@Composable
fun RaPassSheetContent(
    state: RaPassUiState,
    onRefresh: () -> Unit,
    onToggleHideBalance: () -> Unit,
    onSelectCategoria: (CategoriaRefeicao) -> Unit,
    onToggleLowBalanceAlert: (Boolean) -> Unit,
    onOpenCarteirinhaClick: () -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Cabeçalho com botão "↻ Atualizar"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cartão Universitário",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!state.ultimaAtualizacao.isNullOrBlank()) {
                    Text(
                        text = "Atualizado ${state.ultimaAtualizacao}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            FilledTonalButton(
                onClick = onRefresh,
                enabled = !state.isRefreshing,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (state.isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Atualizar",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        // Cartão estilo Google Wallet (primaryContainer, 28.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "UNICAMP · CARTÃO RA",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                        )
                        if (state.matricula.isNotBlank()) {
                            Text(
                                text = "RA ${state.matricula}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    IconButton(onClick = onToggleHideBalance) {
                        Icon(
                            imageVector = if (state.ocultarSaldo) {
                                BandecoIcons.visibilityOffOutlined
                            } else {
                                BandecoIcons.visibilityOutlined
                            },
                            contentDescription = if (state.ocultarSaldo) "Mostrar saldo" else "Ocultar saldo",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                // Saldo principal / Bolsista Isento
                val isBolsista = state.categoria == CategoriaRefeicao.BOLSISTA
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when {
                            isBolsista -> "Bolsista · Isento"
                            state.ocultarSaldo -> "R$ ••••"
                            else -> formatarSaldo(state.saldo)
                        },
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = when {
                            isBolsista -> "Refeições isentas de cobrança"
                            state.ocultarSaldo -> "Saldo oculto"
                            else -> {
                                val n = state.refeicoesRestantes
                                if (n == 1) "1 refeição restante" else "$n refeições restantes"
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }

                // Medidor visual de 8 segmentos (apenas para categorias pagantes)
                if (!isBolsista && !state.ocultarSaldo) {
                    EightSegmentMeter(
                        filledSegments = state.segmentosPreenchidos,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Chip de categoria clicável
                Box {
                    val catText = if (isBolsista) {
                        "Bolsista · Isento"
                    } else {
                        "${state.categoria.label} · ${formatarSaldo(state.precoEfetivo)}"
                    }
                    Surface(
                        onClick = { categoryMenuExpanded = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = catText,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Trocar categoria",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false },
                    ) {
                        CategoriaRefeicao.entries.forEach { cat ->
                            val itemLabel = if (cat == CategoriaRefeicao.BOLSISTA) {
                                "${cat.label} · Isento"
                            } else {
                                "${cat.label} · ${formatarSaldo(state.precoPorCategoria(cat))}"
                            }
                            DropdownMenuItem(
                                text = { Text(itemLabel) },
                                onClick = {
                                    categoryMenuExpanded = false
                                    onSelectCategoria(cat)
                                },
                            )
                        }
                    }
                }
            }
        }

        if (!state.erroAtualizacao.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = BandecoShapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Text(
                    text = state.erroAtualizacao,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        // Switch M3 nativo de alerta de saldo baixo
        val switchAtivo = state.categoria != CategoriaRefeicao.BOLSISTA
        val marcado = state.alertaSaldoBaixo && switchAtivo
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = BandecoShapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = marcado,
                        enabled = switchAtivo,
                        role = Role.Switch,
                        onValueChange = onToggleLowBalanceAlert,
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Alerta de saldo baixo",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (state.categoria == CategoriaRefeicao.BOLSISTA) {
                            "Desativado automaticamente para bolsistas"
                        } else {
                            "Avisa quando restarem 2 ou menos refeições"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = marcado,
                    onCheckedChange = null,
                    enabled = switchAtivo,
                )
            }
        }

        // Botão para recarregar no app Carteirinha
        Button(
            onClick = onOpenCarteirinhaClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = CircleShape,
        ) {
            Text(
                text = "Recarregar no app Carteirinha",
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = BandecoIcons.openInNewOutlined,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }

        TextButton(
            onClick = onLogoutClick,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text(
                text = "Desconectar cartão RA",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EightSegmentMeter(
    filledSegments: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (i in 0 until 8) {
            val active = i < filledSegments
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f)
                        },
                    ),
            )
        }
    }
}
