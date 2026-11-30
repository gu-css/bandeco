package br.unicamp.bandeco.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.TemaApp
import br.unicamp.bandeco.ui.theme.BandecoIcons
import br.unicamp.bandeco.ui.theme.ConnectedShapes
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class SettingsUiState(
    val dieta: ConteudoExibicao = ConteudoExibicao.AMBOS,
    val categoria: CategoriaRefeicao = CategoriaRefeicao.ESTUDANTE,
    val tema: TemaApp = TemaApp.SISTEMA,
    val avisosAlergia: Boolean = true,
    val barraAvaliacao: Boolean = true,
    val coresPapelDeParede: Boolean = false,
    val avisoAlmocoAtivo: Boolean = true,
    val horarioAlmoco: LocalTime = LocalTime.of(10, 0),
    val avisoJantarAtivo: Boolean = false,
    val horarioJantar: LocalTime = LocalTime.of(17, 0),
    val atualizacaoDisponivelTag: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectedSettingsScreen(
    state: SettingsUiState,
    onSelectDieta: (ConteudoExibicao) -> Unit,
    onSelectCategoria: (CategoriaRefeicao) -> Unit,
    onSelectTema: (TemaApp) -> Unit,
    onToggleAvisosAlergia: (Boolean) -> Unit,
    onToggleBarraAvaliacao: (Boolean) -> Unit,
    onToggleCoresPapelDeParede: (Boolean) -> Unit,
    onToggleAvisoAlmoco: (Boolean) -> Unit,
    onHorarioAlmocoChanged: (LocalTime) -> Unit,
    onToggleAvisoJantar: (Boolean) -> Unit,
    onHorarioJantarChanged: (LocalTime) -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editandoPeriodo by remember { mutableStateOf<PeriodoRefeicao?>(null) }
    val context = LocalContext.current
    var acaoAposPermissao by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissaoNotificacaoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { concedida ->
        if (concedida) {
            acaoAposPermissao?.invoke()
        }
        acaoAposPermissao = null
    }

    fun alternarAvisoComPermissao(ativar: Boolean, aoAlterar: (Boolean) -> Unit) {
        if (!ativar || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            aoAlterar(ativar)
            return
        }
        val concedida = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (concedida) {
            aoAlterar(true)
        } else {
            acaoAposPermissao = { aoAlterar(true) }
            permissaoNotificacaoLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Ajustes", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            SectionGroup(titulo = "CARDÁPIO E PREFERÊNCIAS") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SelectorRow(
                        label = "Dieta no cardápio",
                        selectedLabel = state.dieta.label,
                        options = ConteudoExibicao.entries.map { it to it.label },
                        onSelect = onSelectDieta,
                        shape = ConnectedShapes.forIndex(0, 4),
                    )
                    SelectorRow(
                        label = "Categoria do cartão",
                        selectedLabel = state.categoria.label,
                        options = CategoriaRefeicao.entries.map { it to it.label },
                        onSelect = onSelectCategoria,
                        shape = ConnectedShapes.forIndex(1, 4),
                    )
                    SwitchRow(
                        label = "Avisos de alergia",
                        checked = state.avisosAlergia,
                        onCheckedChange = onToggleAvisosAlergia,
                        shape = ConnectedShapes.forIndex(2, 4),
                    )
                    SwitchRow(
                        label = "Barra de avaliação",
                        checked = state.barraAvaliacao,
                        onCheckedChange = onToggleBarraAvaliacao,
                        shape = ConnectedShapes.forIndex(3, 4),
                    )
                }
            }

            SectionGroup(titulo = "NOTIFICAÇÕES") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    TimeChipSwitchRow(
                        label = "Aviso do almoço",
                        horario = state.horarioAlmoco,
                        checked = state.avisoAlmocoAtivo,
                        onTimeChipClick = { editandoPeriodo = PeriodoRefeicao.ALMOCO },
                        onCheckedChange = { ativar -> alternarAvisoComPermissao(ativar, onToggleAvisoAlmoco) },
                        shape = ConnectedShapes.forIndex(0, 2),
                    )
                    TimeChipSwitchRow(
                        label = "Aviso do jantar",
                        horario = state.horarioJantar,
                        checked = state.avisoJantarAtivo,
                        onTimeChipClick = { editandoPeriodo = PeriodoRefeicao.JANTAR },
                        onCheckedChange = { ativar -> alternarAvisoComPermissao(ativar, onToggleAvisoJantar) },
                        shape = ConnectedShapes.forIndex(1, 2),
                    )
                }
            }

            SectionGroup(titulo = "APARÊNCIA") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SelectorRow(
                        label = "Tema do app",
                        selectedLabel = state.tema.label,
                        options = TemaApp.entries.map { it to it.label },
                        onSelect = onSelectTema,
                        shape = ConnectedShapes.forIndex(0, 2),
                    )
                    SwitchRow(
                        label = "Cores do papel de parede",
                        checked = state.coresPapelDeParede,
                        onCheckedChange = onToggleCoresPapelDeParede,
                        shape = ConnectedShapes.forIndex(1, 2),
                    )
                }
            }

            SectionGroup(titulo = "SOBRE") {
                Surface(
                    onClick = onOpenAbout,
                    shape = ConnectedShapes.forIndex(0, 1),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Sobre o bandeco.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.atualizacaoDisponivelTag != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = state.atualizacaoDisponivelTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    val periodo = editandoPeriodo
    if (periodo != null) {
        val inicial = if (periodo == PeriodoRefeicao.ALMOCO) state.horarioAlmoco else state.horarioJantar
        HorarioPickerDialog(
            titulo = "Horário do ${periodo.label.lowercase()}",
            horarioInicial = inicial,
            onDismiss = { editandoPeriodo = null },
            onConfirm = { novoHorario ->
                if (periodo == PeriodoRefeicao.ALMOCO) {
                    onHorarioAlmocoChanged(novoHorario)
                } else {
                    onHorarioJantarChanged(novoHorario)
                }
                editandoPeriodo = null
            },
        )
    }
}

@Composable
private fun SectionGroup(
    titulo: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = titulo,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        content()
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape,
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = checked,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
private fun <T> SelectorRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    shape: Shape,
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        onClick = { expanded = true },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Box {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "$selectedLabel ▾",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    options.forEach { (valor, texto) ->
                        DropdownMenuItem(
                            text = { Text(texto) },
                            onClick = {
                                onSelect(valor)
                                expanded = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeChipSwitchRow(
    label: String,
    horario: LocalTime,
    checked: Boolean,
    onTimeChipClick: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape,
) {
    val horarioFormatado = remember(horario) {
        horario.format(DateTimeFormatter.ofPattern("HH:mm"))
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Surface(
                onClick = onTimeChipClick,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = BandecoIcons.scheduleRounded,
                        contentDescription = "Alterar horário",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = horarioFormatado,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            VerticalDivider(
                modifier = Modifier.height(24.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.semantics { contentDescription = label },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HorarioPickerDialog(
    titulo: String,
    horarioInicial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = horarioInicial.hour,
        initialMinute = horarioInicial.minute,
        is24Hour = true,
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(16.dp))
                TimePicker(state = state)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                        Text("Salvar")
                    }
                }
            }
        }
    }
}
