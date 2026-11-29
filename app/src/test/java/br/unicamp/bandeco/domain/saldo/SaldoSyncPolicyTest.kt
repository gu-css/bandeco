package br.unicamp.bandeco.domain.saldo

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaldoSyncPolicyTest {

    @Test
    fun `so apaga o login a partir da terceira falha de autenticacao`() {
        assertFalse(SaldoSyncPolicy.deveApagarLogin(1))
        assertFalse(SaldoSyncPolicy.deveApagarLogin(2))
        assertTrue(SaldoSyncPolicy.deveApagarLogin(3))
        assertTrue(SaldoSyncPolicy.deveApagarLogin(4))
    }

    @Test
    fun `aviso de rejeicao do servidor dispara uma unica vez na terceira seguida`() {
        assertFalse(SaldoSyncPolicy.deveAvisarServidor(1))
        assertFalse(SaldoSyncPolicy.deveAvisarServidor(2))
        assertTrue(SaldoSyncPolicy.deveAvisarServidor(3))
        assertFalse(SaldoSyncPolicy.deveAvisarServidor(4))
    }

    @Test
    fun `apenas mensagem exata de credenciais invalidas conta como erro de autenticacao`() {
        assertTrue(SaldoSyncPolicy.erroEhDeAutenticacao("Username/senha inválidos ou senha expirada"))
        assertFalse(SaldoSyncPolicy.erroEhDeAutenticacao("Senha fora do padrão"))
        assertFalse(SaldoSyncPolicy.erroEhDeAutenticacao("Dados não fornecidos corretamente"))
        assertFalse(SaldoSyncPolicy.erroEhDeAutenticacao("Sistema em manutenção"))
        assertFalse(SaldoSyncPolicy.erroEhDeAutenticacao("Sessão expirada, tente novamente"))
    }
}
