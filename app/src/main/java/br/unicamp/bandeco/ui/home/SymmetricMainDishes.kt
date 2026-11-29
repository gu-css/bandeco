package br.unicamp.bandeco.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.unicamp.bandeco.core.util.RefeicaoTexto
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.ui.theme.ConnectedShapes

@Composable
fun SymmetricMainDishes(
    tradicional: Refeicao?,
    vegano: Refeicao?,
    conteudoExibicao: ConteudoExibicao,
    modifier: Modifier = Modifier,
) {
    val tradTexto = tradicional?.pratoPrincipal.orEmpty().trim()
    val vegTexto = vegano?.pratoPrincipal.orEmpty().trim()

    val showTrad = conteudoExibicao != ConteudoExibicao.VEGANO && tradTexto.isNotEmpty()
    val showVeg = conteudoExibicao != ConteudoExibicao.TRADICIONAL && vegTexto.isNotEmpty()

    if (!showTrad && !showVeg) return

    val fundidos = showTrad && showVeg && RefeicaoTexto.mesmosPratos(tradTexto, vegTexto)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            fundidos -> {
                MainDishContainer(
                    badge = "TRADICIONAL & VEGANO",
                    leadingIcons = listOf(Icons.Filled.Restaurant, Icons.Filled.Eco),
                    variantes = formatarVariantesPrato(tradTexto),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = ConnectedShapes.Single,
                )
            }
            showTrad && showVeg -> {
                MainDishContainer(
                    badge = "TRADICIONAL",
                    leadingIcons = listOf(Icons.Filled.Restaurant),
                    variantes = formatarVariantesPrato(tradTexto),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = ConnectedShapes.Top,
                )
                MainDishContainer(
                    badge = "VEGANO",
                    leadingIcons = listOf(Icons.Filled.Eco),
                    variantes = formatarVariantesPrato(vegTexto),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = ConnectedShapes.Bottom,
                )
            }
            showTrad -> {
                MainDishContainer(
                    badge = "TRADICIONAL",
                    leadingIcons = listOf(Icons.Filled.Restaurant),
                    variantes = formatarVariantesPrato(tradTexto),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = ConnectedShapes.Single,
                )
            }
            else -> {
                MainDishContainer(
                    badge = "VEGANO",
                    leadingIcons = listOf(Icons.Filled.Eco),
                    variantes = formatarVariantesPrato(vegTexto),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    shape = ConnectedShapes.Single,
                )
            }
        }
    }
}

@Composable
private fun MainDishContainer(
    badge: String,
    leadingIcons: List<ImageVector>,
    variantes: List<String>,
    containerColor: Color,
    contentColor: Color,
    shape: RoundedCornerShape,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.semantics { heading() },
            ) {
                leadingIcons.forEach { icon ->
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = contentColor,
                    )
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = contentColor.copy(alpha = 0.85f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val dishTextStyle = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )

            if (variantes.size <= 1) {
                Text(
                    text = variantes.firstOrNull().orEmpty(),
                    style = dishTextStyle,
                    color = contentColor,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    variantes.forEach { linha ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "•",
                                style = dishTextStyle,
                                color = contentColor,
                            )
                            Text(
                                text = linha,
                                style = dishTextStyle,
                                color = contentColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
