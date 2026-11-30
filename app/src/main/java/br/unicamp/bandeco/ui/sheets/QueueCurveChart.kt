package br.unicamp.bandeco.ui.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.unicamp.bandeco.domain.model.CurvaFila
import br.unicamp.bandeco.domain.model.SlotFila
import br.unicamp.bandeco.ui.theme.BandecoShapes
import kotlin.math.abs

@Composable
fun QueueCurveChart(
    curva: CurvaFila?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = BandecoShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "CURVA DA FILA",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (curva != null && curva.slots.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = curva.comparacaoAgora,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (curva == null || curva.slots.isEmpty()) {
                Text(
                    text = "Curva histórica ainda indisponível para este restaurante.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                return@Column
            }

            Text(
                text = "Pico típico: ${curva.picoDescricao} · Melhor horário: ${curva.melhorHorarioDescricao}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val maxVal = remember(curva) { QueueUiHelpers.chartMaxValor(curva) }
            val histColor = MaterialTheme.colorScheme.outlineVariant
            val hojeColor = MaterialTheme.colorScheme.primary
            val agoraColor = MaterialTheme.colorScheme.tertiary
            val agoraBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
            ) {
                val count = curva.slots.size
                if (count == 0) return@Canvas
                val groupWidth = size.width / count
                val barPairWidth = (groupWidth * 0.72f).coerceAtMost(24.dp.toPx())
                val singleBarWidth = (barPairWidth - 2.dp.toPx()) / 2f
                val corner = CornerRadius(3.dp.toPx(), 3.dp.toPx())

                curva.slots.forEachIndexed { idx, slot ->
                    val groupLeft = idx * groupWidth
                    val pairLeft = groupLeft + (groupWidth - barPairWidth) / 2f

                    if (slot.slotAtual) {
                        drawRoundRect(
                            color = agoraBg,
                            topLeft = Offset(groupLeft + 1.dp.toPx(), 0f),
                            size = Size(groupWidth - 2.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }

                    val histHeight = (slot.mediaHistorica.toFloat() / maxVal) * (size.height - 6.dp.toPx())
                    if (histHeight > 0f) {
                        drawRoundRect(
                            color = histColor,
                            topLeft = Offset(pairLeft, size.height - histHeight),
                            size = Size(singleBarWidth, histHeight),
                            cornerRadius = corner,
                        )
                    }

                    val hojeVal = slot.hojePessoas
                    if (hojeVal != null) {
                        val hojeHeight = (hojeVal.toFloat() / maxVal) * (size.height - 6.dp.toPx())
                        if (hojeHeight > 0f) {
                            drawRoundRect(
                                color = if (slot.slotAtual) agoraColor else hojeColor,
                                topLeft = Offset(pairLeft + singleBarWidth + 2.dp.toPx(), size.height - hojeHeight),
                                size = Size(singleBarWidth, hojeHeight),
                                cornerRadius = corner,
                            )
                        }
                    }
                }
            }

            // Eixo X enxuto: desenha apenas ~4–5 rótulos espaçados sem truncar quando há muitos slots
            val textMeasurer = rememberTextMeasurer()
            val labelMutedColor = MaterialTheme.colorScheme.onSurfaceVariant
            val labelStyle = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
            val currentLabelStyle = labelStyle.copy(fontWeight = FontWeight.ExtraBold)
            val labelStep = (curva.slots.size / 4).coerceAtLeast(1)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp),
            ) {
                val count = curva.slots.size
                if (count == 0) return@Canvas
                val groupWidth = size.width / count
                val minGapPx = 6.dp.toPx()
                val placedRanges = mutableListOf<ClosedFloatingPointRange<Float>>()

                fun drawSlotLabel(idx: Int, text: String, style: TextStyle, color: Color) {
                    val measured = textMeasurer.measure(text, style = style)
                    val centerX = (idx + 0.5f) * groupWidth
                    val left = (centerX - measured.size.width / 2f)
                        .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))
                    val right = left + measured.size.width
                    val collides = placedRanges.any { r -> left < r.endInclusive + minGapPx && right > r.start - minGapPx }
                    if (!collides) {
                        drawText(measured, color = color, topLeft = Offset(left, 0f))
                        placedRanges += left..right
                    }
                }

                val currentIdx = curva.slots.indexOfFirst { it.slotAtual }
                if (currentIdx >= 0) {
                    drawSlotLabel(currentIdx, "Agora", currentLabelStyle, agoraColor)
                }
                curva.slots.forEachIndexed { idx, slot ->
                    val isCandidate = idx == 0 || idx == curva.slots.lastIndex || idx % labelStep == 0
                    if (isCandidate && idx != currentIdx) {
                        drawSlotLabel(idx, slot.horario, labelStyle, labelMutedColor)
                    }
                }
            }

            // Legenda
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendItem(color = histColor, label = "Média histórica")
                LegendItem(color = hojeColor, label = "Hoje")
                LegendItem(color = agoraColor, label = "Agora")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Tabela enxuta de horários (destaque para Agora + amostragem de slots)
            val resumoSlots = remember(curva.slots) { selectCompactTableSlots(curva.slots) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Horário",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Média",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(64.dp),
                    )
                    Text(
                        text = "Hoje",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(64.dp),
                    )
                }
                resumoSlots.forEach { slot ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val rowColor = if (slot.slotAtual) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                        Text(
                            text = if (slot.slotAtual) "${slot.horario} (Agora)" else slot.horario,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (slot.slotAtual) FontWeight.Bold else FontWeight.Normal,
                            ),
                            color = rowColor,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${slot.mediaHistorica} p.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(64.dp),
                        )
                        Text(
                            text = slot.hojePessoas?.let { "$it p." } ?: "—",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (slot.slotAtual) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = rowColor,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(64.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun selectCompactTableSlots(slots: List<SlotFila>): List<SlotFila> {
    if (slots.size <= 6) return slots
    val step = (slots.size / 5).coerceAtLeast(1)
    return slots.filterIndexed { idx, slot ->
        slot.slotAtual || idx == 0 || idx == slots.lastIndex || idx % step == 0
    }.take(7)
}
