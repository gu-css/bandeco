package br.unicamp.bandeco.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val BandecoShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Formas de Grupos Conectados M3 Expressive (`22dp` nas extremidades externas,
 * `6dp` nas junções internas entre blocos empilhados).
 */
object ConnectedShapes {
    val Top = RoundedCornerShape(
        topStart = 22.dp,
        topEnd = 22.dp,
        bottomStart = 6.dp,
        bottomEnd = 6.dp,
    )
    val Middle = RoundedCornerShape(6.dp)
    val Bottom = RoundedCornerShape(
        topStart = 6.dp,
        topEnd = 6.dp,
        bottomStart = 22.dp,
        bottomEnd = 22.dp,
    )
    val Single = RoundedCornerShape(22.dp)

    fun forIndex(index: Int, total: Int): RoundedCornerShape = when {
        total <= 1 -> Single
        index == 0 -> Top
        index == total - 1 -> Bottom
        else -> Middle
    }
}
