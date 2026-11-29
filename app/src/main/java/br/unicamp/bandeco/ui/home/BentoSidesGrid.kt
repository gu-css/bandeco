package br.unicamp.bandeco.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.ui.theme.BandecoShapes

private data class BentoTileData(
    val titulo: String,
    val textoPrincipal: String,
    val varianteVegana: String? = null,
)

@Composable
fun BentoSidesGrid(
    tradicional: Refeicao?,
    vegano: Refeicao?,
    conteudoExibicao: ConteudoExibicao,
    alergenos: List<String>,
    mostrarAlergias: Boolean,
    modifier: Modifier = Modifier,
) {
    val baseMeal = when (conteudoExibicao) {
        ConteudoExibicao.VEGANO -> vegano ?: tradicional
        ConteudoExibicao.TRADICIONAL -> tradicional ?: vegano
        ConteudoExibicao.AMBOS -> tradicional ?: vegano
    } ?: return

    val compareVegan = conteudoExibicao == ConteudoExibicao.AMBOS && tradicional != null && vegano != null

    fun resolveTile(
        titulo: String,
        tradVal: String,
        vegVal: String,
    ): BentoTileData {
        val mainRaw = when (conteudoExibicao) {
            ConteudoExibicao.VEGANO -> vegVal
            ConteudoExibicao.TRADICIONAL -> tradVal
            ConteudoExibicao.AMBOS -> tradVal.ifBlank { vegVal }
        }
        val vegDiff = if (compareVegan && itensSecundariosDiferem(tradVal, vegVal)) {
            formatarVariantesPrato(vegVal).joinToString(" · ")
        } else {
            null
        }
        return BentoTileData(
            titulo = titulo,
            textoPrincipal = formatarItemOuPlaceholder(mainRaw),
            varianteVegana = vegDiff?.takeIf { it.isNotBlank() },
        )
    }

    fun combineSobremesaBebida(refeicao: Refeicao): String {
        val sobremesa = refeicao.sobremesa.trim()
        val bebida = refeicao.bebida.trim()
        return listOfNotNull(
            sobremesa.takeIf { it.isNotEmpty() },
            bebida.takeIf { it.isNotEmpty() },
        ).joinToString(" · ")
    }

    val tradSobBeb = tradicional?.let(::combineSobremesaBebida).orEmpty()
    val vegSobBeb = vegano?.let(::combineSobremesaBebida).orEmpty()

    val acompanhamentoTile = resolveTile(
        titulo = "ACOMPANHAMENTO",
        tradVal = tradicional?.acompanhamento ?: baseMeal.acompanhamento,
        vegVal = vegano?.acompanhamento ?: baseMeal.acompanhamento,
    )
    val guarnicaoTile = resolveTile(
        titulo = "GUARNIÇÃO",
        tradVal = tradicional?.guarnicao ?: baseMeal.guarnicao,
        vegVal = vegano?.guarnicao ?: baseMeal.guarnicao,
    )
    val saladaTile = resolveTile(
        titulo = "SALADA",
        tradVal = tradicional?.salada ?: baseMeal.salada,
        vegVal = vegano?.salada ?: baseMeal.salada,
    )
    val sobremesaTile = resolveTile(
        titulo = "SOBREMESA & BEBIDA",
        tradVal = tradSobBeb.ifEmpty { combineSobremesaBebida(baseMeal) },
        vegVal = vegSobBeb.ifEmpty { combineSobremesaBebida(baseMeal) },
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BentoTile(
                data = acompanhamentoTile,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            BentoTile(
                data = guarnicaoTile,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BentoTile(
                data = saladaTile,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            BentoTile(
                data = sobremesaTile,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }

        if (mostrarAlergias && alergenos.isNotEmpty()) {
            AllergenStrip(alergenos = alergenos)
        }
    }
}

@Composable
private fun BentoTile(
    data: BentoTileData,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = BandecoShapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = data.titulo,
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 0.6.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = data.textoPrincipal,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (!data.varianteVegana.isNullOrBlank()) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Eco,
                        contentDescription = "Opção vegana",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp),
                    )
                    Text(
                        text = data.varianteVegana,
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun AllergenStrip(
    alergenos: List<String>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(alergenos) { mutableStateOf(false) }
    var hasOverflow by remember(alergenos) { mutableStateOf(false) }
    val texto = remember(alergenos) { alergenos.joinToString(" · ") }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .then(
                if (hasOverflow || expanded) {
                    Modifier.clickable { expanded = !expanded }
                } else {
                    Modifier
                },
            ),
        shape = BandecoShapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "ALERGIAS & OBSERVAÇÕES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasOverflow || expanded) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (expanded) "Ver menos" else "Ver mais",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = texto,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layoutResult ->
                    if (!expanded) {
                        hasOverflow = layoutResult.hasVisualOverflow
                    }
                },
            )
        }
    }
}

private fun formatarItemOuPlaceholder(raw: String): String {
    val variantes = formatarVariantesPrato(raw)
    if (variantes.isEmpty()) return "—"
    return if (variantes.size == 1) {
        variantes.first()
    } else {
        variantes.joinToString("\n") { "• $it" }
    }
}
