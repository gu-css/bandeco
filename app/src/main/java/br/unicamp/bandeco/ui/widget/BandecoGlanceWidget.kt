package br.unicamp.bandeco.ui.widget

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.color.DynamicThemeColorProviders
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import br.unicamp.bandeco.R
import br.unicamp.bandeco.ui.theme.BandecoDarkColorScheme
import br.unicamp.bandeco.ui.theme.BandecoLightColorScheme
import br.unicamp.bandeco.ui.theme.Carvao
import br.unicamp.bandeco.ui.theme.Creme
import br.unicamp.bandeco.ui.theme.Oliva
import br.unicamp.bandeco.ui.theme.OlivaClaro
import br.unicamp.bandeco.ui.theme.OlivaEscuro
import br.unicamp.bandeco.ui.theme.OlivaSuave
import br.unicamp.bandeco.ui.theme.Vermelho
import br.unicamp.bandeco.ui.theme.VermelhoClaro
import br.unicamp.bandeco.ui.theme.VermelhoEscuro
import br.unicamp.bandeco.ui.theme.VermelhoSuave

data class WidgetSnapshot(
    val mealId: String = "almoco-hoje",
    val periodoLabel: String = "almoço",
    val cabecalhoTemporal: String = "ALMOÇO · ATÉ 14H",
    val pilulaRefeicoes: String = "6 ref",
    val saldoTexto: String = "R$ 18,00",
    val notaTexto: String = "88%",
    val pratoTradicional: String = "Frango assado ao molho de ervas",
    val pratoVegano: String = "Grão-de-bico ao curry com legumes",
    val acompanhamentosLinha: String = "Arroz, feijão carioca, farofa, salada verde e laranja",
    val sobremesa: String = "Laranja",
    val bebida: String = "Suco de caju",
    val textoCompartilhar: String = "bandeco. — Almoço\nTradicional: Frango assado ao molho de ervas\nVegano: Grão-de-bico ao curry com legumes",
    val podeVotar: Boolean = true,
    val meuVoto: Boolean? = null,
    val usarCoresDoSistema: Boolean = false,
)

fun interface WidgetSnapshotProvider {
    suspend fun load(context: Context): WidgetSnapshot
}

/**
 * Ponto de acoplamento leve para a etapa de integração (Stage 6) injetar dados reais
 * e persistência de voto sem acoplar o widget a módulos de dados antes da hora.
 */
object BandecoWidgetBridge {
    @Volatile
    var snapshotProvider: WidgetSnapshotProvider = WidgetSnapshotProvider { WidgetSnapshot() }

    @Volatile
    var onVote: (suspend (context: Context, mealId: String, gostou: Boolean) -> Unit)? = null
}

private val KEY_VOTO_MEAL_ID = stringPreferencesKey("widget_voto_meal_id")
private val KEY_VOTO_GOSTOU = booleanPreferencesKey("widget_voto_gostou")
private val PARAM_MEAL_ID = ActionParameters.Key<String>("meal_id")
private val PARAM_GOSTOU = ActionParameters.Key<Boolean>("gostou")
private val PARAM_SHARE_TEXT = ActionParameters.Key<String>("share_text")

class BandecoGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_2X2, SIZE_4X2, SIZE_4X3),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = runCatching { BandecoWidgetBridge.snapshotProvider.load(context) }
            .getOrElse { WidgetSnapshot() }

        provideContent {
            val prefs = currentState<androidx.datastore.preferences.core.Preferences>()
            val votoLocal = if (prefs[KEY_VOTO_MEAL_ID] == snapshot.mealId) {
                prefs[KEY_VOTO_GOSTOU]
            } else {
                snapshot.meuVoto
            }
            val efetivo = snapshot.copy(meuVoto = votoLocal)

            val cores = if (efetivo.usarCoresDoSistema && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                DynamicThemeColorProviders
            } else {
                ColorProviders(BandecoLightColorScheme, BandecoDarkColorScheme)
            }
            GlanceTheme(colors = cores) {
                val size = LocalSize.current
                val palette = widgetPalette(efetivo.usarCoresDoSistema)
                when {
                    size.height >= SIZE_4X3.height && size.width >= SIZE_4X3.width -> {
                        WidgetExpandido4x3(efetivo, palette)
                    }
                    size.width >= SIZE_4X2.width -> {
                        WidgetMedio4x2(efetivo, palette)
                    }
                    else -> {
                        WidgetCompacto2x2(efetivo, palette)
                    }
                }
            }
        }
    }

    companion object {
        val SIZE_2X2 = DpSize(110.dp, 110.dp)
        val SIZE_4X2 = DpSize(250.dp, 110.dp)
        val SIZE_4X3 = DpSize(250.dp, 200.dp)
    }
}

class BandecoGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BandecoGlanceWidget()
}

class VotarWidgetCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val mealId = parameters[PARAM_MEAL_ID] ?: return
        val gostou = parameters[PARAM_GOSTOU] ?: return

        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[KEY_VOTO_MEAL_ID] = mealId
            prefs[KEY_VOTO_GOSTOU] = gostou
        }
        BandecoWidgetBridge.onVote?.invoke(context, mealId, gostou)
        BandecoGlanceWidget().update(context, glanceId)
    }
}

class CompartilharWidgetCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val texto = parameters[PARAM_SHARE_TEXT] ?: return
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        val chooser = Intent.createChooser(sendIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}

class AbrirAppWidgetCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            ?: return
        context.startActivity(launchIntent)
    }
}

private data class WidgetPalette(
    val background: GlanceColorProvider,
    val surfaceLow: GlanceColorProvider,
    val onSurface: GlanceColorProvider,
    val onSurfaceMuted: GlanceColorProvider,
    val tradBg: GlanceColorProvider,
    val tradFg: GlanceColorProvider,
    val tradAccent: GlanceColorProvider,
    val vegBg: GlanceColorProvider,
    val vegFg: GlanceColorProvider,
    val vegAccent: GlanceColorProvider,
    val pillBg: GlanceColorProvider,
    val pillFg: GlanceColorProvider,
)

@Composable
private fun widgetPalette(usarCoresDoSistema: Boolean): WidgetPalette {
    if (usarCoresDoSistema) {
        val colors = GlanceTheme.colors
        return WidgetPalette(
            background = colors.widgetBackground,
            surfaceLow = colors.surfaceVariant,
            onSurface = colors.onSurface,
            onSurfaceMuted = colors.onSurfaceVariant,
            tradBg = colors.primaryContainer,
            tradFg = colors.onPrimaryContainer,
            tradAccent = colors.primary,
            vegBg = colors.tertiaryContainer,
            vegFg = colors.onTertiaryContainer,
            vegAccent = colors.tertiary,
            pillBg = colors.secondaryContainer,
            pillFg = colors.onSecondaryContainer,
        )
    }

    return WidgetPalette(
        background = ColorProvider(day = Creme, night = Carvao),
        surfaceLow = ColorProvider(day = Color(0xFFF0EDE0), night = Color(0xFF31352E)),
        onSurface = ColorProvider(day = Carvao, night = Creme),
        onSurfaceMuted = ColorProvider(day = Color(0xFF494537), night = Color(0xFFCFC9BB)),
        tradBg = ColorProvider(day = VermelhoSuave, night = VermelhoEscuro),
        tradFg = ColorProvider(day = Color(0xFF4A0D00), night = VermelhoSuave),
        tradAccent = ColorProvider(day = Vermelho, night = VermelhoClaro),
        vegBg = ColorProvider(day = OlivaSuave, night = OlivaEscuro),
        vegFg = ColorProvider(day = Color(0xFF102000), night = Color(0xFFC5ECA2)),
        vegAccent = ColorProvider(day = Oliva, night = OlivaClaro),
        pillBg = ColorProvider(day = VermelhoSuave, night = VermelhoEscuro),
        pillFg = ColorProvider(day = Color(0xFF4A0D00), night = VermelhoSuave),
    )
}

@Composable
private fun WidgetCompacto2x2(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(22.dp)
            .padding(12.dp)
            .clickable(actionRunCallback<AbrirAppWidgetCallback>()),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = snapshot.cabecalhoTemporal,
                style = TextStyle(
                    color = palette.tradAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight(),
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            PilulaTexto(snapshot.pilulaRefeicoes, palette.pillBg, palette.pillFg)
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        PratosEmpilhadosSimetricos(
            tradicional = snapshot.pratoTradicional,
            vegano = snapshot.pratoVegano,
            palette = palette,
            compacto = true,
            modifier = GlanceModifier.defaultWeight().fillMaxWidth(),
        )
    }
}

@Composable
private fun WidgetMedio4x2(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(22.dp)
            .padding(12.dp)
            .clickable(actionRunCallback<AbrirAppWidgetCallback>()),
    ) {
        CabecalhoEditorial(snapshot = snapshot, palette = palette, mostrarSaldoENota = true)

        Spacer(modifier = GlanceModifier.height(6.dp))

        PratosEmpilhadosSimetricos(
            tradicional = snapshot.pratoTradicional,
            vegano = snapshot.pratoVegano,
            palette = palette,
            compacto = true,
            modifier = GlanceModifier.fillMaxWidth(),
        )

        Spacer(modifier = GlanceModifier.defaultWeight())
        Spacer(modifier = GlanceModifier.height(4.dp))

        Text(
            text = snapshot.acompanhamentosLinha,
            style = TextStyle(
                color = palette.onSurfaceMuted,
                fontSize = 11.sp,
            ),
            maxLines = 2,
        )
    }
}

@Composable
private fun WidgetExpandido4x3(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(palette.background)
            .cornerRadius(22.dp)
            .padding(12.dp)
            .clickable(actionRunCallback<AbrirAppWidgetCallback>()),
    ) {
        CabecalhoEditorial(snapshot = snapshot, palette = palette, mostrarSaldoENota = true)

        Spacer(modifier = GlanceModifier.height(6.dp))

        PratosEmpilhadosSimetricos(
            tradicional = snapshot.pratoTradicional,
            vegano = snapshot.pratoVegano,
            palette = palette,
            compacto = false,
        )

        Spacer(modifier = GlanceModifier.height(6.dp))

        val extras = listOf(snapshot.sobremesa, snapshot.bebida)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
        val rodape = listOf(snapshot.acompanhamentosLinha, extras)
            .filter { it.isNotBlank() }
            .joinToString(" · ")

        if (rodape.isNotBlank()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(palette.surfaceLow)
                    .cornerRadius(14.dp)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = rodape,
                    style = TextStyle(color = palette.onSurface, fontSize = 11.sp),
                    maxLines = if (snapshot.podeVotar) 2 else 3,
                )
            }
        } else if (snapshot.podeVotar) {
            Spacer(modifier = GlanceModifier.defaultWeight())
        }

        if (snapshot.podeVotar) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            BarraVotoSimetrica(snapshot = snapshot, palette = palette)
        }
    }
}

@Composable
private fun CabecalhoEditorial(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette,
    mostrarSaldoENota: Boolean,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = snapshot.cabecalhoTemporal,
            style = TextStyle(
                color = palette.tradAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight(),
        )
        if (mostrarSaldoENota) {
            if (snapshot.notaTexto.isNotBlank()) {
                PilulaTexto("★ ${snapshot.notaTexto}", palette.surfaceLow, palette.onSurface)
                Spacer(modifier = GlanceModifier.width(4.dp))
            }
            if (snapshot.saldoTexto.isNotBlank()) {
                PilulaTexto(snapshot.saldoTexto, palette.pillBg, palette.pillFg)
                Spacer(modifier = GlanceModifier.width(4.dp))
            }
        }
        Box(
            modifier = GlanceModifier
                .size(28.dp)
                .background(palette.surfaceLow)
                .cornerRadius(14.dp)
                .clickable(
                    actionRunCallback<CompartilharWidgetCallback>(
                        actionParametersOf(PARAM_SHARE_TEXT to snapshot.textoCompartilhar),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_share),
                contentDescription = "Compartilhar cardápio",
                colorFilter = ColorFilter.tint(palette.onSurface),
                modifier = GlanceModifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun PratosEmpilhadosSimetricos(
    tradicional: String,
    vegano: String,
    palette: WidgetPalette,
    compacto: Boolean,
    modifier: GlanceModifier = GlanceModifier.fillMaxWidth(),
) {
    Column(modifier = modifier) {
        BlocoPrato(
            rotulo = "TRADICIONAL",
            prato = tradicional,
            iconeRes = R.drawable.ic_widget_tradicional,
            bgColor = palette.tradBg,
            fgColor = palette.tradFg,
            accentColor = palette.tradAccent,
            compacto = compacto,
        )
        Spacer(modifier = GlanceModifier.height(3.dp))
        BlocoPrato(
            rotulo = "VEGANO",
            prato = vegano,
            iconeRes = R.drawable.ic_widget_vegano,
            bgColor = palette.vegBg,
            fgColor = palette.vegFg,
            accentColor = palette.vegAccent,
            compacto = compacto,
        )
    }
}

@Composable
private fun BlocoPrato(
    rotulo: String,
    prato: String,
    iconeRes: Int,
    bgColor: GlanceColorProvider,
    fgColor: GlanceColorProvider,
    accentColor: GlanceColorProvider,
    compacto: Boolean,
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(bgColor)
            .cornerRadius(12.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(iconeRes),
            contentDescription = rotulo,
            colorFilter = ColorFilter.tint(accentColor),
            modifier = GlanceModifier.size(if (compacto) 14.dp else 16.dp),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            if (!compacto) {
                Text(
                    text = rotulo,
                    style = TextStyle(
                        color = accentColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
            Text(
                text = prato,
                style = TextStyle(
                    color = fgColor,
                    fontSize = if (compacto) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = if (compacto) 1 else 2,
            )
        }
    }
}

@Composable
private fun BarraVotoSimetrica(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Avaliar ${snapshot.periodoLabel}:",
            style = TextStyle(
                color = palette.onSurfaceMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.width(6.dp))

        val gostouSelecionado = snapshot.meuVoto == true
        val ruimSelecionado = snapshot.meuVoto == false

        BotaoVotoWidget(
            texto = "Gostei",
            selecionado = gostouSelecionado,
            palette = palette,
            gostou = true,
            mealId = snapshot.mealId,
            modifier = GlanceModifier.defaultWeight(),
        )
        Spacer(modifier = GlanceModifier.width(4.dp))
        BotaoVotoWidget(
            texto = "Ruim",
            selecionado = ruimSelecionado,
            palette = palette,
            gostou = false,
            mealId = snapshot.mealId,
            modifier = GlanceModifier.defaultWeight(),
        )
    }
}

@Composable
private fun BotaoVotoWidget(
    texto: String,
    selecionado: Boolean,
    palette: WidgetPalette,
    gostou: Boolean,
    mealId: String,
    modifier: GlanceModifier = GlanceModifier,
) {
    val bg = when {
        selecionado && gostou -> palette.vegBg
        selecionado && !gostou -> palette.tradBg
        else -> palette.surfaceLow
    }
    val fg = when {
        selecionado && gostou -> palette.vegFg
        selecionado && !gostou -> palette.tradFg
        else -> palette.onSurface
    }
    val prefixo = if (selecionado) "✓ " else ""

    Box(
        modifier = modifier
            .background(bg)
            .cornerRadius(14.dp)
            .padding(vertical = 6.dp, horizontal = 8.dp)
            .clickable(
                actionRunCallback<VotarWidgetCallback>(
                    actionParametersOf(
                        PARAM_MEAL_ID to mealId,
                        PARAM_GOSTOU to gostou,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$prefixo$texto",
            style = TextStyle(
                color = fg,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun PilulaTexto(
    texto: String,
    bgColor: GlanceColorProvider,
    fgColor: GlanceColorProvider,
) {
    Box(
        modifier = GlanceModifier
            .background(bgColor)
            .cornerRadius(12.dp)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = texto,
            style = TextStyle(
                color = fgColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}
