package br.unicamp.bandeco.domain.saldo

import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaldoAvisoPolicyTest {

    private val preco = 3.0

    @Test
    fun `refeicoesRestantes calcula corretamente para pagantes`() {
        assertEquals(2, SaldoAvisoPolicy.refeicoesRestantes(6.0, preco))
        assertEquals(1, SaldoAvisoPolicy.refeicoesRestantes(5.99, preco))
        assertEquals(1, SaldoAvisoPolicy.refeicoesRestantes(3.0, preco))
        assertEquals(0, SaldoAvisoPolicy.refeicoesRestantes(2.99, preco))
        assertEquals(0, SaldoAvisoPolicy.refeicoesRestantes(0.0, preco))
        assertEquals(3, SaldoAvisoPolicy.refeicoesRestantes(14.70, 4.90))
        assertEquals(3, SaldoAvisoPolicy.refeicoesRestantes(9.0, 3.0))
    }

    @Test
    fun `bolsista isento nunca divide por zero nem notifica saldo baixo`() {
        assertEquals(Int.MAX_VALUE, SaldoAvisoPolicy.refeicoesRestantes(0.0, 0.0))
        assertEquals(Int.MAX_VALUE, SaldoAvisoPolicy.refeicoesRestantes(15.0, CategoriaRefeicao.BOLSISTA))
        assertNull(SaldoAvisoPolicy.nivelParaNotificar(0.0, CategoriaRefeicao.BOLSISTA.precoRefeicao, null))
    }

    @Test
    fun `notifica contagem regressiva 2 1 0 uma unica vez por nivel`() {
        assertEquals(2, SaldoAvisoPolicy.nivelParaNotificar(6.0, preco, null))
        assertNull(SaldoAvisoPolicy.nivelParaNotificar(6.0, preco, 2))
        assertEquals(1, SaldoAvisoPolicy.nivelParaNotificar(5.0, preco, 2))
        assertNull(SaldoAvisoPolicy.nivelParaNotificar(5.0, preco, 1))
        assertEquals(0, SaldoAvisoPolicy.nivelParaNotificar(2.0, preco, 1))
        assertNull(SaldoAvisoPolicy.nivelParaNotificar(2.0, preco, 0))
    }

    @Test
    fun `nao notifica quando saldo recupera acima do limite`() {
        assertNull(SaldoAvisoPolicy.nivelParaNotificar(10.0, preco, 0))
        assertNull(SaldoAvisoPolicy.nivelParaNotificar(10.0, preco, null))
    }

    @Test
    fun `divida negativa avisa zero uma vez`() {
        assertEquals(0, SaldoAvisoPolicy.nivelParaNotificar(-10.0, preco, null))
        assertNull(SaldoAvisoPolicy.nivelParaNotificar(-5.0, preco, 0))
    }
}
