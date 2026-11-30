package br.unicamp.bandeco.ui.sheets

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.ui.home.QueueSheetUiState
import br.unicamp.bandeco.ui.home.RestaurantQueueCardUi
import br.unicamp.bandeco.ui.home.dotColor
import br.unicamp.bandeco.ui.theme.BandecoIcons
import br.unicamp.bandeco.ui.theme.BandecoShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueCamerasSheet(
    state: QueueSheetUiState,
    onDismiss: () -> Unit,
    onSelectRestaurante: (Restaurante) -> Unit,
    onSelectRuCamera: (Int) -> Unit,
    onRefresh: () -> Unit,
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
        QueueCamerasSheetContent(
            state = state,
            onSelectRestaurante = onSelectRestaurante,
            onSelectRuCamera = onSelectRuCamera,
            onRefresh = onRefresh,
        )
    }
}

@Composable
fun QueueCamerasSheetContent(
    state: QueueSheetUiState,
    onSelectRestaurante: (Restaurante) -> Unit,
    onSelectRuCamera: (Int) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardsCanonicos = remember(state.restaurants) {
        QueueUiHelpers.ordenarCardsCanonico(state.restaurants)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Cabeçalho com botão explícito "↻ Atualizar"
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Filas e câmeras",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = state.selectedRestaurante.nomeCompleto,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

        // 3 cards seletores em ordem canônica (RU · RA · RS)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cardsCanonicos.forEach { card ->
                val selected = card.restaurante == state.selectedRestaurante
                RestaurantSelectorCard(
                    card = card,
                    selected = selected,
                    onClick = { onSelectRestaurante(card.restaurante) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Switch de sub-câmeras para o RU
        if (QueueUiHelpers.hasMultipleCameras(state.selectedRestaurante)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QueueUiHelpers.RU_CAMERA_LABELS.forEachIndexed { index, label ->
                    FilterChip(
                        selected = state.selectedRuCameraIndex == index,
                        onClick = { onSelectRuCamera(index) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Alerta de imagem parada / defasada (> 15 min)
        if (state.camera.isStale) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = BandecoShapes.small,
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = QueueUiHelpers.formatStaleMessage(state.camera.lastUpdateLabel),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Visualizador 16:9 da câmera
        CameraViewer16x9(
            camera = state.camera,
            onRetry = onRefresh,
        )

        // Gráfico comparativo Média Histórica vs. Hoje / Agora
        QueueCurveChart(curva = state.curva)

        // Tabela enxuta de horários de funcionamento
        if (state.horariosTabela.isNotEmpty()) {
            OperatingHoursTable(rows = state.horariosTabela)
        }
    }
}

@Composable
private fun RestaurantSelectorCard(
    card: RestaurantQueueCardUi,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        shape = BandecoShapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(card.nivel.dotColor()),
                )
                Text(
                    text = card.restaurante.sigla,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }

            val statusText = when {
                card.fechado -> "Fechado"
                card.pessoas != null -> "${card.nivel.siglaCurta} (${card.pessoas})"
                else -> card.nivel.siglaCurta
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CameraViewer16x9(
    camera: br.unicamp.bandeco.ui.home.CameraSnapshotUi,
    onRetry: () -> Unit,
) {
    val decodeState = produceState<Pair<ImageBitmap?, Boolean>>(
        initialValue = null to (camera.imageJpgBytes == null),
        key1 = camera.imageJpgBytes,
    ) {
        val bmp = withContext(Dispatchers.Default) {
            decodeJpegBitmap(camera.imageJpgBytes)
        }
        value = bmp to true
    }.value
    val decodedBitmap = decodeState.first
    val isDecoding = camera.imageJpgBytes != null && !decodeState.second

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
        shape = BandecoShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                (camera.isLoading || isDecoding) && decodedBitmap == null -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                camera.hasError || decodedBitmap == null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = BandecoIcons.videocamOffOutlined,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "Câmera indisponível no momento",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onRetry) {
                            Text("Tentar novamente")
                        }
                    }
                }
                else -> {
                    Image(
                        bitmap = decodedBitmap,
                        contentDescription = "Imagem ao vivo da fila",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )

                    val badgeText = buildString {
                        if (camera.pessoas != null) {
                            append("${camera.pessoas} pessoas · ")
                        }
                        append(camera.nivel.label)
                        if (!camera.lastUpdateLabel.isNullOrBlank()) {
                            append(" · ${camera.lastUpdateLabel}")
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OperatingHoursTable(
    rows: List<br.unicamp.bandeco.ui.home.QueueHoursRowUi>,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = BandecoShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "HORÁRIOS DE FUNCIONAMENTO",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = row.restaurante.sigla,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(40.dp),
                    )
                    if (row.fechadoHoje) {
                        Text(
                            text = "Fechado hoje",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "Almoço ${row.almoco} · Jantar ${row.jantar}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun decodeJpegBitmap(bytes: ByteArray?): ImageBitmap? {
    if (bytes == null || bytes.isEmpty()) return null
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > 1280) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
    }.getOrNull()
}
