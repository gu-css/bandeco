package br.unicamp.bandeco.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.ui.theme.BandecoIcons

@Composable
fun ExpressiveOnboardingScreen(
    dietaSelecionada: ConteudoExibicao,
    categoriaSelecionada: CategoriaRefeicao,
    widgetFixado: Boolean,
    cartaoConectado: Boolean,
    onSelectDieta: (ConteudoExibicao) -> Unit,
    onSelectCategoria: (CategoriaRefeicao) -> Unit,
    onRequestPinWidget: () -> Unit,
    onRequestConnectRa: () -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var passo by rememberSaveable { mutableIntStateOf(1) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepPill(active = passo == 1)
                    StepPill(active = passo == 2)
                }
                if (passo == 2) {
                    TextButton(onClick = onComplete) {
                        Text(
                            text = "Pular ›",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (passo == 1) {
                    PassoUmConteudo(
                        dietaSelecionada = dietaSelecionada,
                        categoriaSelecionada = categoriaSelecionada,
                        onSelectDieta = onSelectDieta,
                        onSelectCategoria = onSelectCategoria,
                    )
                } else {
                    PassoDoisConteudo(
                        widgetFixado = widgetFixado,
                        cartaoConectado = cartaoConectado,
                        onRequestPinWidget = onRequestPinWidget,
                        onRequestConnectRa = onRequestConnectRa,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (passo == 1) {
                        passo = 2
                    } else {
                        onComplete()
                    }
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Text(
                    text = if (passo == 1) "Continuar" else "Abrir o bandeco.",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun PassoUmConteudo(
    dietaSelecionada: ConteudoExibicao,
    categoriaSelecionada: CategoriaRefeicao,
    onSelectDieta: (ConteudoExibicao) -> Unit,
    onSelectCategoria: (CategoriaRefeicao) -> Unit,
) {
    Text(
        text = "bandeco.",
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "Deixe o cardápio do seu jeito.",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "O QUE VOCÊ QUER VER NO CARDÁPIO?",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(10.dp))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ConteudoExibicao.entries.forEach { dieta ->
            UnifiedSelectableCard(
                title = dieta.label,
                subtitle = dieta.sublabel,
                selected = dieta == dietaSelecionada,
                onClick = { onSelectDieta(dieta) },
            )
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    Text(
        text = "SUA CATEGORIA (PARA CALCULAR REFEIÇÕES)",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(10.dp))

    val categoriasOnboarding = listOf(
        CategoriaRefeicao.ESTUDANTE,
        CategoriaRefeicao.BOLSISTA,
        CategoriaRefeicao.SERVIDOR_ACIMA_4_SM,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categoriasOnboarding.forEach { categoria ->
            val valorTexto = if (categoria.precoRefeicao == 0.0) {
                "Isento (R$ 0,00)"
            } else {
                "R$ ${"%.2f".format(categoria.precoRefeicao).replace('.', ',')} por refeição"
            }
            UnifiedSelectableCard(
                title = categoria.label,
                subtitle = valorTexto,
                selected = categoria == categoriaSelecionada,
                onClick = { onSelectCategoria(categoria) },
            )
        }
    }
}

@Composable
private fun PassoDoisConteudo(
    widgetFixado: Boolean,
    cartaoConectado: Boolean,
    onRequestPinWidget: () -> Unit,
    onRequestConnectRa: () -> Unit,
) {
    Text(
        text = "Tudo pronto em 1 toque.",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "Opcional: adicione os atalhos abaixo ou pule para ir direto ao cardápio.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(24.dp))

    OptionalSetupCard(
        icon = BandecoIcons.widgetsRounded,
        title = if (widgetFixado) "✓ Widget fixado na tela inicial" else "Fixar widget na tela inicial",
        subtitle = if (widgetFixado) {
            "O cardápio já está disponível na sua tela inicial."
        } else {
            "Veja os pratos, o saldo e vote sem abrir o app."
        },
        completed = widgetFixado,
        onClick = onRequestPinWidget,
    )

    Spacer(modifier = Modifier.height(12.dp))

    OptionalSetupCard(
        icon = BandecoIcons.creditCardRounded,
        title = if (cartaoConectado) "✓ Cartão RA conectado" else "Conectar cartão RA",
        subtitle = if (cartaoConectado) {
            "Saldo sincronizado com criptografia local."
        } else {
            "Consulte saldo e receba aviso quando estiver acabando."
        },
        completed = cartaoConectado,
        onClick = onRequestConnectRa,
    )
}

@Composable
private fun UnifiedSelectableCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    val titleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) titleColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (selected) {
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selecionado",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun OptionalSetupCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    completed: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (completed) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (completed) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    val contentColor = if (completed) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = border,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (completed) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = contentColor,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun StepPill(active: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .width(if (active) 28.dp else 10.dp)
            .height(8.dp),
    ) {}
}
