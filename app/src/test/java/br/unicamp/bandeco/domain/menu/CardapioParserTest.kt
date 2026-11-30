package br.unicamp.bandeco.domain.menu

import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.TipoRefeicao
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardapioParserTest {

    @Test
    fun `parseTipo reconhece os 4 tipos da API`() {
        assertEquals(TipoRefeicao.ALMOCO, CardapioParser.parseTipo("Almoço"))
        assertEquals(TipoRefeicao.ALMOCO_VEGANO, CardapioParser.parseTipo("Almoço Vegano"))
        assertEquals(TipoRefeicao.JANTAR, CardapioParser.parseTipo("Jantar"))
        assertEquals(TipoRefeicao.JANTAR_VEGANO, CardapioParser.parseTipo("Jantar Vegano"))
        assertNull(CardapioParser.parseTipo("Café da manhã"))
    }

    @Test
    fun `parseRestaurantesAbertos identifica dias uteis e fim de semana so RS`() {
        val diasUteis = CardapioParser.parseRestaurantesAbertos(
            "As refeições serão servidas no RA, RU e RS.",
        )
        assertEquals(setOf(Restaurante.RA, Restaurante.RU, Restaurante.RS), diasUteis)

        val fimDeSemana = CardapioParser.parseRestaurantesAbertos(
            "As refeições serão servidas no RS.\nDESJEJUM: 7h-8h30.",
        )
        assertEquals(setOf(Restaurante.RS), fimDeSemana)
    }

    @Test
    fun `normalizarHora converte formatos validos e rejeita invalidos`() {
        assertEquals("07:00", CardapioParser.normalizarHora("7h"))
        assertEquals("08:30", CardapioParser.normalizarHora("8h30"))
        assertEquals("11:15", CardapioParser.normalizarHora("11h15"))
        assertEquals("17:30", CardapioParser.normalizarHora("17h30"))
        assertNull(CardapioParser.normalizarHora("8h3"))
        assertNull(CardapioParser.normalizarHora("8h60"))
        assertNull(CardapioParser.normalizarHora("24h"))
        assertNull(CardapioParser.normalizarHora(""))
    }

    @Test
    fun `normalizarHora gera digitos ASCII mesmo sob locale arabe`() {
        val anterior = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar"))
            assertEquals("07:00", CardapioParser.normalizarHora("7h"))
            assertEquals("08:30", CardapioParser.normalizarHora("8h30"))
        } finally {
            Locale.setDefault(anterior)
        }
    }

    @Test
    fun `parseHorariosDoObs extrai almoco e jantar no sabado e omite jantar no domingo`() {
        val sabado = "As refeições serão servidas no RS.\r\nDESJEJUM: 7h-8h30. ALMOÇO: 11h-14h.\r\nJANTAR: 17h30-19h."
        val horariosSabado = CardapioParser.parseHorariosDoObs(sabado)
        assertEquals("11:00–14:00", horariosSabado[PeriodoRefeicao.ALMOCO])
        assertEquals("17:30–19:00", horariosSabado[PeriodoRefeicao.JANTAR])

        val domingo = "As refeições serão servidas no RS.\r\nDESJEJUM: 7h-8h30. ALMOÇO: 11h-14h."
        val horariosDomingo = CardapioParser.parseHorariosDoObs(domingo)
        assertEquals("11:00–14:00", horariosDomingo[PeriodoRefeicao.ALMOCO])
        assertNull(horariosDomingo[PeriodoRefeicao.JANTAR])
    }

    @Test
    fun `sanitizarObs remove HTML legado e normaliza quebras`() {
        val bruto = "CONTÉM GLÚTEN NO PÃO.\r\n<FONT COLOR=\"RED\">\r\nTODOS OS DIAS SÃO SEM COPO."
        val limpo = CardapioParser.sanitizarObs(bruto)
        assertEquals("CONTÉM GLÚTEN NO PÃO.\n\nTODOS OS DIAS SÃO SEM COPO.", limpo)
        assertTrue("<FONT" !in limpo)
    }

    private val infoReal =
        "* Horário de funcionamento do RU - Café da manhã: das 07h00 às 08h30 / " +
            "Almoço: das 10h30 às 14h00 / Jantar: das 17h30 às 19h45.*<br>\n" +
            "- Horário de funcionamento do RA - Almoço: das 11h15 às 14h00 / " +
            "Jantar: das 17h30 às 19h00.*<br>\n" +
            "- Horário de funcionamento do RS - Segunda a sábado: Café da manhã: das 07h00 às 08h30 / " +
            "Almoço: das 11h00 às 14h00 / Jantar: das 17h30 às 19h00. " +
            "Domingos e feriados: Café da manhã: das 07h às 08h30 / Almoço: das 11h às 14h.*<br><br>\n" +
            "Cardápio café da manhã: Café com leite, achocolatado, pão, margarina, geleia e fruta.<br><br>\n" +
            "* Horários sujeitos a alteração no período de férias."

    @Test
    fun `parseHorariosInfo e parseHorariosCafe extraem horarios por restaurante`() {
        val horarios = CardapioParser.parseHorariosInfo(infoReal)
        assertEquals("10:30–14:00", horarios[Restaurante.RU]?.get(PeriodoRefeicao.ALMOCO))
        assertEquals("17:30–19:45", horarios[Restaurante.RU]?.get(PeriodoRefeicao.JANTAR))
        assertEquals("11:15–14:00", horarios[Restaurante.RA]?.get(PeriodoRefeicao.ALMOCO))

        val cafe = CardapioParser.parseHorariosCafe(infoReal)
        assertEquals("07:00–08:30", cafe[Restaurante.RU])
        assertEquals("07:00–08:30", cafe[Restaurante.RS])
        assertNull(cafe[Restaurante.RA])
    }

    @Test
    fun `parseMenuCafe extrai cardapio do cafe sem ponto final`() {
        assertEquals(
            "Café com leite, achocolatado, pão, margarina, geleia e fruta",
            CardapioParser.parseMenuCafe(infoReal),
        )
        assertNull(CardapioParser.parseMenuCafe("Só horários"))
        assertNull(CardapioParser.parseMenuCafe(null))
    }
}
