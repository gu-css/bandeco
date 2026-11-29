package br.unicamp.bandeco.ui.home

import br.unicamp.bandeco.core.util.RefeicaoTexto
import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.domain.model.Restaurante
import br.unicamp.bandeco.domain.model.TipoRefeicao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ShareCardapioHelperTest {

    private val dataTeste = LocalDate.of(2026, 11, 24)

    private val refeicaoTrad = Refeicao(
        data = dataTeste,
        tipo = TipoRefeicao.ALMOCO,
        pratoPrincipal = "FRANGO ASSADO (RU, RA)|bife acebolado (RS)",
        acompanhamento = "Arroz branco e feijão",
        guarnicao = "Purê de batata",
        salada = "Alface e tomate",
        sobremesa = "Laranja",
        bebida = "Suco de uva",
        obs = "",
    )

    private val refeicaoVeg = Refeicao(
        data = dataTeste,
        tipo = TipoRefeicao.ALMOCO_VEGANO,
        pratoPrincipal = "TORTA DE GRÃO DE BICO (RU, RA)|torta de grão de bico com brócolis (RS)",
        acompanhamento = "Arroz integral e feijão",
        guarnicao = "Polenta assada",
        salada = "Alface e tomate",
        sobremesa = "Laranja",
        bebida = "Suco de uva",
        obs = "",
    )

    @Test
    fun `formatarVariantesPrato splits pipes and preserves restaurant acronyms`() {
        val variantes = formatarVariantesPrato(refeicaoVeg.pratoPrincipal)
        assertEquals(
            listOf(
                "Torta de grão de bico (RU, RA)",
                "Torta de grão de bico com brócolis (RS)",
            ),
            variantes,
        )
    }

    @Test
    fun `RefeicaoTexto mesmosPratos e itensIguais detectam igualdade entre acentos, caixa e arroz`() {
        assertTrue(RefeicaoTexto.mesmosPratos("FEIJÃO TROPEIRO", "feijao tropeiro"))
        assertFalse(RefeicaoTexto.mesmosPratos("Frango assado", "Torta de grão de bico"))
        assertTrue(RefeicaoTexto.itensIguais("Arroz branco e feijão", "Arroz integral e feijão"))
        assertFalse(RefeicaoTexto.itensIguais("Purê de batata", "Polenta assada"))
    }

    @Test
    fun `formatarCardapioParaCompartilhar formats both diets and pipe variants`() {
        val texto = ShareCardapioHelper.formatarCardapioParaCompartilhar(
            data = dataTeste,
            periodo = PeriodoRefeicao.ALMOCO,
            tradicional = refeicaoTrad,
            vegano = refeicaoVeg,
            conteudoExibicao = ConteudoExibicao.AMBOS,
            horarios = listOf(Restaurante.RU to "10h30–14h"),
        )

        assertTrue(texto.contains("Bandeco UNICAMP — Almoço"))
        assertTrue(texto.contains("Horários: RU 10h30–14h"))
        assertTrue(texto.contains("Tradicional: Frango assado (RU, RA) / Bife acebolado (RS)"))
        assertTrue(texto.contains("Vegano: Torta de grão de bico (RU, RA) / Torta de grão de bico com brócolis (RS)"))
        assertTrue(texto.contains("Sobremesa & bebida: Laranja · Suco de uva"))
    }

    @Test
    fun `formatarCardapioParaCompartilhar merges identical main dishes`() {
        val texto = ShareCardapioHelper.formatarCardapioParaCompartilhar(
            data = dataTeste,
            periodo = PeriodoRefeicao.ALMOCO,
            tradicional = refeicaoTrad.copy(pratoPrincipal = "FEIJOADA VEGANA"),
            vegano = refeicaoVeg.copy(pratoPrincipal = "feijoada vegana"),
            conteudoExibicao = ConteudoExibicao.AMBOS,
        )

        assertTrue(texto.contains("Prato principal (Tradicional & Vegano): Feijoada vegana"))
    }

    @Test
    fun `formatarCardapioParaCompartilhar respects single diet filter`() {
        val texto = ShareCardapioHelper.formatarCardapioParaCompartilhar(
            data = dataTeste,
            periodo = PeriodoRefeicao.ALMOCO,
            tradicional = refeicaoTrad,
            vegano = refeicaoVeg,
            conteudoExibicao = ConteudoExibicao.VEGANO,
        )

        assertFalse(texto.contains("Tradicional:"))
        assertTrue(texto.contains("Vegano: Torta de grão de bico (RU, RA)"))
    }

    @Test
    fun `RaPassUiState calculates meals and segments safely including Bolsista`() {
        val estudante = RaPassUiState(saldo = 18.0, categoria = CategoriaRefeicao.ESTUDANTE)
        assertEquals(6, estudante.refeicoesRestantes)
        assertEquals(6, estudante.segmentosPreenchidos)

        val saldoAlto = RaPassUiState(saldo = 50.0, categoria = CategoriaRefeicao.ESTUDANTE)
        assertEquals(16, saldoAlto.refeicoesRestantes)
        assertEquals(8, saldoAlto.segmentosPreenchidos)

        val bolsista = RaPassUiState(saldo = 0.0, categoria = CategoriaRefeicao.BOLSISTA)
        assertEquals(0, bolsista.refeicoesRestantes)
        assertEquals(0, bolsista.segmentosPreenchidos)

        val remoto = RaPassUiState(
            saldo = 20.0,
            categoria = CategoriaRefeicao.ESTUDANTE,
            precoRefeicaoOverride = 4.0,
        )
        assertEquals(5, remoto.refeicoesRestantes)
        assertEquals(4.0, remoto.precoEfetivo, 0.001)
    }
}
