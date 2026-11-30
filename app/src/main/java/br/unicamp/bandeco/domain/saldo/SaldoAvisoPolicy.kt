package br.unicamp.bandeco.domain.saldo

import br.unicamp.bandeco.domain.model.CategoriaRefeicao
import kotlin.math.roundToLong

/**
 * Política do aviso de saldo baixo: contagem regressiva de refeições (2 → 1 → 0).
 *
 * Categorias isentas (`Bolsista`, `precoRefeicao <= 0.0`) não sofrem divisão por zero
 * nem disparam alertas de saldo baixo.
 */
object SaldoAvisoPolicy {

    const val LIMITE_REFEICOES = 2

    /** Quantas refeições o saldo ainda paga em centavos inteiros. Categoria isenta retorna [Int.MAX_VALUE]. */
    fun refeicoesRestantes(saldo: Double, precoRefeicao: Double): Int {
        val precoCentavos = (precoRefeicao * 100.0).roundToLong()
        if (precoCentavos <= 0L) return Int.MAX_VALUE
        val saldoCentavos = (saldo * 100.0).roundToLong()
        return (saldoCentavos / precoCentavos).toInt()
    }

    /** Conveniência que aplica [CategoriaRefeicao] e eventual preço remoto sobrescrito. */
    fun refeicoesRestantes(
        saldo: Double,
        categoria: CategoriaRefeicao,
        precoOverride: Double? = null,
    ): Int {
        if (categoria == CategoriaRefeicao.BOLSISTA) return Int.MAX_VALUE
        return refeicoesRestantes(saldo, precoOverride ?: categoria.precoRefeicao)
    }

    /**
     * Nível a notificar (2, 1 ou 0), ou `null` se nada deve ser notificado agora.
     *
     * @param menorNotificado o menor nível já notificado (`null` = nenhum ainda).
     */
    fun nivelParaNotificar(saldo: Double, precoRefeicao: Double, menorNotificado: Int?): Int? {
        if (precoRefeicao <= 0.0) return null
        // Piso em 0: dívida profunda não guarda nível negativo nem cala o aviso de zero.
        val refeicoes = maxOf(refeicoesRestantes(saldo, precoRefeicao), 0)
        if (refeicoes > LIMITE_REFEICOES) return null
        return if (menorNotificado == null || refeicoes < menorNotificado) refeicoes else null
    }

    /** Nível a exibir na prévia do alerta quando o saldo está alto ou ausente. */
    fun nivelParaPrevia(saldo: Double?, precoRefeicao: Double): Int {
        if (precoRefeicao <= 0.0) return LIMITE_REFEICOES
        return saldo?.let { minOf(maxOf(refeicoesRestantes(it, precoRefeicao), 0), LIMITE_REFEICOES) }
            ?: LIMITE_REFEICOES
    }
}
