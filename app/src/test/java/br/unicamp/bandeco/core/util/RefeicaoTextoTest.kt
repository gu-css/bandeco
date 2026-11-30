package br.unicamp.bandeco.core.util

import br.unicamp.bandeco.domain.model.ConteudoExibicao
import br.unicamp.bandeco.domain.model.Refeicao
import br.unicamp.bandeco.domain.model.TipoRefeicao
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefeicaoTextoTest {

    private fun refeicao(
        tipo: TipoRefeicao = TipoRefeicao.ALMOCO,
        prato: String = "",
        acompanhamento: String = "",
        guarnicao: String = "",
        salada: String = "",
        sobremesa: String = "",
        bebida: String = "",
    ) = Refeicao(
        data = LocalDate.of(2026, 10, 8),
        tipo = tipo,
        pratoPrincipal = prato,
        acompanhamento = acompanhamento,
        guarnicao = guarnicao,
        salada = salada,
        sobremesa = sobremesa,
        bebida = bebida,
        obs = "",
    )

    @Test
    fun `itensIguais ignora diferenca de branco e integral`() {
        assertTrue(RefeicaoTexto.itensIguais("ARROZ BRANCO E FEIJÃO", "ARROZ INTEGRAL E FEIJÃO"))
        assertTrue(RefeicaoTexto.itensIguais("Arroz e feijão", "Arroz integral e feijão branco"))
        assertFalse(RefeicaoTexto.itensIguais("Creme de milho", "Creme de milho vegano"))
    }

    @Test
    fun `linhas mescla itens iguais e separa distintos com genero correto`() {
        val linhas = RefeicaoTexto.linhas(
            tradicional = refeicao(
                prato = "FRANGO ASSADO",
                acompanhamento = "ARROZ BRANCO E FEIJÃO",
                guarnicao = "CREME DE MILHO",
            ),
            vegano = refeicao(
                tipo = TipoRefeicao.ALMOCO_VEGANO,
                prato = "ABOBRINHA AGRIDOCE",
                acompanhamento = "ARROZ INTEGRAL E FEIJÃO",
                guarnicao = "CREME DE MILHO VEGANO",
            ),
            conteudoExibicao = ConteudoExibicao.AMBOS,
        )

        assertEquals(
            listOf(
                "Prato tradicional: Frango assado",
                "Prato vegano: Abobrinha agridoce",
                "Acompanhamento: Arroz branco e feijão",
                "Guarnição tradicional: Creme de milho",
                "Guarnição vegana: Creme de milho vegano",
            ),
            linhas,
        )
    }

    @Test
    fun `itensAcompanhamento destaca diferenca entre tradicional e vegano`() {
        val itens = RefeicaoTexto.itensAcompanhamento(
            tradicional = refeicao(guarnicao = "Purê de batata", salada = "Alface", sobremesa = "Pudim"),
            vegano = refeicao(
                tipo = TipoRefeicao.ALMOCO_VEGANO,
                guarnicao = "Purê de batata",
                salada = "Alface",
                sobremesa = "Banana",
            ),
            conteudoExibicao = ConteudoExibicao.AMBOS,
        )

        assertEquals(
            listOf(
                RefeicaoTexto.ItemAcompanhamento.Unico("Purê de batata"),
                RefeicaoTexto.ItemAcompanhamento.Unico("Alface"),
                RefeicaoTexto.ItemAcompanhamento.Distinto("Pudim", "Banana"),
            ),
            itens,
        )
    }

    @Test
    fun `filtro vegano oculta opcoes tradicionais`() {
        val linhas = RefeicaoTexto.linhas(
            tradicional = refeicao(prato = "Frango", sobremesa = "BANANA"),
            vegano = refeicao(tipo = TipoRefeicao.ALMOCO_VEGANO, prato = "Tofu", sobremesa = "Banana"),
            conteudoExibicao = ConteudoExibicao.VEGANO,
        )
        assertEquals(listOf("Prato principal: Tofu", "Sobremesa: Banana"), linhas)
    }

    @Test
    fun `resumoNotificacao respeita filtro de dieta e combinacao tradicional e vegano`() {
        val trad = refeicao(prato = "FRANGO ASSADO")
        val veg = refeicao(tipo = TipoRefeicao.ALMOCO_VEGANO, prato = "GRÃO-DE-BICO")

        assertEquals(
            "Grão-de-bico",
            RefeicaoTexto.resumoNotificacao(trad, veg, ConteudoExibicao.VEGANO),
        )
        assertEquals(
            "Frango assado",
            RefeicaoTexto.resumoNotificacao(trad, veg, ConteudoExibicao.TRADICIONAL),
        )
        assertEquals(
            "Frango assado · Vegano: Grão-de-bico",
            RefeicaoTexto.resumoNotificacao(trad, veg, ConteudoExibicao.AMBOS),
        )
        assertEquals(
            null,
            RefeicaoTexto.resumoNotificacao(trad, null, ConteudoExibicao.VEGANO),
        )
    }
}
