package br.unicamp.bandeco.data.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import br.unicamp.bandeco.core.util.ZONA_UNICAMP
import br.unicamp.bandeco.domain.model.PeriodoRefeicao
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

fun interface MenuNotifierHandler {
    suspend fun execute(context: Context, periodo: PeriodoRefeicao, attempt: Int): ListenableWorker.Result
}

/**
 * Worker enxuto que dispara a notificação nativa do cardápio no horário configurado
 * e reagenda o próximo disparo diário.
 */
class MenuNotifierWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val periodoNome = inputData.getString(KEY_PERIODO) ?: PeriodoRefeicao.ALMOCO.name
        val periodo = PeriodoRefeicao.entries.firstOrNull { it.name == periodoNome }
            ?: PeriodoRefeicao.ALMOCO

        val atualHandler = handler
        if (atualHandler != null) {
            return atualHandler.execute(applicationContext, periodo, runAttemptCount)
        }

        val hora = inputData.getInt(KEY_HORA, -1)
        val minuto = inputData.getInt(KEY_MINUTO, -1)
        if (hora in 0..23 && minuto in 0..59) {
            agendarDiario(
                context = applicationContext,
                periodo = periodo,
                horario = LocalTime.of(hora, minuto),
                proximoDia = true,
                policy = ExistingWorkPolicy.APPEND_OR_REPLACE,
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_PERIODO = "periodo"
        const val KEY_HORA = "hora"
        const val KEY_MINUTO = "minuto"

        @Volatile
        var handler: MenuNotifierHandler? = null

        fun agendarDiario(
            context: Context,
            periodo: PeriodoRefeicao,
            horario: LocalTime,
            proximoDia: Boolean = false,
            policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE,
        ) {
            val agora = ZonedDateTime.now(ZONA_UNICAMP)
            var alvo = agora.toLocalDate().atTime(horario).atZone(ZONA_UNICAMP)
            if (proximoDia || !alvo.isAfter(agora)) {
                alvo = alvo.plusDays(1)
            }
            val atrasoMs = Duration.between(agora, alvo).toMillis().coerceAtLeast(1_000L)

            val request = OneTimeWorkRequestBuilder<MenuNotifierWorker>()
                .setInitialDelay(atrasoMs, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        KEY_PERIODO to periodo.name,
                        KEY_HORA to horario.hour,
                        KEY_MINUTO to horario.minute,
                    ),
                )
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                uniqueWorkName(periodo),
                policy,
                request,
            )
        }

        fun cancelar(context: Context, periodo: PeriodoRefeicao) {
            WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(periodo))
        }

        private fun uniqueWorkName(periodo: PeriodoRefeicao) = "menu_notifier_${periodo.name.lowercase()}"
    }
}
