package br.unicamp.bandeco.domain.saldo

/**
 * Regra de falhas de autenticação da sincronização do saldo.
 *
 * Só falhas explícitas de credencial contam para apagar o login (falha de rede ou
 * erro transitório do servidor preservam a sessão e o saldo em cache).
 */
object SaldoSyncPolicy {

    const val LIMITE_FALHAS = 3

    /** Após a enésima falha de autenticação, deve apagar o login? */
    fun deveApagarLogin(falhasAposIncremento: Int): Boolean = falhasAposIncremento >= LIMITE_FALHAS

    /**
     * Vocabulário verificado na API Sistcorp: erro de credencial é exatamente
     * `"Username/senha inválidos ou senha expirada"`. Qualquer outra mensagem
     * (formato, campo vazio, manutenção, sessão) é tratada como transitória.
     */
    fun erroEhDeAutenticacao(mensagem: String): Boolean =
        mensagem.trim().equals("Username/senha inválidos ou senha expirada", ignoreCase = true)

    /** Avisa uma única vez na 3ª rejeição seguida do servidor sem apagar o login. */
    fun deveAvisarServidor(falhasAposIncremento: Int): Boolean =
        falhasAposIncremento == LIMITE_FALHAS
}
